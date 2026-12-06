package org.codirex.asm.feature.settings;

/** Text size, tab width, word wrap and line numbers. The editor reads them when it opens. */
public final class EditorSettingsFragment extends SettingsPage {

  @Override
  int preferences() {
    return R.xml.prefs_editor;
  }

  @Override
  int title() {
    return R.string.settings_editor;
  }
}
