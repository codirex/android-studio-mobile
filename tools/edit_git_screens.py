import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


G = "feature/git/src/main/java/org/codirex/asm/feature/git/"
L = "feature/git/src/main/res/layout/"

# --- domain: every branch, and a git setting
edit("domain/git/src/main/java/org/codirex/asm/domain/git/GitCommands.java", [(
    "  /** Who last changed each line of a file (machine readable, one full record per line). */\n",
    '''  /** The newest {@code limit} commits of every branch, tag and remote branch. */
  public static List<String> logAll(int limit) {
    return list("log", "--all", "-n", String.valueOf(Math.max(1, Math.min(limit, 1000))), LOG_FORMAT);
  }

  /** The value of a setting that applies in the repository, such as {@code user.email}. */
  public static List<String> configValue(String key) {
    if (key == null || !key.matches("[a-z]+[.][a-z]+")) {
      throw new IllegalArgumentException("not a setting: " + key);
    }
    return list("config", "--get", key);
  }

  /** Who last changed each line of a file (machine readable, one full record per line). */
''')])

# --- view model: all branches, my commits
edit(G + "GitViewModel.java", [
    ("              GitCommands.log(100, null, null),\n",
     "              allBranches ? GitCommands.logAll(100) : GitCommands.log(100, null, null),\n"),
    ("                publish(new GitState(status, commits, false, null, message, detectOperation()));\n",
     "                publish(new GitState(status, commits, false, null, message, detectOperation()));\n                loadUserEmail();\n"),
    ("  /** Gets the branches of the repository. */\n",
     '''  private boolean allBranches;
  private String userEmail = "";

  /** Whether the history lists every branch, not only the one that is checked out. */
  boolean allBranches() {
    return allBranches;
  }

  void setAllBranches(boolean all) {
    if (allBranches != all) {
      allBranches = all;
      refresh();
    }
  }

  /** The email of the person in the git settings, to tell their commits; empty until it is read. */
  String userEmail() {
    return userEmail;
  }

  private void loadUserEmail() {
    if (!userEmail.isEmpty()) {
      return;
    }
    runner.run(
        directory,
        GitCommands.configValue("user.email"),
        null,
        out -> {
          if (out.ok() && !out.text().trim().isEmpty()) {
            userEmail = out.text().trim();
            // The "Mine" filter may be on and waiting for it.
            publish(current);
          }
        });
  }

  /** Gets the branches of the repository. */
'''),
])

# --- fragment: filters on the history
edit(G + "GitFragment.java", [
    ("    binding.history.setAdapter(history);\n",
     '''    binding.history.setAdapter(history);
    binding.filterAll.setChecked(model.allBranches());
    binding.filterAll.setOnCheckedChangeListener((b, checked) -> model.setAllBranches(checked));
    binding.filterMine.setOnCheckedChangeListener((b, checked) -> render(model.state().getValue()));
'''),
    ("    history.submit(state.commits);\n",
     "    List<org.codirex.asm.domain.git.GitCommit> shown = visibleCommits(state);\n    history.submit(shown);\n"),
    ("    boolean nothing = history ? state.commits.isEmpty() : status.isClean();\n",
     "    binding.historyFilters.setVisibility(history ? View.VISIBLE : View.GONE);\n    binding.historyHint.setVisibility(history && !shown.isEmpty() ? View.VISIBLE : View.GONE);\n    boolean nothing = history ? shown.isEmpty() : status.isClean();\n"),
    ("      binding.commitPanel.setVisibility(View.GONE);\n      binding.tabs.setVisibility(View.GONE);\n",
     "      binding.commitPanel.setVisibility(View.GONE);\n      binding.historyFilters.setVisibility(View.GONE);\n      binding.historyHint.setVisibility(View.GONE);\n      binding.tabs.setVisibility(View.GONE);\n"),
    ("  /** What can be done with a commit of the history. */\n",
     '''  /** The commits to list: all of them, or only those of the person in the git settings ("Mine"). */
  private List<org.codirex.asm.domain.git.GitCommit> visibleCommits(GitState state) {
    String email = model.userEmail();
    if (!binding.filterMine.isChecked() || email.isEmpty()) {
      return state.commits;
    }
    List<org.codirex.asm.domain.git.GitCommit> mine = new java.util.ArrayList<>();
    for (org.codirex.asm.domain.git.GitCommit commit : state.commits) {
      if (email.equalsIgnoreCase(commit.email())) {
        mine.add(commit);
      }
    }
    return mine;
  }

  /** What can be done with a commit of the history. */
'''),
])

# --- layout of the git screen: the filter chips and the hint
edit(L + "fragment_git.xml", [
    ('''    <FrameLayout
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1">
''', '''    <LinearLayout
        android:id="@+id/historyFilters"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginStart="16dp"
        android:layout_marginTop="8dp"
        android:layout_marginEnd="16dp"
        android:orientation="horizontal"
        android:visibility="gone">

        <com.google.android.material.chip.Chip
            android:id="@+id/filterAll"
            style="@style/Widget.Material3.Chip.Filter"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="@string/git_filter_all" />

        <com.google.android.material.chip.Chip
            android:id="@+id/filterMine"
            style="@style/Widget.Material3.Chip.Filter"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_marginStart="8dp"
            android:text="@string/git_filter_mine" />
    </LinearLayout>

    <FrameLayout
        android:layout_width="match_parent"
        android:layout_height="0dp"
        android:layout_weight="1">
'''),
    ('''            android:id="@+id/history"
            android:layout_width="match_parent"
            android:layout_height="match_parent"
            android:clipToPadding="false"
            android:paddingTop="8dp"
''', '''            android:id="@+id/history"
            android:layout_width="match_parent"
            android:layout_height="match_parent"
            android:clipToPadding="false"
            android:paddingTop="4dp"
'''),
])
s = pathlib.Path(L + "fragment_git.xml").read_text()
i = s.index('android:id="@+id/commitPanel"')
j = s.rindex("<LinearLayout", 0, i)
hint = '''<TextView
        android:id="@+id/historyHint"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:padding="12dp"
        android:text="@string/git_history_hint"
        android:textAppearance="?attr/textAppearanceBodySmall"
        android:textColor="?attr/colorOnSurfaceVariant"
        android:visibility="gone" />

    '''
pathlib.Path(L + "fragment_git.xml").write_text(s[:j] + hint + s[j:])

# --- clone: the steps
edit(G + "CloneViewModel.java", [
    ("    final String doneFolder;\n\n    State(boolean running, String progress, String error, boolean authFailed, String doneFolder) {\n      this.running = running;\n      this.progress = progress;\n      this.error = error;\n      this.authFailed = authFailed;\n      this.doneFolder = doneFolder;\n    }\n",
     '''    final String doneFolder;
    /** The step git is in: the ordinal of a {@code CloneProgress.Step}. */
    final int step;
    /** How far the step is (0 to 100), or -1 when git does not say. */
    final int percent;
    /** The numbers of the step, such as "13 of 21 · 41.20 MiB · 9.80 MiB/s". */
    final String detail;
    final String repo;
    final String branch;
    final boolean priv;

    State(boolean running, String progress, String error, boolean authFailed, String doneFolder) {
      this(running, progress, error, authFailed, doneFolder, 0, -1, "", "", "", false);
    }

    State(
        boolean running,
        String progress,
        String error,
        boolean authFailed,
        String doneFolder,
        int step,
        int percent,
        String detail,
        String repo,
        String branch,
        boolean priv) {
      this.running = running;
      this.progress = progress;
      this.error = error;
      this.authFailed = authFailed;
      this.doneFolder = doneFolder;
      this.step = step;
      this.percent = percent;
      this.detail = detail;
      this.repo = repo;
      this.branch = branch;
      this.priv = priv;
    }

    /** The same run, in a later step or further along. */
    State progressed(String line, int newStep, int newPercent, String newDetail) {
      return new State(true, line, null, false, null, newStep, newPercent, newDetail, repo, branch, priv);
    }
'''),
    ("    state.setValue(new State(true, \"\", null, false, null));\n    handle =",
     '''    org.codirex.asm.domain.git.GitRemote remote = org.codirex.asm.domain.git.GitRemote.parse(url);
    String name = remote == null ? url : remote.owner() + "/" + remote.repo();
    state.setValue(new State(true, "", null, false, null, 0, -1, "", name, branch == null ? "" : branch, authenticated));
    handle ='''),
    ("              State s = state.getValue();\n              if (s != null && s.running) {\n                state.setValue(new State(true, line, null, false, null));\n              }\n",
     '''              State s = state.getValue();
              if (s != null && s.running) {
                org.codirex.asm.domain.git.CloneProgress p = org.codirex.asm.domain.git.CloneProgress.parse(line);
                if (p == null) {
                  state.setValue(s.progressed(line, s.step, s.percent, s.detail));
                } else {
                  // A step never goes back: git prints the lines of the steps in order.
                  int step = Math.max(s.step, p.step().ordinal());
                  boolean same = step == p.step().ordinal();
                  state.setValue(
                      s.progressed(line, step, same ? p.percent() : s.percent, same ? p.detail() : s.detail));
                }
              }
'''),
])

# --- clone screen: the form while idle, the steps while running
p = pathlib.Path(L + "fragment_clone.xml")
s = p.read_text()
open_tag = '        android:orientation="vertical"\n        android:padding="16dp">\n'
assert s.count(open_tag) == 1
s = s.replace(open_tag, open_tag + '''
        <LinearLayout
            android:id="@+id/form"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:orientation="vertical">
''')
a = s.index('        <com.google.android.material.progressindicator.LinearProgressIndicator\n            android:id="@+id/progress"')
b = s.index('        <TextView\n            android:id="@+id/error"')
run_panel = '''        </LinearLayout>

        <LinearLayout
            android:id="@+id/runPanel"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:orientation="vertical"
            android:visibility="gone">

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:background="@drawable/bg_git_card"
                android:gravity="center_vertical"
                android:orientation="horizontal"
                android:padding="14dp">

                <ImageView
                    android:layout_width="40dp"
                    android:layout_height="40dp"
                    android:background="@drawable/bg_git_pill"
                    android:importantForAccessibility="no"
                    android:padding="10dp"
                    android:src="@drawable/ic_git_branch"
                    android:tint="?attr/colorPrimary" />

                <LinearLayout
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_marginStart="12dp"
                    android:layout_weight="1"
                    android:orientation="vertical">

                    <TextView
                        android:id="@+id/runRepo"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:ellipsize="middle"
                        android:fontFamily="@font/jetbrains_mono"
                        android:singleLine="true"
                        android:textAppearance="?attr/textAppearanceBodyLarge"
                        android:textColor="?attr/colorOnSurface" />

                    <TextView
                        android:id="@+id/runInfo"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:layout_marginTop="2dp"
                        android:textAppearance="?attr/textAppearanceBodySmall"
                        android:textColor="?attr/colorOnSurfaceVariant" />
                </LinearLayout>
            </LinearLayout>

            <LinearLayout
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="20dp"
                android:orientation="horizontal">

                <TextView
                    android:id="@+id/phaseName"
                    android:layout_width="0dp"
                    android:layout_height="wrap_content"
                    android:layout_weight="1"
                    android:textAppearance="?attr/textAppearanceBodyMedium"
                    android:textColor="?attr/colorOnSurface" />

                <TextView
                    android:id="@+id/phasePercent"
                    android:layout_width="wrap_content"
                    android:layout_height="wrap_content"
                    android:fontFamily="@font/jetbrains_mono"
                    android:textAppearance="?attr/textAppearanceLabelLarge"
                    android:textColor="?attr/colorPrimary" />
            </LinearLayout>

            <com.google.android.material.progressindicator.LinearProgressIndicator
                android:id="@+id/progress"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="8dp"
                android:indeterminate="true"
                android:max="100"
                app:trackCornerRadius="4dp"
                app:trackThickness="8dp" />

            <TextView
                android:id="@+id/progressText"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="6dp"
                android:fontFamily="@font/jetbrains_mono"
                android:textAppearance="?attr/textAppearanceBodySmall"
                android:textColor="?attr/colorOnSurfaceVariant" />

            <LinearLayout
                android:id="@+id/steps"
                android:layout_width="match_parent"
                android:layout_height="wrap_content"
                android:layout_marginTop="16dp"
                android:background="@drawable/bg_git_card"
                android:orientation="vertical"
                android:paddingTop="4dp"
                android:paddingBottom="4dp" />
        </LinearLayout>

'''
s = s[:a] + run_panel + s[b:]
p.write_text(s)

edit(G + "CloneFragment.java", [
    ("import java.io.File;\n", "import java.io.File;\nimport java.util.ArrayList;\nimport java.util.List;\n"),
    ("import org.codirex.asm.feature.git.databinding.FragmentCloneBinding;\n",
     "import org.codirex.asm.feature.git.databinding.FragmentCloneBinding;\nimport org.codirex.asm.feature.git.databinding.ItemCloneStepBinding;\n"),
    ("  private boolean settingFolder;\n",
     "  private boolean settingFolder;\n  private final List<ItemCloneStepBinding> steps = new ArrayList<>();\n"),
    ("    binding.cancel.setOnClickListener(v -> model.cancel());\n",
     '''    binding.cancel.setOnClickListener(v -> model.cancel());
    // The steps of a clone, in the order git does them (CloneProgress.Step).
    int[] labels = {
      R.string.clone_step_connect,
      R.string.clone_step_count,
      R.string.clone_step_receive,
      R.string.clone_step_resolve,
      R.string.clone_step_checkout,
      R.string.clone_step_open
    };
    for (int label : labels) {
      ItemCloneStepBinding row = ItemCloneStepBinding.inflate(getLayoutInflater(), binding.steps, true);
      row.label.setText(label);
      steps.add(row);
    }
'''),
    ("    binding.progress.setVisibility(idle ? View.GONE : View.VISIBLE);\n    binding.progressText.setVisibility(idle ? View.GONE : View.VISIBLE);\n    binding.progressText.setText(state.progress);\n",
     "    binding.form.setVisibility(idle ? View.VISIBLE : View.GONE);\n    binding.runPanel.setVisibility(idle ? View.GONE : View.VISIBLE);\n    requireActivity().setTitle(idle ? R.string.clone_title : R.string.clone_run_title);\n    if (!idle) {\n      showRun(state);\n    }\n"),
    ("  private void render(CloneViewModel.State state) {\n",
     '''  /** The repository, the step git is in with its percent, and the list of steps with their marks. */
  private void showRun(CloneViewModel.State state) {
    binding.runRepo.setText(state.repo);
    String branch = state.branch.isEmpty() ? getString(R.string.clone_run_default_branch) : state.branch;
    binding.runInfo.setText(
        getString(
            R.string.clone_run_info,
            branch,
            getString(state.priv ? R.string.clone_run_private : R.string.clone_run_public)));
    int step = Math.max(0, Math.min(state.step, steps.size() - 1));
    binding.phaseName.setText(steps.get(step).label.getText());
    boolean known = state.percent >= 0;
    binding.phasePercent.setText(known ? state.percent + " %" : "");
    if (known) {
      binding.progress.setIndeterminate(false);
      binding.progress.setProgress(state.percent);
    } else if (!binding.progress.isIndeterminate()) {
      binding.progress.setIndeterminate(true);
    }
    binding.progressText.setText(state.detail);
    binding.progressText.setVisibility(state.detail.isEmpty() ? View.GONE : View.VISIBLE);
    for (int i = 0; i < steps.size(); i++) {
      steps.get(i).icon.setImageResource(
          i < step ? R.drawable.ic_clone_done : i == step ? R.drawable.ic_clone_active : R.drawable.ic_clone_todo);
    }
  }

  private void render(CloneViewModel.State state) {
'''),
    ("  public void onDestroyView() {\n    super.onDestroyView();\n    binding = null;\n  }\n\n  /** A text watcher",
     "  public void onDestroyView() {\n    super.onDestroyView();\n    steps.clear();\n    binding = null;\n  }\n\n  /** A text watcher"),
])
