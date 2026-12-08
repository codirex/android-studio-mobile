import re, pathlib

def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)

# GitCommands.originUrl + test
edit("domain/git/src/main/java/org/codirex/asm/domain/git/GitCommands.java", [(
"  public static List<String> remotes() {",
"  /** The address of {@code origin}. */\n  public static List<String> originUrl() {\n    return list(\"remote\", \"get-url\", \"origin\");\n  }\n\n  public static List<String> remotes() {")])
edit("domain/git/src/test/java/org/codirex/asm/domain/git/GitCommandsTest.java", [(
"        GitCommands.diffUntracked(\"a.txt\"));\n  }\n}",
"        GitCommands.diffUntracked(\"a.txt\"));\n  }\n\n  @Test\n  public void originUrlAsksForTheOrigin() {\n    assertEquals(Arrays.asList(\"remote\", \"get-url\", \"origin\"), GitCommands.originUrl());\n  }\n}")])

# gradle
edit("feature/git/build.gradle.kts", [(
"    implementation(project(\":core:ui\"))",
"    implementation(project(\":core:preferences\"))\n    implementation(project(\":core:ui\"))")])

# GitViewModel: saved tokens for fetch/pull/push
edit("feature/git/src/main/java/org/codirex/asm/feature/git/GitViewModel.java", [
("import org.codirex.asm.domain.git.GitCommands;",
 "import org.codirex.asm.core.preferences.GitCredentials;\nimport org.codirex.asm.domain.git.GitCommands;"),
("import org.codirex.asm.domain.git.GitDiff;",
 "import org.codirex.asm.domain.git.GitDiff;\nimport org.codirex.asm.domain.git.GitRemote;"),
("  private final GitRunner runner;\n",
 "  private final GitRunner runner;\n  private final GitCredentials credentials;\n"),
("    runner = new GitRunner(application);\n",
 "    runner = new GitRunner(application);\n    credentials = new GitCredentials(application);\n"),
('act("fetch", GitCommands.fetch(null, true), null);', 'network("fetch", GitCommands.fetch(null, true));'),
('act("pull", GitCommands.pull(rebase), null);', 'network("pull", GitCommands.pull(rebase));'),
('act("push", GitCommands.push("origin", status.branch(), publish, false), null);',
 'network("push", GitCommands.push("origin", status.branch(), publish, false));'),
("  private void publish(GitState next) {",
"""  /** Runs a command that talks to the remote, with the saved token of the host of {@code origin}. */
  private void network(String what, List<String> command) {
    publish(current.withBusy(what));
    runner.run(
        directory,
        GitCommands.originUrl(),
        null,
        found -> {
          String token = "";
          GitRemote remote = found.ok() ? GitRemote.parse(found.text().trim()) : null;
          if (remote != null && !remote.isSsh()) {
            String saved = credentials.token(remote.host());
            token = saved == null ? "" : saved;
          }
          runner.run(
              directory,
              command,
              token,
              null,
              out -> refresh(out.ok() ? null : out.text()));
        });
  }

  private void publish(GitState next) {"""),
])

# ProjectNavigator
edit("feature/project/src/main/java/org/codirex/asm/feature/project/ProjectNavigator.java", [(
"  /** Show the screen that creates a project. */",
"  /** Show the screen that clones a repository into a new project. */\n  void showCloneProject();\n\n  /** Show the screen that creates a project. */")])

# ProjectListFragment menu
edit("feature/project/src/main/java/org/codirex/asm/feature/project/ProjectListFragment.java", [
("                item.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);\n",
 "                item.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);\n                menu.add(Menu.NONE, R.id.action_clone_project, 11, R.string.project_clone)\n                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);\n"),
("                if (item.getItemId() == R.id.action_import_project) {",
 "                if (item.getItemId() == R.id.action_clone_project) {\n                  navigator().showCloneProject();\n                  return true;\n                }\n                if (item.getItemId() == R.id.action_import_project) {"),
])
edit("feature/project/src/main/res/values/ids.xml", [(
'<item name="action_import_project" type="id" />',
'<item name="action_import_project" type="id" />\n    <item name="action_clone_project" type="id" />')])
edit("feature/project/src/main/res/values/strings_transfer.xml", [(
"</resources>", '    <string name="project_clone">Clone from Git…</string>\n</resources>')])
p = pathlib.Path("feature/project/src/main/res/values-ar/strings_transfer.xml")
s = p.read_text()
p.write_text(s.replace("</resources>", '    <string name="project_clone">استنساخ من Git…</string>\n</resources>'))

# MainActivity
edit("app/src/main/java/org/codirex/asm/MainActivity.java", [
("import org.codirex.asm.feature.git.GitFragment;",
 "import org.codirex.asm.feature.git.CloneFragment;\nimport org.codirex.asm.feature.git.GitFragment;\nimport org.codirex.asm.feature.git.GitNavigator;"),
("    implements ProjectNavigator,\n", "    implements ProjectNavigator,\n        GitNavigator,\n"),
("  @Override\n  public void showProject(ProjectName name) {",
"""  @Override
  public void showCloneProject() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new CloneFragment())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void onCloned(String folderName) {
    getSupportFragmentManager().popBackStack();
    if (ProjectName.validate(folderName).isValid()) {
      showProject(ProjectName.of(folderName));
    }
  }

  @Override
  public void showProject(ProjectName name) {"""),
])
