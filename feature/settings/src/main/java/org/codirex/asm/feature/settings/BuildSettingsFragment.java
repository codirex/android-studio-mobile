package org.codirex.asm.feature.settings;

import android.content.Context;
import androidx.preference.Preference;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** How projects are built and synced, and the doors to the toolchain and the Android SDK. */
public final class BuildSettingsFragment extends SettingsPage {

  @Override
  int preferences() {
    return R.xml.prefs_build;
  }

  @Override
  int title() {
    return R.string.settings_build;
  }

  @Override
  void onReady() {
    onTap("build_toolchain", () -> navigator().showToolchain());
    onTap("build_sdk", () -> navigator().showSdk());
    Context context = requireContext();
    File files = context.getFilesDir();
    describe("build_toolchain", installedJdks(new File(files, "usr/lib/jvm")),
        R.string.settings_build_toolchain_summary);
    describe("build_sdk", installedSdk(new File(files, "sdk")), R.string.settings_build_sdk_summary);
  }

  private void describe(String key, String found, int fallback) {
    Preference preference = findPreference(key);
    if (preference != null) {
      preference.setSummary(found.isEmpty() ? getString(fallback) : found);
    }
  }

  /** The JDKs in the folder, such as {@code JDK 17, 21}; empty if there are none. */
  static String installedJdks(File folder) {
    List<String> versions = new ArrayList<>();
    File[] children = folder.listFiles();
    if (children != null) {
      for (File child : children) {
        String number = child.getName().replaceAll("^\\D*(\\d+).*$", "$1");
        if (new File(child, "bin/java").isFile() && number.matches("\\d{1,3}")) {
          versions.add(number);
        }
      }
    }
    versions.sort((a, b) -> Integer.compare(Integer.parseInt(a), Integer.parseInt(b)));
    return versions.isEmpty() ? "" : "JDK " + String.join(", ", versions);
  }

  /** The newest platform and build tools of the SDK folder; empty if it has neither. */
  static String installedSdk(File sdk) {
    String platform = newest(new File(sdk, "platforms"));
    String tools = newest(new File(sdk, "build-tools"));
    List<String> parts = new ArrayList<>();
    if (!platform.isEmpty()) {
      parts.add(platform);
    }
    if (!tools.isEmpty()) {
      parts.add("build-tools " + tools);
    }
    return String.join(" · ", parts);
  }

  private static String newest(File folder) {
    String[] names = folder.list();
    if (names == null || names.length == 0) {
      return "";
    }
    Arrays.sort(names);
    return names[names.length - 1];
  }
}
