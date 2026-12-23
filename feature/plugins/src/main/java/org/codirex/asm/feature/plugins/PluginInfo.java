package org.codirex.asm.feature.plugins;

import java.util.List;

/** One installed plugin, as the plugins screen shows it. */
public final class PluginInfo {

  public final String id;
  public final String name;
  public final String version;
  public final String author;
  public final String description;
  public final boolean enabled;
  public final boolean running;
  public final int crashes;

  /** Every permission the person approved, as the ids of plugin.json. */
  public final List<String> permissions;

  /** How many of those change things or reach outside (the ones the install prompt warns about). */
  public final int riskyCount;

  /** The icon file, or null for the default icon. */
  public final String iconPath;

  /** Whether the plugin declares a settings page. */
  public final boolean hasSettings;

  public PluginInfo(
      String id,
      String name,
      String version,
      String author,
      String description,
      boolean enabled,
      boolean running,
      int crashes,
      List<String> permissions,
      int riskyCount,
      String iconPath,
      boolean hasSettings) {
    this.id = id;
    this.name = name;
    this.version = version;
    this.author = author;
    this.description = description;
    this.enabled = enabled;
    this.running = running;
    this.crashes = crashes;
    this.permissions = permissions;
    this.riskyCount = riskyCount;
    this.iconPath = iconPath;
    this.hasSettings = hasSettings;
  }
}
