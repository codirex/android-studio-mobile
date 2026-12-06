package org.codirex.asm.feature.settings;

/** What exporting a project includes, and the door to the template manager. */
public final class ProjectsSettingsFragment extends SettingsPage {

  @Override
  int preferences() {
    return R.xml.prefs_projects;
  }

  @Override
  int title() {
    return R.string.settings_projects;
  }

  @Override
  void onReady() {
    onTap("projects_templates", () -> navigator().showTemplates());
  }
}
