package org.codirex.asm.feature.settings;

/**
 * The first page of the settings: one entry per group of settings, in the order a person looks for
 * them (how it looks, how the tools behave, then the project and about pages). Each entry opens a
 * page of its own (ADR-0042).
 */
public final class SettingsHomeFragment extends SettingsPage {

  @Override
  int preferences() {
    return R.xml.prefs_home;
  }

  @Override
  int title() {
    return R.string.settings_title;
  }

  @Override
  void onReady() {
    onTap("home_appearance", () -> open(new AppearanceSettingsFragment()));
    onTap("home_editor", () -> open(new EditorSettingsFragment()));
    onTap("home_terminal", () -> open(new TerminalSettingsFragment()));
    onTap("home_build", () -> open(new BuildSettingsFragment()));
    onTap("home_formatters", () -> open(new FormatterSettingsFragment()));
    onTap("home_native", () -> open(new NativeSettingsFragment()));
    onTap("home_git", () -> navigator().showGitSettings());
    onTap("home_projects", () -> open(new ProjectsSettingsFragment()));
    onTap("home_about", () -> open(new AboutSettingsFragment()));
  }
}
