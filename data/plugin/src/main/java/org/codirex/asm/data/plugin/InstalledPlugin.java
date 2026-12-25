package org.codirex.asm.data.plugin;

import java.io.File;
import java.util.Collections;
import java.util.Set;
import org.codirex.asm.domain.plugin.PluginManifest;
import org.codirex.asm.domain.plugin.PluginPermission;

/** A plugin that is installed: its manifest, its folder and what the host remembers about it. */
public final class InstalledPlugin {

  private final PluginManifest manifest;
  private final File directory;
  private final boolean enabled;
  private final Set<PluginPermission> approved;
  private final int crashes;
  private final String source;

  InstalledPlugin(
      PluginManifest manifest,
      File directory,
      boolean enabled,
      Set<PluginPermission> approved,
      int crashes,
      String source) {
    this.manifest = manifest;
    this.directory = directory;
    this.enabled = enabled;
    this.approved = Collections.unmodifiableSet(approved);
    this.crashes = crashes;
    this.source = source;
  }

  public PluginManifest manifest() {
    return manifest;
  }

  /** The folder with the unpacked package. */
  public File directory() {
    return directory;
  }

  public boolean enabled() {
    return enabled;
  }

  /** What the person approved at install. The host checks calls against this, not the manifest. */
  public Set<PluginPermission> approved() {
    return approved;
  }

  /** Times the plugin threw since it was last switched on. */
  public int crashes() {
    return crashes;
  }

  /** {@code file} or {@code catalog}: where the package came from. */
  public String source() {
    return source;
  }

  /** The code of the plugin, or null if it only carries data. */
  public File dexFile() {
    File dex = new File(directory, PluginPackage.DEX);
    return dex.isFile() ? dex : null;
  }

  /** The icon file, or null when the plugin has none. */
  public File iconFile() {
    if (manifest.icon().isEmpty()) {
      return null;
    }
    File icon = new File(directory, manifest.icon());
    return icon.isFile() ? icon : null;
  }

  /** The plugin's resources APK, or null when it has none. */
  public File resourcesFile() {
    if (manifest.resources().isEmpty()) {
      return null;
    }
    File resources = new File(directory, manifest.resources());
    return resources.isFile() ? resources : null;
  }

  public boolean allows(PluginPermission permission) {
    return approved.contains(permission);
  }
}
