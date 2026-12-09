import pathlib
def edit(path, pairs):
    p = pathlib.Path(path); s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)
edit("domain/git/src/main/java/org/codirex/asm/domain/git/GitCommands.java", [
("  /** The changes of one file or, with a null path, of everything, in the work tree or in the index. */",
"""  /** Who last changed each line of a file (machine readable, one full record per line). */
  public static List<String> blame(String path) {
    return list("blame", "--line-porcelain", "--", path(path));
  }

  /** The changes of one file or, with a null path, of everything, in the work tree or in the index. */""")])
edit("domain/git/src/test/java/org/codirex/asm/domain/git/GitCommandsTest.java", [(
"  @Test\n  public void originUrlAsksForTheOrigin() {",
"""  @Test
  public void blameReadsOneFile() {
    assertEquals(
        Arrays.asList("blame", "--line-porcelain", "--", "a/b.txt"), GitCommands.blame("a/b.txt"));
  }

  @Test
  public void originUrlAsksForTheOrigin() {""")])
G = "feature/git/src/main/java/org/codirex/asm/feature/git/"
edit(G + "GitViewModel.java", [(
"  /** Stages (or, with {@code reverse}, unstages) one hunk of a file. */",
"""  /** Loads who last changed each line of a file. */
  void loadBlame(
      String path,
      java.util.function.BiConsumer<List<org.codirex.asm.domain.git.GitBlame.Line>, String> done) {
    runner.run(
        directory,
        GitCommands.blame(path),
        null,
        out ->
            done.accept(
                out.ok()
                    ? org.codirex.asm.domain.git.GitBlame.parse(out.text())
                    : Collections.<org.codirex.asm.domain.git.GitBlame.Line>emptyList(),
                out.ok() ? null : out.text()));
  }

  /** Loads the commits that changed one file. */
  void loadFileHistory(
      String path,
      java.util.function.BiConsumer<List<org.codirex.asm.domain.git.GitCommit>, String> done) {
    runner.run(
        directory,
        GitCommands.log(200, null, path),
        null,
        out ->
            done.accept(
                out.ok()
                    ? org.codirex.asm.domain.git.GitCommit.parse(out.text())
                    : Collections.<org.codirex.asm.domain.git.GitCommit>emptyList(),
                out.ok() ? null : out.text()));
  }

  /** Stages (or, with {@code reverse}, unstages) one hunk of a file. */""")])
edit("feature/git/src/main/res/layout/sheet_git_diff.xml", [(
'    <TextView\n        android:id="@+id/note"',
"""    <LinearLayout
        android:id="@+id/fileActions"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:orientation="horizontal"
        android:paddingStart="8dp"
        android:paddingEnd="8dp"
        android:visibility="gone">

        <com.google.android.material.button.MaterialButton
            android:id="@+id/blame"
            style="@style/Widget.Material3.Button.TextButton"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="@string/git_blame" />

        <com.google.android.material.button.MaterialButton
            android:id="@+id/history"
            style="@style/Widget.Material3.Button.TextButton"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="@string/git_file_history" />
    </LinearLayout>

    <TextView
        android:id="@+id/note\"""")])
edit(G + "GitDiffSheet.java", [
("    binding.title.setText(args.getString(TITLE));",
"""    binding.title.setText(args.getString(TITLE));
    final String filePath = args.getString(PATH);
    boolean fileLevel = filePath != null && commit == null && !untracked;
    binding.fileActions.setVisibility(fileLevel ? View.VISIBLE : View.GONE);
    binding.blame.setOnClickListener(
        v -> GitBlameSheet.of(filePath).show(getParentFragmentManager(), "blame"));
    binding.history.setOnClickListener(v -> showHistory(filePath));"""),
("  private void load() {",
"""  /** The commits that changed the file; a tap opens one of them. */
  private void showHistory(String path) {
    model.loadFileHistory(
        path,
        (commits, error) -> {
          if (binding == null) {
            return;
          }
          if (commits.isEmpty()) {
            binding.note.setVisibility(View.VISIBLE);
            binding.note.setText(error != null ? error : getString(R.string.git_file_history_empty));
            return;
          }
          String[] labels = new String[commits.size()];
          for (int i = 0; i < labels.length; i++) {
            labels[i] = commits.get(i).shortHash() + "  " + commits.get(i).subject();
          }
          new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
              .setTitle(path)
              .setItems(
                  labels,
                  (d, which) -> {
                    org.codirex.asm.domain.git.GitCommit c = commits.get(which);
                    GitDiffSheet.of(null, false, false, c.hash(), c.shortHash() + "  " + c.subject())
                        .show(getParentFragmentManager(), "diff");
                  })
              .show();
        });
  }

  private void load() {"""),
])
