package org.codirex.asm.feature.settings;

/** The code style of Java, Kotlin and XML: which formatter runs and how it lays code out. */
public final class FormatterSettingsFragment extends SettingsPage {

  @Override
  int preferences() {
    return R.xml.prefs_formatters;
  }

  @Override
  int title() {
    return R.string.settings_formatters;
  }
}
