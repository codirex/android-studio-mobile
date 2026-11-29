package org.codirex.asm.feature.editor;

import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import org.codirex.asm.domain.xmlassist.AttrCatalog;
import org.codirex.asm.domain.xmlassist.ResourceIndex;

/**
 * The attributes of the Android framework, read once from the newest SDK platform that is installed
 * (files/sdk/platforms/android-N/data/res/values/attrs.xml, ADR-0030). There is none until the
 * person installs a platform in the SDK manager; the next completion then finds it.
 */
final class AndroidAttrs {

  private static final String TAG = "AndroidAttrs";
  private static AttrCatalog catalog;
  private static ResourceIndex framework;

  private AndroidAttrs() {}

  /** The values folder of the newest installed platform, or null. */
  private static File valuesOf(File filesDirectory) {
    File best = null;
    int bestApi = -1;
    File[] platforms = new File(filesDirectory, "sdk/platforms").listFiles();
    if (platforms != null) {
      for (File platform : platforms) {
        String name = platform.getName();
        if (!name.startsWith("android-")) {
          continue;
        }
        File values = new File(platform, "data/res/values");
        int api;
        try {
          api = Integer.parseInt(name.substring("android-".length()));
        } catch (NumberFormatException e) {
          continue;
        }
        if (new File(values, "attrs.xml").isFile() && api > bestApi) {
          best = values;
          bestApi = api;
        }
      }
    }
    return best;
  }

  /** The catalog, or null if no platform is installed or its attrs.xml cannot be read. */
  static synchronized AttrCatalog get(File filesDirectory) {
    if (catalog != null) {
      return catalog;
    }
    File values = valuesOf(filesDirectory);
    if (values == null) {
      return null;
    }
    File best = new File(values, "attrs.xml");
    try (InputStream in = new FileInputStream(best)) {
      catalog = AttrCatalog.parse(in);
    } catch (IOException | RuntimeException e) {
      Log.w(TAG, "cannot read " + best, e);
    }
    return catalog;
  }

  /**
   * The public resources of the platform for {@code @android:} and {@code ?android:}; empty if no
   * platform is installed or its public.xml cannot be read.
   */
  static synchronized ResourceIndex framework(File filesDirectory) {
    if (framework != null) {
      return framework;
    }
    File values = valuesOf(filesDirectory);
    if (values == null) {
      return ResourceIndex.empty();
    }
    ResourceIndex found = ResourceIndex.frameworkFolder(values);
    StringBuilder summary = new StringBuilder();
    for (String type : found.types()) {
      summary.append(type).append('=').append(found.names(type).size()).append(' ');
    }
    Log.i(TAG, "framework resources of " + values + ": " + summary);
    if (found.isEmpty()) {
      return found;
    }
    framework = found;
    return framework;
  }
}
