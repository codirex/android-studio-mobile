package org.codirex.asm.feature.plugins;

import android.net.Uri;
import java.util.List;
import java.util.Set;
import org.codirex.asm.domain.plugin.PluginPermission;

/**
 * What the plugins screen needs from the app (ADR-0010). The app owns the plugin store and the
 * running host; the screen only asks. Every callback arrives on the main thread.
 */
public interface PluginsHost {

  /** Result of work that can fail: {@code error} is null on success. */
  interface Result<T> {
    void done(T value, String error);
  }

  /** The installed plugins, by name. */
  List<PluginInfo> plugins();

  /** Reads the package at {@code file} and checks it, without installing, to show what it asks for. */
  void inspect(Uri file, Result<PluginPreview> result);

  /**
   * Installs the package with the permissions the person approved, and starts it. On success the
   * value is set; if it was installed but could not start, {@code error} says why as well.
   * {@code source} is {@code file} or {@code catalog}.
   */
  void install(Uri file, Set<PluginPermission> approved, String source, Result<PluginInfo> result);

  void setEnabled(String pluginId, boolean enabled, Result<Void> result);

  void uninstall(String pluginId, Result<Void> result);

  /** The lines of the plugin's settings page, from its manifest. */
  List<org.codirex.asm.domain.plugin.PluginSetting> settings(String pluginId);

  /** Where the plugin's settings are kept: the same preferences the plugin reads. */
  android.content.SharedPreferences preferences(String pluginId);
}
