package org.codirex.asm;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.view.LayoutInflater;
import java.io.File;
import java.io.IOException;

/**
 * A context over a plugin's own resources (ADR-0049). It looks like a normal context to the
 * plugin's code: layouts inflate, drawables and strings resolve, and the views a layout names are
 * loaded through the plugin's class loader. It is separate from the IDE's resources, so the theme
 * is the plugin's: {@code PluginTheme} when its APK defines one, else a plain platform theme that
 * follows the IDE's light or dark mode.
 */
final class PluginResources extends ContextWrapper {

  private final Resources resources;
  private final Resources.Theme theme;
  private final ClassLoader loader;
  private LayoutInflater inflater;

  /** Reads the APK at {@code apk}; throws {@link IOException} when it is not a usable APK. */
  static Context create(Context host, File apk, ClassLoader loader) throws IOException {
    PackageManager manager = host.getPackageManager();
    String path = apk.getAbsolutePath();
    PackageInfo info = manager.getPackageArchiveInfo(path, 0);
    if (info == null || info.applicationInfo == null) {
      throw new IOException(apk.getName() + " is not a valid APK");
    }
    ApplicationInfo app = info.applicationInfo;
    app.sourceDir = path;
    app.publicSourceDir = path;
    Resources resources;
    try {
      resources = manager.getResourcesForApplication(app);
    } catch (PackageManager.NameNotFoundException e) {
      throw new IOException("cannot read the resources of " + apk.getName(), e);
    }
    return new PluginResources(host, resources, app.packageName, loader);
  }

  private PluginResources(Context host, Resources resources, String packageName, ClassLoader loader) {
    super(host);
    this.resources = resources;
    this.loader = loader;
    this.theme = resources.newTheme();
    int style = resources.getIdentifier("PluginTheme", "style", packageName);
    if (style == 0) {
      int night = host.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
      style =
          night == Configuration.UI_MODE_NIGHT_YES
              ? android.R.style.Theme_DeviceDefault_NoActionBar
              : android.R.style.Theme_DeviceDefault_Light_NoActionBar;
    }
    theme.applyStyle(style, true);
  }

  @Override
  public Resources getResources() {
    return resources;
  }

  @Override
  public AssetManager getAssets() {
    return resources.getAssets();
  }

  @Override
  public Resources.Theme getTheme() {
    return theme;
  }

  @Override
  public ClassLoader getClassLoader() {
    return loader;
  }

  @Override
  public synchronized Object getSystemService(String name) {
    if (LAYOUT_INFLATER_SERVICE.equals(name)) {
      if (inflater == null) {
        inflater = LayoutInflater.from(getBaseContext()).cloneInContext(this);
      }
      return inflater;
    }
    return super.getSystemService(name);
  }
}
