import pathlib
def edit(path, pairs):
    p = pathlib.Path(path); s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)
edit("domain/git/src/main/java/org/codirex/asm/domain/git/GitCommands.java", [(
"  /** The address of {@code origin}. */",
"""  /** The tags, newest first. */
  public static List<String> tags() {
    return list("tag", "--list", "--sort=-creatordate");
  }

  public static List<String> deleteTag(String name) {
    return list("tag", "-d", ref(name));
  }

  /** The address of {@code origin}. */""")])
edit("domain/git/src/test/java/org/codirex/asm/domain/git/GitCommandsTest.java", [(
"  @Test\n  public void originUrlAsksForTheOrigin() {",
"""  @Test
  public void tagsAreListedAndDeletedByName() {
    assertEquals(Arrays.asList("tag", "--list", "--sort=-creatordate"), GitCommands.tags());
    assertEquals(Arrays.asList("tag", "-d", "v1"), GitCommands.deleteTag("v1"));
  }

  @Test
  public void originUrlAsksForTheOrigin() {""")])
edit("feature/git/src/main/java/org/codirex/asm/feature/git/GitViewModel.java", [(
"  void initialise() {",
"""  /** Gets a list of texts. */
  interface ListCallback {
    void done(List<String> items);
  }

  /** Gets the remotes, each as {name, address}. */
  interface RemotesCallback {
    void done(List<String[]> remotes);
  }

  void loadRemotes(RemotesCallback callback) {
    runner.run(
        directory,
        GitCommands.remotes(),
        null,
        out ->
            callback.done(
                out.ok()
                    ? org.codirex.asm.domain.git.GitRemoteList.parse(out.text())
                    : Collections.<String[]>emptyList()));
  }

  void loadTags(ListCallback callback) {
    runner.run(
        directory,
        GitCommands.tags(),
        null,
        out ->
            callback.done(
                out.ok()
                    ? org.codirex.asm.domain.git.GitRemoteList.parseTags(out.text())
                    : Collections.<String>emptyList()));
  }

  void addRemote(String name, String url) {
    act("remote", GitCommands.addRemote(name, url), null);
  }

  void setRemoteUrl(String name, String url) {
    act("remote", GitCommands.setRemoteUrl(name, url), null);
  }

  void removeRemote(String name) {
    act("remote", GitCommands.removeRemote(name), null);
  }

  void createTag(String name, String message) {
    act("tag", GitCommands.tag(name, message), null);
  }

  void deleteTag(String name) {
    act("tag", GitCommands.deleteTag(name), null);
  }

  void pushTag(String name) {
    network("push", GitCommands.pushTag("origin", name));
  }

  void initialise() {""")])
edit("feature/git/src/main/res/layout/sheet_git_branches.xml", [(
'    <TextView\n        android:id="@+id/empty"',
"""    <com.google.android.material.button.MaterialButton
        android:id="@+id/remotes"
        style="@style/Widget.Material3.Button.TextButton"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginStart="8dp"
        android:text="@string/git_rt_open" />

    <TextView
        android:id="@+id/empty\"""")])
edit("feature/git/src/main/java/org/codirex/asm/feature/git/GitBranchesSheet.java", [(
"    binding.create.setOnClickListener(v -> askName());",
"""    binding.create.setOnClickListener(v -> askName());
    binding.remotes.setOnClickListener(
        v -> {
          new GitRemotesSheet().show(getParentFragmentManager(), "remotes");
          dismiss();
        });""")])
