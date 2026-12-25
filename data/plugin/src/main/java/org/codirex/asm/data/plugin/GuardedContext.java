package org.codirex.asm.data.plugin;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.fragment.app.Fragment;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.codirex.asm.domain.plugin.PluginManifest;
import org.codirex.asm.domain.plugin.PluginPermission;
import org.codirex.asm.plugin.api.Commands;
import org.codirex.asm.plugin.api.EditorAccess;
import org.codirex.asm.plugin.api.Events;
import org.codirex.asm.plugin.api.PanelFactory;
import org.codirex.asm.plugin.api.Panels;
import org.codirex.asm.plugin.api.PluginContext;
import org.codirex.asm.plugin.api.ProjectAccess;
import org.codirex.asm.plugin.api.Registration;

/**
 * The {@link PluginContext} one plugin gets (ADR-0049). Each call checks what the person approved
 * ({@link SecurityException} otherwise), and everything the plugin hands back (actions, listeners,
 * panel factories) is wrapped so that a throw is counted against the plugin instead of reaching the
 * IDE.
 */
final class GuardedContext implements PluginContext {

  /** Where a plugin's failures go. */
  interface Failures {
    void failed(String where, Throwable error);
  }

  private final InstalledPlugin plugin;
  private final HostServices host;
  private final File dataDirectory;
  private final Failures failures;
  private final List<Registration> registrations = new ArrayList<>();
  private ClassLoader loader = GuardedContext.class.getClassLoader();
  private Context resourceContext;

  GuardedContext(InstalledPlugin plugin, HostServices host, File dataDirectory, Failures failures) {
    this.plugin = plugin;
    this.host = host;
    this.dataDirectory = dataDirectory;
    this.failures = failures;
  }

  /** The loader of the plugin's code, for the views its layouts name. Set before {@code onLoad}. */
  void setClassLoader(ClassLoader loader) {
    this.loader = loader;
  }

  @Override
  public synchronized Context pluginContext() {
    if (resourceContext == null) {
      java.io.File apk = plugin.resourcesFile();
      if (apk == null) {
        throw new IllegalStateException(id() + " has no resources; add 'resources' to plugin.json");
      }
      try {
        resourceContext = host.resourceContext(id(), apk, loader);
      } catch (IOException | RuntimeException e) {
        throw new IllegalStateException("cannot load the resources of " + id() + ": " + e.getMessage(), e);
      }
    }
    return resourceContext;
  }

  private String id() {
    return plugin.manifest().id();
  }

  private void need(PluginPermission permission) {
    if (!plugin.allows(permission)) {
      throw new SecurityException(
          id() + " was not allowed '" + permission.id() + "'; add it to plugin.json and reinstall");
    }
  }

  private Registration track(Registration registration) {
    Registration once =
        new Registration() {
          private boolean done;

          @Override
          public synchronized void unregister() {
            if (!done) {
              done = true;
              try {
                registration.unregister();
              } catch (RuntimeException e) {
                // Taking something back must not fail the caller.
              }
            }
          }
        };
    synchronized (registrations) {
      registrations.add(once);
    }
    return once;
  }

  /** Removes everything the plugin registered. */
  void releaseAll() {
    List<Registration> copy;
    synchronized (registrations) {
      copy = new ArrayList<>(registrations);
      registrations.clear();
    }
    for (Registration registration : copy) {
      registration.unregister();
    }
  }

  private Runnable guard(String where, Runnable action) {
    return () -> {
      try {
        action.run();
      } catch (Throwable t) {
        failures.failed(where, t);
      }
    };
  }

  private <T> Consumer<T> guard(String where, Consumer<T> listener) {
    return value -> {
      try {
        listener.accept(value);
      } catch (Throwable t) {
        failures.failed(where, t);
      }
    };
  }

  // ---- PluginContext

  @Override
  public int apiVersion() {
    return PluginManifest.API_VERSION;
  }

  @Override
  public Context androidContext() {
    return host.applicationContext();
  }

  @Override
  public File dataDirectory() {
    if (!dataDirectory.isDirectory() && !dataDirectory.mkdirs()) {
      throw new IllegalStateException("cannot create " + dataDirectory);
    }
    return dataDirectory;
  }

  @Override
  public SharedPreferences preferences() {
    return host.preferences(id());
  }

  @Override
  public Executor background() {
    final Executor executor = host.background();
    return command -> executor.execute(guard("a background task", command));
  }

  @Override
  public void runOnMainThread(Runnable action) {
    host.runOnMainThread(guard("a main thread task", action));
  }

  @Override
  public void log(String message) {
    host.log(id(), String.valueOf(message));
  }

  @Override
  public Commands commands() {
    return (commandId, title, action) -> {
      need(PluginPermission.COMMANDS);
      return track(host.addCommand(id(), commandId, title, guard("command " + commandId, action)));
    };
  }

  @Override
  public EditorAccess editor() {
    return new EditorAccess() {
      @Override
      public String currentPath() {
        need(PluginPermission.EDITOR_READ);
        return host.currentPath();
      }

      @Override
      public String currentText() {
        need(PluginPermission.EDITOR_READ);
        return host.currentText();
      }

      @Override
      public void replaceCurrentText(String text) {
        need(PluginPermission.EDITOR_WRITE);
        host.replaceCurrentText(text);
      }

      @Override
      public void open(String relativePath) {
        need(PluginPermission.EDITOR_READ);
        requireInside(relativePath);
        host.openFile(relativePath);
      }
    };
  }

  @Override
  public ProjectAccess project() {
    return new ProjectAccess() {
      @Override
      public File root() {
        need(PluginPermission.PROJECT_READ);
        return host.projectRoot();
      }

      @Override
      public void write(String relativePath, String text) throws IOException {
        need(PluginPermission.PROJECT_WRITE);
        requireInside(relativePath);
        if (relativePath.endsWith("/")) {
          throw new IOException("not a file: " + relativePath);
        }
        host.writeProjectFile(relativePath, text);
      }
    };
  }

  private static void requireInside(String relativePath) {
    if (!PluginManifest.isSafeRelativePath(relativePath)) {
      throw new IllegalArgumentException("a path inside the project is needed: " + relativePath);
    }
  }

  @Override
  public Events events() {
    return new Events() {
      @Override
      public Registration onProjectOpened(Consumer<File> listener) {
        need(PluginPermission.EVENTS);
        return track(host.onProjectOpened(guard("onProjectOpened", listener)));
      }

      @Override
      public Registration onProjectClosed(Runnable listener) {
        need(PluginPermission.EVENTS);
        return track(host.onProjectClosed(guard("onProjectClosed", listener)));
      }

      @Override
      public Registration onFileSaved(Consumer<String> listener) {
        need(PluginPermission.EVENTS);
        return track(host.onFileSaved(guard("onFileSaved", listener)));
      }

      @Override
      public Registration onBuildFinished(Consumer<Boolean> listener) {
        need(PluginPermission.EVENTS);
        return track(host.onBuildFinished(guard("onBuildFinished", listener)));
      }
    };
  }

  @Override
  public Panels panels() {
    return (panelId, title, factory) -> {
      need(PluginPermission.PANELS);
      PanelFactory guarded =
          () -> {
            try {
              Fragment fragment = factory.create();
              if (fragment == null) {
                throw new IllegalStateException("the panel " + panelId + " made no fragment");
              }
              return fragment;
            } catch (Throwable t) {
              failures.failed("panel " + panelId, t);
              return null;
            }
          };
      return track(host.addPanel(id(), panelId, title, guarded));
    };
  }
}
