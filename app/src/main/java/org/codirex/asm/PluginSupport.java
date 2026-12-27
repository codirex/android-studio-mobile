package org.codirex.asm;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.codirex.asm.domain.common.AppEvents;
import org.codirex.asm.data.plugin.HostServices;
import org.codirex.asm.data.plugin.PluginHost;
import org.codirex.asm.data.plugin.PluginStore;
import org.codirex.asm.plugin.api.PanelFactory;
import androidx.fragment.app.Fragment;
import org.codirex.asm.plugin.api.Registration;

/**
 * Connects the plugin host (ADR-0049) to the running app: the plugins' commands show in the command
 * palette, and a plugin can read and change the shown file, open files and write into the open
 * project, and a plugin's panels open from the palette. Events: the activity reports a project
 * that was opened or closed; a saved file and a finished build arrive through {@link AppEvents}.
 */
final class PluginSupport implements HostServices {

  private static final String TAG = "Plugins";

  /** What the activity gives: the open workspace (or null) and the project's folder. */
  interface Screen {
    WorkspaceFragment workspace();

    File projectDirectory();

    void changed();

    /** Opens a panel of a plugin. */
    void showPanel(String pluginId, String panelId, String title);
  }

  /** A command a plugin added. */
  static final class Command {
    final String pluginId;
    final String title;
    final Runnable action;

    Command(String pluginId, String title, Runnable action) {
      this.pluginId = pluginId;
      this.title = title;
      this.action = action;
    }
  }

  /** A panel a plugin added. */
  static final class Panel {
    final String pluginId;
    final String panelId;
    final String title;
    final PanelFactory factory;

    Panel(String pluginId, String panelId, String title, PanelFactory factory) {
      this.pluginId = pluginId;
      this.panelId = panelId;
      this.title = title;
      this.factory = factory;
    }
  }

  private final Context context;
  private final Screen screen;
  private final Handler main = new Handler(Looper.getMainLooper());
  // One worker for all plugins' background tasks; owned here and quit in stop() (ADR-0048).
  private HandlerThread worker;
  private Handler workerHandler;
  private final Map<String, Command> commands = new LinkedHashMap<>();
  private final Map<String, Panel> panels = new LinkedHashMap<>();
  private final List<Consumer<File>> opened = new ArrayList<>();
  private final List<Runnable> closed = new ArrayList<>();
  private final List<Consumer<String>> saved = new ArrayList<>();
  private final List<Consumer<Boolean>> built = new ArrayList<>();
  private final List<Runnable> eventStops = new ArrayList<>();
  private final PluginStore store;
  private final PluginHost host;

  PluginSupport(Context context, Screen screen) {
    this.context = context.getApplicationContext();
    this.screen = screen;
    this.store = new PluginStore(new File(context.getFilesDir(), "plugins"));
    this.host = new PluginHost(store, this, new File(context.getCodeCacheDir(), "plugins"));
  }

  PluginStore store() {
    return store;
  }

  PluginHost host() {
    return host;
  }

  /** Starts the enabled plugins; a plugin that cannot start is reported, the others go on. */
  void start() {
    eventStops.add(AppEvents.shared().onFileSaved(this::fileSaved));
    eventStops.add(AppEvents.shared().onBuildFinished(this::buildFinished));
    for (String problem : host.loadAll()) {
      Log.w(TAG, problem);
    }
  }

  void stop() {
    for (Runnable stopListening : eventStops) {
      stopListening.run();
    }
    eventStops.clear();
    host.unloadAll();
    synchronized (this) {
      if (worker != null) {
        worker.quit();
        worker = null;
        workerHandler = null;
      }
    }
  }

  /** The plugins' commands, for the palette. */
  List<PaletteItem> paletteItems(int icon) {
    List<PaletteItem> items = new ArrayList<>();
    for (Command command : commands.values()) {
      items.add(new PaletteItem(command.title, command.pluginId, icon, command.action));
    }
    for (final Panel panel : panels.values()) {
      items.add(
          new PaletteItem(
              panel.title,
              panel.pluginId,
              icon,
              () -> screen.showPanel(panel.pluginId, panel.panelId, panel.title)));
    }
    return items;
  }

  /** A new fragment of the panel, or null when the plugin is not running or its factory failed. */
  Fragment createPanel(String pluginId, String panelId) {
    Panel panel = panels.get(pluginId + "/" + panelId);
    return panel == null ? null : panel.factory.create();
  }

  void projectOpened(File directory) {
    for (Consumer<File> listener : new ArrayList<>(opened)) {
      listener.accept(directory);
    }
  }

  void projectClosed() {
    for (Runnable listener : new ArrayList<>(closed)) {
      listener.run();
    }
  }

  // The events below can be raised on any thread; the plugins hear them on the main thread.
  private void fileSaved(String path) {
    main.post(
        () -> {
          for (Consumer<String> listener : new ArrayList<>(saved)) {
            listener.accept(path);
          }
        });
  }

  private void buildFinished(boolean success) {
    main.post(
        () -> {
          for (Consumer<Boolean> listener : new ArrayList<>(built)) {
            listener.accept(success);
          }
        });
  }

  // ---- HostServices

  @Override
  public Context applicationContext() {
    return context;
  }

  @Override
  public SharedPreferences preferences(String pluginId) {
    return context.getSharedPreferences("plugin_" + pluginId, Context.MODE_PRIVATE);
  }

  @Override
  public Executor background() {
    return command -> {
      Handler handler;
      synchronized (PluginSupport.this) {
        if (worker == null) {
          worker = new HandlerThread("plugins");
          worker.start();
          workerHandler = new Handler(worker.getLooper());
        }
        handler = workerHandler;
      }
      handler.post(command);
    };
  }

  @Override
  public void runOnMainThread(Runnable action) {
    main.post(action);
  }

  @Override
  public void log(String pluginId, String message) {
    Log.i(TAG, pluginId + ": " + message);
  }

  @Override
  public Registration addCommand(String pluginId, String commandId, String title, Runnable action) {
    final String key = pluginId + "/" + commandId;
    commands.put(key, new Command(pluginId, title, action));
    screen.changed();
    return () -> {
      commands.remove(key);
      screen.changed();
    };
  }

  @Override
  public String currentPath() {
    WorkspaceFragment workspace = screen.workspace();
    return workspace == null ? null : workspace.shownFile();
  }

  @Override
  public String currentText() {
    WorkspaceFragment workspace = screen.workspace();
    return workspace == null ? null : workspace.shownText();
  }

  @Override
  public void replaceCurrentText(String text) {
    WorkspaceFragment workspace = screen.workspace();
    if (workspace != null) {
      workspace.replaceShownText(text);
    }
  }

  @Override
  public void openFile(String relativePath) {
    WorkspaceFragment workspace = screen.workspace();
    if (workspace != null) {
      workspace.openFile(relativePath);
    }
  }

  @Override
  public File projectRoot() {
    return screen.workspace() == null ? null : screen.projectDirectory();
  }

  @Override
  public void writeProjectFile(final String relativePath, String text) throws IOException {
    // May run on a plugin's background thread: only the folder is read here; the screen is touched
    // on the main thread afterwards.
    File root = screen.projectDirectory();
    if (root == null) {
      throw new IOException("no project is open");
    }
    File target = new File(root, relativePath);
    File parent = target.getParentFile();
    if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
      throw new IOException("cannot create " + parent);
    }
    org.codirex.asm.domain.common.AtomicFiles.write(target, text);
    main.post(
        () -> {
          WorkspaceFragment workspace = screen.workspace();
          if (workspace != null) {
            workspace.pathChangedOnDisk(relativePath);
          }
        });
  }

  @Override
  public Registration onProjectOpened(Consumer<File> listener) {
    opened.add(listener);
    return () -> opened.remove(listener);
  }

  @Override
  public Registration onProjectClosed(Runnable listener) {
    closed.add(listener);
    return () -> closed.remove(listener);
  }

  @Override
  public Registration onFileSaved(Consumer<String> listener) {
    saved.add(listener);
    return () -> saved.remove(listener);
  }

  @Override
  public Registration onBuildFinished(Consumer<Boolean> listener) {
    built.add(listener);
    return () -> built.remove(listener);
  }

  @Override
  public Registration addPanel(String pluginId, String panelId, String title, PanelFactory factory) {
    final String key = pluginId + "/" + panelId;
    panels.put(key, new Panel(pluginId, panelId, title, factory));
    screen.changed();
    return () -> {
      panels.remove(key);
      screen.changed();
    };
  }

  @Override
  public Context resourceContext(String pluginId, File resourcesApk, ClassLoader loader)
      throws IOException {
    return PluginResources.create(context, resourcesApk, loader);
  }

  @Override
  public void pluginDisabled(String pluginId, String reason) {
    main.post(
        () ->
            Toast.makeText(context, pluginId + ": " + reason, Toast.LENGTH_LONG).show());
  }
}
