package org.codirex.asm.domain.plugin;

/**
 * What a plugin asks to be allowed to do (ADR-0049). The plugin lists them in its manifest, the
 * person approves them when installing, and the host checks them at every call of the plugin API.
 *
 * <p>A permission limits the API, not the process: a plugin is code that runs inside the app, so
 * it is only as trustworthy as its author. {@link #risky()} marks the ones the install prompt
 * must show first.
 */
public enum PluginPermission {
  COMMANDS("commands", false),
  EDITOR_READ("editor.read", false),
  EDITOR_WRITE("editor.write", true),
  PROJECT_READ("project.read", false),
  PROJECT_WRITE("project.write", true),
  TERMINAL("terminal", true),
  NETWORK("network", true),
  PANELS("panels", false),
  LANGUAGES("languages", false),
  LANGUAGE_SERVERS("language-servers", true),
  TEMPLATES("templates", false),
  THEMES("themes", false),
  EVENTS("events", false),
  SETTINGS("settings", false);

  private final String id;
  private final boolean risky;

  PluginPermission(String id, boolean risky) {
    this.id = id;
    this.risky = risky;
  }

  /** The name used in {@code plugin.json}. */
  public String id() {
    return id;
  }

  /** Whether the install prompt must warn about it: it changes files, runs programs or uses the network. */
  public boolean risky() {
    return risky;
  }

  /** The permission named {@code id}, or null if there is none. */
  public static PluginPermission forId(String id) {
    for (PluginPermission permission : values()) {
      if (permission.id.equals(id)) {
        return permission;
      }
    }
    return null;
  }
}
