package org.codirex.asm.plugin.api;

/** Screens of the plugin's own, shown from the dock (permission {@code panels}). */
public interface Panels {

  /** Adds a panel. {@code factory} is called each time the panel is shown. */
  Registration add(String id, String title, PanelFactory factory);
}
