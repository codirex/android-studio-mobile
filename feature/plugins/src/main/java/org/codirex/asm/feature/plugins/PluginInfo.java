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

  public PluginInfo(
      String id,
      String name,
      String version,
      String author,
      String description,
      boolean enabled,
      boolean running,
      int crashes,
      List<String> permissions) {
    this.id = id;
    this.name = name;
    this.version = version;
    this.author = author;
    this.description = description;
    this.enabled = enabled;
    this.running = running;
    this.crashes = crashes;
    this.permissions = permissions;
  }
}
