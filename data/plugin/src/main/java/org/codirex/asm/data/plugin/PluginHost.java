package org.codirex.asm.data.plugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginManifest;
import org.codirex.asm.plugin.api.AsmPlugin;

/**
 * Starts and stops the plugins (ADR-0049). A plugin with code gets its own class loader behind a
 * filter, an instance of its entry class and a {@link GuardedContext}; one that only carries data
 * is "loaded" with nothing to run. A plugin that throws {@value #MAX_CRASHES} times is switched
 * off and the person is told.
 *
 * <p>Call every method on the main thread: plugins register things that live on screen.
 */
public final class PluginHost {

  /** Failures after which a plugin is switched off. */
  public static final int MAX_CRASHES = 3;

  private static final class Running {
    final InstalledPlugin plugin;
    final AsmPlugin instance;
    final GuardedContext context;

    Running(InstalledPlugin plugin, AsmPlugin instance, GuardedContext context) {
      this.plugin = plugin;
      this.instance = instance;
      this.context = context;
    }
  }

  private final PluginStore store;
  private final HostServices services;
  private final File workRoot;
  private final CodeLoader codeLoader;
  private final ClassLoader platformLoader;
  private final Map<String, Running> running = new HashMap<>();

  /** The real host: dex code loaded from the plugin's folder. */
  public PluginHost(PluginStore store, HostServices services, File workRoot) {
    this(store, services, workRoot, new DexCodeLoader(), PluginHost.class.getClassLoader());
  }

  PluginHost(
      PluginStore store,
      HostServices services,
      File workRoot,
      CodeLoader codeLoader,
      ClassLoader platformLoader) {
    this.store = store;
    this.services = services;
    this.workRoot = workRoot;
    this.codeLoader = codeLoader;
    this.platformLoader = platformLoader;
  }

  /** Starts every enabled plugin. One that fails does not stop the others; the failures are returned. */
  public List<String> loadAll() {
    List<String> problems = new ArrayList<>();
    for (InstalledPlugin plugin : store.installed()) {
      if (!plugin.enabled() || running.containsKey(plugin.manifest().id())) {
        continue;
      }
      try {
        load(plugin);
      } catch (PluginException e) {
        problems.add(plugin.manifest().name() + ": " + e.getMessage());
      }
    }
    return problems;
  }

  /** Starts one plugin. Throws {@link PluginException} if it cannot start; it is then not running. */
  public void load(InstalledPlugin plugin) throws PluginException {
    PluginManifest manifest = plugin.manifest();
    String id = manifest.id();
    if (running.containsKey(id)) {
      return;
    }
    if (!manifest.isCompatible()) {
      throw new PluginException("needs a newer plugin API");
    }
    GuardedContext context =
        new GuardedContext(
            plugin,
            services,
            new File(plugin.directory(), "data"),
            (where, error) -> failed(id, where, error));

    AsmPlugin instance = null;
    File dex = plugin.dexFile();
    if (dex != null) {
      instance = instantiate(plugin, dex, context);
      try {
        instance.onLoad(context);
      } catch (Throwable t) {
        context.releaseAll();
        count(id);
        throw new PluginException("onLoad failed: " + describe(t), t);
      }
    }
    running.put(id, new Running(plugin, instance, context));
  }

  private AsmPlugin instantiate(InstalledPlugin plugin, File dex, GuardedContext context)
      throws PluginException {
    String entry = plugin.manifest().entry();
    try {
      ClassLoader loader =
          codeLoader.create(
              dex, new File(workRoot, plugin.manifest().id()), new PluginClassFilter(platformLoader));
      context.setClassLoader(loader);
      Class<?> type = Class.forName(entry, true, loader);
      if (!AsmPlugin.class.isAssignableFrom(type)) {
        throw new PluginException(entry + " does not implement AsmPlugin");
      }
      return (AsmPlugin) type.getDeclaredConstructor().newInstance();
    } catch (PluginException e) {
      throw e;
    } catch (ClassNotFoundException e) {
      throw new PluginException("entry class not found: " + entry + reasons(e), e);
    } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
      count(plugin.manifest().id());
      throw new PluginException("cannot start " + entry + ": " + describe(e), e);
    }
  }

  /**
   * Why a class could not be loaded. ART reports a class it failed to define (a missing superclass,
   * a bad dex) as a plain "not found" and keeps the real reason as suppressed exceptions.
   */
  private static String reasons(Throwable e) {
    StringBuilder out = new StringBuilder();
    for (Throwable t : e.getSuppressed()) {
      out.append("; ").append(describe(t));
    }
    Throwable cause = e.getCause();
    if (cause != null && cause != e) {
      out.append("; ").append(describe(cause));
    }
    return out.toString();
  }

  /** Stops a plugin: it is told, then everything it registered is taken back. */
  public void unload(String id) {
    Running r = running.remove(id);
    if (r == null) {
      return;
    }
    if (r.instance != null) {
      try {
        r.instance.onUnload();
      } catch (Throwable t) {
        services.log(id, "onUnload failed: " + describe(t));
      }
    }
    r.context.releaseAll();
  }

  public void unloadAll() {
    for (String id : new ArrayList<>(running.keySet())) {
      unload(id);
    }
  }

  public boolean isRunning(String id) {
    return running.containsKey(id);
  }

  /** Switches a plugin on or off and starts or stops it. */
  public void setEnabled(String id, boolean enabled) throws IOException, PluginException {
    store.setEnabled(id, enabled);
    if (enabled) {
      InstalledPlugin plugin = store.get(id);
      if (plugin != null) {
        load(plugin);
      }
    } else {
      unload(id);
    }
  }

  /** Removes a plugin: stops it, then deletes it. */
  public void uninstall(String id) throws IOException {
    unload(id);
    store.uninstall(id);
  }

  private void failed(String id, String where, Throwable error) {
    services.log(id, "failed in " + where + ": " + describe(error));
    int crashes = count(id);
    if (crashes >= MAX_CRASHES) {
      try {
        store.setEnabled(id, false);
      } catch (IOException e) {
        services.log(id, "could not switch off: " + e.getMessage());
      }
      unload(id);
      services.pluginDisabled(id, "it failed " + crashes + " times (last: " + describe(error) + ")");
    }
  }

  private int count(String id) {
    try {
      return store.recordCrash(id);
    } catch (IOException e) {
      return 0;
    }
  }

  private static String describe(Throwable t) {
    String message = t.getMessage();
    return t.getClass().getSimpleName() + (message == null ? "" : ": " + message);
  }
}
