package org.codirex.asm.feature.settings;

import androidx.preference.Preference;
import org.codirex.asm.core.preferences.AsmSettings;

/** Theme and language. Both apply at once. */
public final class AppearanceSettingsFragment extends SettingsPage {

  @Override
  int preferences() {
    return R.xml.prefs_appearance;
  }

  @Override
  int title() {
    return R.string.settings_appearance;
  }

  @Override
  void onReady() {
    Preference theme = findPreference(AsmSettings.THEME);
    if (theme != null) {
      theme.setOnPreferenceChangeListener(
          (preference, value) -> {
            Appearance.applyTheme((String) value);
            return true;
          });
    }
    Preference language = findPreference(AsmSettings.LANGUAGE);
    if (language != null) {
      language.setOnPreferenceChangeListener(
          (preference, value) -> {
            Appearance.applyLanguage((String) value);
            return true;
          });
    }
  }
}
