package org.codirex.asm.feature.settings;

import androidx.annotation.NonNull;
import androidx.preference.PreferenceManager;

/** The terminal's text size, and the door to its environment variables. */
public final class TerminalSettingsFragment extends SettingsPage {

  @Override
  int preferences() {
    return R.xml.prefs_terminal;
  }

  @Override
  int title() {
    return R.string.settings_terminal;
  }

  @Override
  void prepare(@NonNull PreferenceManager manager) {
    manager.setPreferenceDataStore(new TerminalTextSizeStore(requireContext()));
  }

  @Override
  void onReady() {
    onTap("terminal_environment", () -> navigator().showEnvironment());
  }
}
