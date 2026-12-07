package org.codirex.asm.feature.settings;

/** C and C++: language standards, clangd, clang-tidy, CMake and the ABIs a native build produces. */
public final class NativeSettingsFragment extends SettingsPage {

  @Override
  int preferences() {
    return R.xml.prefs_native;
  }

  @Override
  int title() {
    return R.string.settings_native;
  }
}
