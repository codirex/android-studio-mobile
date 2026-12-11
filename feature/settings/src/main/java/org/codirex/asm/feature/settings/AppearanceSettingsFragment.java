package org.codirex.asm.feature.settings;

import android.view.View;
import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;
import com.google.android.material.color.DynamicColors;
import org.codirex.asm.core.preferences.AsmSettings;

/** Theme, accent colour, wallpaper colours and language. All of them apply at once. */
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
    ChoiceChipsPreference theme = findPreference(AsmSettings.THEME);
    if (theme != null) {
      theme.setChoices(
          getResources().getTextArray(R.array.appearance_theme_chips),
          getResources().getStringArray(R.array.appearance_theme_chip_values));
      theme.setOnPreferenceChangeListener(
          (preference, value) -> {
            Appearance.applyTheme((String) value);
            recreateSoon();
            return true;
          });
    }

    AccentPreference accent = findPreference(Appearance.ACCENT);
    SwitchPreferenceCompat dynamic = findPreference(Appearance.DYNAMIC_COLOR);
    boolean available = DynamicColors.isDynamicColorAvailable();
    if (dynamic != null) {
      dynamic.setVisible(available);
      dynamic.setOnPreferenceChangeListener(
          (preference, value) -> {
            if (accent != null) {
              accent.setEnabled(!((Boolean) value));
            }
            recreateSoon();
            return true;
          });
    }
    if (accent != null) {
      accent.setEnabled(!(available && dynamic != null && dynamic.isChecked()));
      accent.setOnPreferenceChangeListener(
          (preference, value) -> {
            recreateSoon();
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

  /** Recreates the screen once the new value is stored, so it starts with the new colours. */
  private void recreateSoon() {
    View view = getView();
    if (view != null) {
      view.post(
          () -> {
            if (isAdded()) {
              requireActivity().recreate();
            }
          });
    }
  }
}
