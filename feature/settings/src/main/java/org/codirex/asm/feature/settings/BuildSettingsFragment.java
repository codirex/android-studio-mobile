package org.codirex.asm.feature.settings;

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
  }
}
