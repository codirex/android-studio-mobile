package org.codirex.asm.data.plugin;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.codirex.asm.plugin.api.PanelFactory;
import org.codirex.asm.plugin.api.Registration;

/**
 * What the app gives the plugin host (ADR-0049): the real palette, editor, project, events and
 * docks. The host checks permissions and guards against crashes before it calls these, so an
 * implementation just does the work. Everything that touches the screen runs on the main thread.
 */
public interface HostServices {

  Context applicationContext();

  SharedPreferences preferences(String pluginId);

  Executor background();

  void runOnMainThread(Runnable action);

  void log(String pluginId, String message);

  Registration addCommand(String pluginId, String commandId, String title, Runnable action);

  /** The shown file's path relative to the project, or null. */
  String currentPath();

  String currentText();

  void replaceCurrentText(String text);

  void openFile(String relativePath);

  /** The open project's folder, or null. */
  File projectRoot();

  /** Writes inside the project; the path was checked to stay inside it. */
  void writeProjectFile(String relativePath, String text) throws IOException;

  Registration onProjectOpened(Consumer<File> listener);

  Registration onProjectClosed(Runnable listener);

  Registration onFileSaved(Consumer<String> listener);

  Registration onBuildFinished(Consumer<Boolean> listener);

  Registration addPanel(String pluginId, String panelId, String title, PanelFactory factory);

  /**
   * A context that reads the plugin's own resources from {@code resourcesApk} and loads classes
   * (custom views) through {@code loader}.
   */
  Context resourceContext(String pluginId, File resourcesApk, ClassLoader loader) throws IOException;

  /** A plugin was switched off by the host (it crashed too often); tell the person. */
  void pluginDisabled(String pluginId, String reason);
}
