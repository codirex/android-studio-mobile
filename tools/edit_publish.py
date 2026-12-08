import pathlib
def edit(path, pairs):
    p = pathlib.Path(path); s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)
G = "feature/git/src/main/java/org/codirex/asm/feature/git/"
edit(G + "GitViewModel.java", [(
"  void initialise() {",
"""  /**
   * Makes the repository {@code name} on GitHub with the saved token of github.com, sets it as
   * {@code origin} and pushes the current branch to it.
   */
  void publishToGitHub(String name, boolean isPrivate) {
    final String token = credentials.token("github.com");
    if (token == null || token.isEmpty()) {
      publish(current.withError(getApplication().getString(R.string.git_gh_no_token)));
      return;
    }
    final GitStatus status = current.status;
    if (status == null || status.isDetached()) {
      return;
    }
    publish(current.withBusy("publish"));
    new Thread(
            () -> {
              final GitHubClient.Result made = GitHubClient.createRepository(token, name, isPrivate);
              new android.os.Handler(android.os.Looper.getMainLooper())
                  .post(
                      () -> {
                        if (made.url == null) {
                          publish(current.withError(made.error));
                          return;
                        }
                        runner.run(
                            directory,
                            GitCommands.addRemote("origin", made.url),
                            null,
                            added -> {
                              if (added.ok()) {
                                pushNew(status.branch());
                              } else {
                                runner.run(
                                    directory,
                                    GitCommands.setRemoteUrl("origin", made.url),
                                    null,
                                    set -> {
                                      if (set.ok()) {
                                        pushNew(status.branch());
                                      } else {
                                        refresh(set.text());
                                      }
                                    });
                              }
                            });
                      });
            },
            "github-publish")
        .start();
  }

  private void pushNew(String branch) {
    network("push", GitCommands.push("origin", branch, true, false));
  }

  void initialise() {""")])
S = "feature/git/src/main/"
edit(S + "res/layout/sheet_git_remotes.xml", [(
'    <TextView\n        android:id="@+id/empty"',
"""    <com.google.android.material.button.MaterialButton
        android:id="@+id/publishGithub"
        style="@style/Widget.Material3.Button.TextButton"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginStart="8dp"
        android:text="@string/git_gh_publish" />

    <TextView
        android:id="@+id/empty\"""")])
edit(G + "GitRemotesSheet.java", [
("    binding.add.setOnClickListener(v -> add());",
 "    binding.add.setOnClickListener(v -> add());\n    binding.publishGithub.setOnClickListener(v -> askPublish());"),
("    binding.add.setText(remotesTab() ? R.string.git_rt_add_remote : R.string.git_rt_add_tag);",
 "    binding.add.setText(remotesTab() ? R.string.git_rt_add_remote : R.string.git_rt_add_tag);\n    binding.publishGithub.setVisibility(remotesTab() ? View.VISIBLE : View.GONE);"),
("  private void note(@StringRes int text) {",
"""  private void askPublish() {
    int pad = (int) (20 * getResources().getDisplayMetrics().density);
    LinearLayout box = new LinearLayout(requireContext());
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(pad, pad / 2, pad, 0);
    EditText name = new EditText(requireContext());
    name.setSingleLine(true);
    name.setHint(R.string.git_gh_name_hint);
    java.io.File folder = new java.io.File(model.directory());
    name.setText(folder.getName());
    box.addView(name);
    android.widget.CheckBox priv = new android.widget.CheckBox(requireContext());
    priv.setText(R.string.git_gh_private);
    priv.setChecked(true);
    box.addView(priv);
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.git_gh_publish)
        .setView(box)
        .setPositiveButton(
            android.R.string.ok,
            (d, w) -> {
              String value = name.getText().toString().trim();
              if (!org.codirex.asm.domain.git.GitHubApi.isValidRepoName(value)) {
                note(R.string.git_gh_bad_name);
                return;
              }
              model.publishToGitHub(value, priv.isChecked());
              dismiss();
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void note(@StringRes int text) {"""),
])
