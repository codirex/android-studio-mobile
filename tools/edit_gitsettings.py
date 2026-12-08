import pathlib
def edit(path, pairs):
    p = pathlib.Path(path); s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)
S = "feature/settings/src/main/"
edit(S + "java/org/codirex/asm/feature/settings/SettingsNavigator.java", [(
"  /** Show the template manager. */",
"  /** Show the git settings (author, first branch, access tokens). */\n  void showGitSettings();\n\n  /** Show the template manager. */")])
edit(S + "java/org/codirex/asm/feature/settings/SettingsHomeFragment.java", [(
'    onTap("home_projects"',
'    onTap("home_git", () -> navigator().showGitSettings());\n    onTap("home_projects"')])
edit(S + "res/xml/prefs_home.xml", [(
'        <Preference\n            app:iconSpaceReserved="false"\n            app:key="home_projects"',
'        <Preference\n            app:iconSpaceReserved="false"\n            app:key="home_git"\n            app:summary="@string/settings_git_summary"\n            app:title="@string/settings_git" />\n        <Preference\n            app:iconSpaceReserved="false"\n            app:key="home_projects"')])
for lang, a, b in (("values", "Git", "Author, branch and access tokens"), ("values-ar", "Git", "الكاتب والفرع ورموز الوصول")):
    p = pathlib.Path(S + "res/%s/strings.xml" % lang)
    s = p.read_text()
    assert s.count("</resources>") == 1
    p.write_text(s.replace("</resources>", '    <string name="settings_git">%s</string>\n    <string name="settings_git_summary">%s</string>\n</resources>' % (a, b)))
M = "app/src/main/java/org/codirex/asm/MainActivity.java"
edit(M, [
("import org.codirex.asm.feature.git.GitNavigator;",
 "import org.codirex.asm.feature.git.GitNavigator;\nimport org.codirex.asm.feature.git.GitSettingsFragment;"),
("  @Override\n  public void showEnvironment() {",
"""  @Override
  public void showGitSettings() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new GitSettingsFragment())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void showEnvironment() {"""),
])
