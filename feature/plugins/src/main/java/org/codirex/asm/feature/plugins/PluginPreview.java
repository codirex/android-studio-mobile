package org.codirex.asm.feature.plugins;

import org.codirex.asm.domain.plugin.PluginManifest;

/** A plugin package that was read and checked but not installed: what it is and its icon. */
public final class PluginPreview {

  public final PluginManifest manifest;

  /** The icon's bytes, or null when the plugin has none. */
  public final byte[] icon;

  public PluginPreview(PluginManifest manifest, byte[] icon) {
    this.manifest = manifest;
    this.icon = icon;
  }
}
