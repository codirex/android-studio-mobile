package org.codirex.asm.plugin.api;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.concurrent.Executor;

/**
 * What the IDE offers a plugin (ADR-0049). Every part needs the permission named in its comment;
 * without it the call throws {@link SecurityException}. A part that works on the open project or
 * file does nothing useful while there is none, and says so in its comment.
 */
public interface PluginContext {

  /** The version of this API that the IDE speaks. */
  int apiVersion();

  /** The application context. Use it for resources of the IDE, not for the plugin's own. */
  Context androidContext();

  /** A folder only this plugin may use. It stays when the IDE restarts. */
  File dataDirectory();

  /** Preferences only this plugin can read. */
  SharedPreferences preferences();

  /**
   * A context that reads the plugin's own resources (the APK named by {@code resources} in
   * plugin.json): layouts, drawables, strings, dimensions and its theme {@code PluginTheme}. Inflate
   * with {@code LayoutInflater.from(pluginContext())}. Use the framework's widgets in layouts;
   * the IDE's own libraries (Material, AppCompat) are not part of the plugin's resources. Throws
   * {@link IllegalStateException} when the plugin has none.
   */
  Context pluginContext();

  /** Where to run anything slow. Results go back to the screen with {@link #runOnMainThread}. */
  Executor background();

  void runOnMainThread(Runnable action);

  /** Writes a line to the IDE's log, marked with the plugin's id. */
  void log(String message);

  /** Permission {@code commands}: items of the command palette. */
  Commands commands();

  /** Permissions {@code editor.read} and {@code editor.write}: the file that is open. */
  EditorAccess editor();

  /** Permissions {@code project.read} and {@code project.write}: the open project's folder. */
  ProjectAccess project();

  /** Permission {@code events}: be told when something happens in the IDE. */
  Events events();

  /** Permission {@code panels}: a screen of the plugin's own. */
  Panels panels();
}
