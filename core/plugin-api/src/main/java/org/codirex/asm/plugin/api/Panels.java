package org.codirex.asm.plugin.api;

/** Screens of the plugin's own, opened from the command palette (permission {@code panels}). */
public interface Panels {

  /**
   * Adds a panel. It shows as an item of the command palette named {@code title}; choosing it opens
   * the fragment {@code factory} makes.
   */
  Registration add(String id, String title, PanelFactory factory);
}
