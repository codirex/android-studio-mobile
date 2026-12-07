def edit(path, old, new, count=1):
    t = open(path).read()
    assert old in t, (path, old)
    open(path, 'w').write(t.replace(old, new, count))

edit('settings.gradle.kts', 'include(":feature:onboarding")\n', 'include(":feature:onboarding")\ninclude(":feature:git")\n')
edit('app/build.gradle.kts', '    implementation(project(":feature:onboarding"))\n', '    implementation(project(":feature:onboarding"))\n    implementation(project(":feature:git"))\n')

m = 'app/src/main/java/org/codirex/asm/MainActivity.java'
edit(m, 'import org.codirex.asm.feature.filetree.FileTreeNavigator;\n', 'import org.codirex.asm.feature.filetree.FileTreeNavigator;\nimport org.codirex.asm.feature.git.GitFragment;\n')
edit(m, '''  /**
   * Offers the common Gradle tasks''', '''  /** Opens git for the open project: changes, commit, history (ADR-0044). */
  void showGit() {
    WorkspaceFragment workspace = workspace();
    if (workspace == null) {
      return;
    }
    File directory = new File(getFilesDir(), "projects/" + workspace.project().value());
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, GitFragment.newInstance(directory.getPath()))
        .addToBackStack(null)
        .commit();
  }

  /**
   * Offers the common Gradle tasks''')
edit(m, '''            getString(R.string.palette_terminal), "", R.drawable.ic_dock_terminal, this::showTerminal));
''', '''            getString(R.string.palette_terminal), "", R.drawable.ic_dock_terminal, this::showTerminal));
    items.add(new PaletteItem(getString(R.string.palette_git), "", R.drawable.ic_git, this::showGit));
''')
edit('app/src/main/res/values/strings_palette.xml', '</resources>', '    <string name="palette_git">Git: changes, commit, history</string>\n</resources>')
edit('app/src/main/res/values-ar/strings_palette.xml', '</resources>', '    <string name="palette_git">Git: التغييرات والـ commit والسجل</string>\n</resources>')

g = 'domain/git/src/main/java/org/codirex/asm/domain/git/GitCommands.java'
edit(g, '  /** What one commit changed. */', '''  /** An untracked file as one big addition (git exits with 1 when the files differ). */
  public static List<String> diffUntracked(String path) {
    return list("diff", "--no-color", "--no-ext-diff", "--no-index", "--", "/dev/null", path(path));
  }

  /** What one commit changed. */''')
t = 'domain/git/src/test/java/org/codirex/asm/domain/git/GitCommandsTest.java'
src = open(t).read().rstrip()
assert src.endswith('}')
src = src[:-1] + '''
  @Test
  public void anUntrackedFileIsComparedWithNothing() {
    assertEquals(
        Arrays.asList("diff", "--no-color", "--no-ext-diff", "--no-index", "--", "/dev/null", "a.txt"),
        GitCommands.diffUntracked("a.txt"));
  }
}
'''
open(t, 'w').write(src)
