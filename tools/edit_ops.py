import pathlib
def edit(path, pairs):
    p = pathlib.Path(path); s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)
C = "domain/git/src/main/java/org/codirex/asm/domain/git/GitCommands.java"
edit(C, [
('Arrays.asList("merge", "rebase", "cherry-pick").contains(operation)',
 'Arrays.asList("merge", "rebase", "cherry-pick", "revert").contains(operation)'),
("  public static List<String> cherryPick(String commit) {",
"""  /** Finishes an operation that stopped on a conflict once the conflicts are resolved and staged. */
  public static List<String> continueOperation(String operation) {
    if ("merge".equals(operation)) {
      return list("commit", "--no-edit");
    }
    if (Arrays.asList("rebase", "cherry-pick", "revert").contains(operation)) {
      return list(operation, "--continue");
    }
    throw new IllegalArgumentException("unknown operation " + operation);
  }

  /** Takes {@code ours} or {@code theirs} for a file that is in conflict (stage it afterwards). */
  public static List<String> resolveSide(String path, boolean ours) {
    return list("restore", ours ? "--ours" : "--theirs", "--", path(path));
  }

  /** Moves the current branch to {@code commit}; {@code mode} is soft, mixed or hard. */
  public static List<String> reset(String mode, String commit) {
    if (!Arrays.asList("soft", "mixed", "hard").contains(mode)) {
      throw new IllegalArgumentException("unknown reset mode " + mode);
    }
    return list("reset", "--" + mode, ref(commit));
  }

  public static List<String> cherryPick(String commit) {""")])
edit("domain/git/src/test/java/org/codirex/asm/domain/git/GitCommandsTest.java", [(
"  @Test\n  public void originUrlAsksForTheOrigin() {",
"""  @Test
  public void operationsCanBeContinuedAndAborted() {
    assertEquals(Arrays.asList("commit", "--no-edit"), GitCommands.continueOperation("merge"));
    assertEquals(Arrays.asList("rebase", "--continue"), GitCommands.continueOperation("rebase"));
    assertEquals(Arrays.asList("revert", "--abort"), GitCommands.abort("revert"));
  }

  @Test(expected = IllegalArgumentException.class)
  public void anUnknownOperationCannotBeContinued() {
    GitCommands.continueOperation("bisect");
  }

  @Test
  public void aConflictIsResolvedBySide() {
    assertEquals(Arrays.asList("restore", "--ours", "--", "a.txt"), GitCommands.resolveSide("a.txt", true));
    assertEquals(Arrays.asList("restore", "--theirs", "--", "a.txt"), GitCommands.resolveSide("a.txt", false));
  }

  @Test
  public void resetTakesAKnownMode() {
    assertEquals(Arrays.asList("reset", "--hard", "abc123"), GitCommands.reset("hard", "abc123"));
  }

  @Test(expected = IllegalArgumentException.class)
  public void resetRefusesAnUnknownMode() {
    GitCommands.reset("merge", "abc123");
  }

  @Test
  public void originUrlAsksForTheOrigin() {""")])
edit("terminal/service/src/main/java/org/codirex/asm/terminal/service/GitLauncher.java", [(
'    env.put("GIT_OPTIONAL_LOCKS", "0");',
'    env.put("GIT_OPTIONAL_LOCKS", "0");\n    // Nothing can answer an editor: commits made by continuing an operation keep their message.\n    env.put("GIT_EDITOR", "true");\n    env.put("GIT_MERGE_AUTOEDIT", "no");')])
G = "feature/git/src/main/java/org/codirex/asm/feature/git/"
edit(G + "GitViewModel.java", [
("                publish(new GitState(status, commits, false, null, message));",
 "                publish(new GitState(status, commits, false, null, message, detectOperation()));"),
("  void initialise() {",
"""  /** The operation that stopped halfway in this repository, or null. */
  private String detectOperation() {
    java.io.File git = new java.io.File(directory, ".git");
    if (new java.io.File(git, "MERGE_HEAD").exists()) {
      return "merge";
    }
    if (new java.io.File(git, "rebase-merge").exists() || new java.io.File(git, "rebase-apply").exists()) {
      return "rebase";
    }
    if (new java.io.File(git, "CHERRY_PICK_HEAD").exists()) {
      return "cherry-pick";
    }
    if (new java.io.File(git, "REVERT_HEAD").exists()) {
      return "revert";
    }
    return null;
  }

  void continueOperation() {
    String op = current.operation;
    if (op != null) {
      act("continue", GitCommands.continueOperation(op), null);
    }
  }

  void abortOperation() {
    String op = current.operation;
    if (op != null) {
      act("abort", GitCommands.abort(op), null);
    }
  }

  /** Resolves a conflicted file: {@code "ours"}, {@code "theirs"} (both then staged) or {@code "mark"}. */
  void resolve(String path, String how) {
    final List<String> one = Collections.singletonList(path);
    if ("mark".equals(how)) {
      act("stage", GitCommands.stage(one), null);
      return;
    }
    publish(current.withBusy("resolve"));
    runner.run(
        directory,
        GitCommands.resolveSide(path, "ours".equals(how)),
        null,
        side -> {
          if (!side.ok()) {
            refresh(side.text());
            return;
          }
          runner.run(
              directory,
              GitCommands.stage(one),
              null,
              staged -> refresh(staged.ok() ? null : staged.text()));
        });
  }

  void cherryPick(String commit) {
    act("cherry-pick", GitCommands.cherryPick(commit), null);
  }

  void revertCommit(String commit) {
    act("revert", GitCommands.revert(commit), null);
  }

  void resetTo(String mode, String commit) {
    act("reset", GitCommands.reset(mode, commit), null);
  }

  void branchAt(String name, String commit) {
    act("branch", GitCommands.createBranch(name, commit), null);
  }

  void rebaseOnto(String branch) {
    act("rebase", GitCommands.rebase(branch), null);
  }

  void initialise() {"""),
])
edit("feature/git/src/main/java/org/codirex/asm/feature/git/CommitsAdapter.java", [
("    void open(GitCommit commit);", "    void open(GitCommit commit);\n\n    void actions(GitCommit commit);"),
("    holder.binding.getRoot().setOnClickListener(v -> listener.open(c));",
 "    holder.binding.getRoot().setOnClickListener(v -> listener.open(c));\n    holder.binding.getRoot().setOnLongClickListener(\n        v -> {\n          listener.actions(c);\n          return true;\n        });")])
edit("feature/git/src/main/java/org/codirex/asm/feature/git/ChangesAdapter.java", [
("    void discard(GitStatus.Entry entry);", "    void discard(GitStatus.Entry entry);\n\n    void resolve(GitStatus.Entry entry);"),
("          if (row.staged || e.isConflict()) {\n            return false;\n          }",
 "          if (e.isConflict()) {\n            listener.resolve(e);\n            return true;\n          }\n          if (row.staged) {\n            return false;\n          }")])
edit("feature/git/src/main/java/org/codirex/asm/feature/git/GitBranchesSheet.java", [(
"            model.merge(name);\n            dismiss();\n          });\n",
"""            model.merge(name);
            dismiss();
          });
      labels.add(getString(R.string.git_br_rebase));
      actions.add(
          () -> {
            model.rebaseOnto(name);
            dismiss();
          });
""")])
edit("feature/git/src/main/res/layout/fragment_git.xml", [(
'    <TextView\n        android:id="@+id/error"',
"""    <LinearLayout
        android:id="@+id/opBanner"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginStart="16dp"
        android:layout_marginTop="8dp"
        android:layout_marginEnd="16dp"
        android:background="?attr/colorSecondaryContainer"
        android:orientation="vertical"
        android:padding="12dp"
        android:visibility="gone">

        <TextView
            android:id="@+id/opText"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:textAppearance="?attr/textAppearanceBodyMedium"
            android:textColor="?attr/colorOnSecondaryContainer" />

        <LinearLayout
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:orientation="horizontal">

            <com.google.android.material.button.MaterialButton
                android:id="@+id/opContinue"
                style="@style/Widget.Material3.Button.TonalButton"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:text="@string/git_op_continue" />

            <com.google.android.material.button.MaterialButton
                android:id="@+id/opAbort"
                style="@style/Widget.Material3.Button.TextButton"
                android:layout_width="wrap_content"
                android:layout_height="wrap_content"
                android:text="@string/git_op_abort" />
        </LinearLayout>
    </LinearLayout>

    <TextView
        android:id="@+id/error\"""")])
edit(G + "GitFragment.java", [
("              @Override\n              public void discard(GitStatus.Entry entry) {",
"""              public void resolve(GitStatus.Entry entry) {
                String[] labels = {
                  getString(R.string.git_res_mine),
                  getString(R.string.git_res_theirs),
                  getString(R.string.git_res_mark)
                };
                String[] how = {"ours", "theirs", "mark"};
                new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(entry.path())
                    .setItems(labels, (d, which) -> model.resolve(entry.path(), how[which]))
                    .show();
              }

              @Override
              public void discard(GitStatus.Entry entry) {"""),
("            commit ->\n                GitDiffSheet.of(null, false, false, commit.hash(), commit.shortHash() + \"  \" + commit.subject())\n                    .show(getChildFragmentManager(), \"diff\"));",
"""            new CommitsAdapter.Listener() {
              @Override
              public void open(org.codirex.asm.domain.git.GitCommit commit) {
                GitDiffSheet.of(null, false, false, commit.hash(), commit.shortHash() + "  " + commit.subject())
                    .show(getChildFragmentManager(), "diff");
              }

              @Override
              public void actions(org.codirex.asm.domain.git.GitCommit commit) {
                commitActions(commit);
              }
            });"""),
("    binding.init.setOnClickListener(v -> model.initialise());",
"""    binding.init.setOnClickListener(v -> model.initialise());
    binding.opContinue.setOnClickListener(v -> model.continueOperation());
    binding.opAbort.setOnClickListener(
        v -> {
          GitState now = model.state().getValue();
          if (now == null || now.operation == null) {
            return;
          }
          new MaterialAlertDialogBuilder(requireContext())
              .setMessage(getString(R.string.git_op_abort_ask, now.operation))
              .setPositiveButton(R.string.git_op_abort, (d, w) -> model.abortOperation())
              .setNegativeButton(android.R.string.cancel, null)
              .show();
        });"""),
("    lastBusy = state.busy;",
"""    lastBusy = state.busy;
    binding.opBanner.setVisibility(state.operation != null ? View.VISIBLE : View.GONE);
    if (state.operation != null) {
      binding.opText.setText(getString(R.string.git_op_text, state.operation));
      binding.opContinue.setEnabled(idle && (state.status == null || state.status.conflicts().isEmpty()));
    }"""),
("  private void updateCommit(GitState state) {",
"""  /** What can be done with a commit of the history. */
  private void commitActions(org.codirex.asm.domain.git.GitCommit commit) {
    String[] labels = {
      getString(R.string.git_cm_pick),
      getString(R.string.git_cm_revert),
      getString(R.string.git_cm_branch),
      getString(R.string.git_cm_reset_soft),
      getString(R.string.git_cm_reset_mixed),
      getString(R.string.git_cm_reset_hard)
    };
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(commit.shortHash() + "  " + commit.subject())
        .setItems(
            labels,
            (d, which) -> {
              switch (which) {
                case 0:
                  model.cherryPick(commit.hash());
                  break;
                case 1:
                  model.revertCommit(commit.hash());
                  break;
                case 2:
                  askBranchAt(commit);
                  break;
                case 3:
                  model.resetTo("soft", commit.hash());
                  break;
                case 4:
                  model.resetTo("mixed", commit.hash());
                  break;
                default:
                  new MaterialAlertDialogBuilder(requireContext())
                      .setMessage(R.string.git_cm_hard_ask)
                      .setPositiveButton(
                          R.string.git_cm_reset_hard, (x, y) -> model.resetTo("hard", commit.hash()))
                      .setNegativeButton(android.R.string.cancel, null)
                      .show();
              }
            })
        .show();
  }

  private void askBranchAt(org.codirex.asm.domain.git.GitCommit commit) {
    final android.widget.EditText input = new android.widget.EditText(requireContext());
    input.setSingleLine(true);
    input.setHint(R.string.git_cm_branch_name);
    int pad = (int) (20 * getResources().getDisplayMetrics().density);
    android.widget.FrameLayout box = new android.widget.FrameLayout(requireContext());
    box.setPadding(pad, pad / 2, pad, 0);
    box.addView(input);
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.git_cm_branch)
        .setView(box)
        .setPositiveButton(
            android.R.string.ok,
            (d, w) -> {
              String name = input.getText().toString().trim();
              if (org.codirex.asm.domain.git.GitCommands.isSafeRef(name)) {
                model.branchAt(name, commit.hash());
              }
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void updateCommit(GitState state) {"""),
])
