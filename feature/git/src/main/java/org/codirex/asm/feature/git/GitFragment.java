package org.codirex.asm.feature.git;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.Collections;
import java.util.List;
import org.codirex.asm.domain.git.GitStatus;
import org.codirex.asm.feature.git.databinding.FragmentGitBinding;

/**
 * Git for the open project: the changes with stage and commit, the history, and fetch, pull and
 * push (ADR-0044). It runs the git of the userland through the terminal service.
 */
public final class GitFragment extends Fragment {

  private static final String DIRECTORY = "directory";

  /** @param directory the project folder inside the projects folder of the app */
  public static GitFragment newInstance(String directory) {
    Bundle args = new Bundle();
    args.putString(DIRECTORY, directory);
    GitFragment fragment = new GitFragment();
    fragment.setArguments(args);
    return fragment;
  }

  private FragmentGitBinding binding;
  private GitViewModel model;
  private ChangesAdapter changes;
  private CommitsAdapter history;
  private String lastBusy;
  private boolean pushAfterCommit;
  private int lastTab = R.id.tabChanges;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
    binding = FragmentGitBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
    model = new ViewModelProvider(this).get(GitViewModel.class);
    model.attach(requireArguments().getString(DIRECTORY));

    changes =
        new ChangesAdapter(
            new ChangesAdapter.Listener() {
              @Override
              public void open(GitStatus.Entry entry, boolean staged) {
                GitDiffSheet.of(entry.path(), staged, entry.isUntracked(), null, entry.path())
                    .show(getChildFragmentManager(), "diff");
              }

              @Override
              public void toggle(GitStatus.Entry entry, boolean staged) {
                List<String> one = Collections.singletonList(entry.path());
                if (staged) {
                  model.unstage(one);
                } else {
                  model.stage(one);
                }
              }

              @Override
              public void toggleAll(List<GitStatus.Entry> entries, boolean staged) {
                if (staged) {
                  model.unstage(GitViewModel.paths(entries));
                } else {
                  model.stage(GitViewModel.paths(entries));
                }
              }

              public void resolve(GitStatus.Entry entry) {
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
              public void discard(GitStatus.Entry entry) {
                new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.git_discard_title)
                    .setMessage(getString(R.string.git_discard_message, entry.path()))
                    .setPositiveButton(R.string.git_discard, (d, w) -> model.discard(entry.path(), entry.isUntracked()))
                    .setNegativeButton(android.R.string.cancel, null)
                    .show();
              }
            },
            getString(R.string.git_conflicts),
            getString(R.string.git_staged),
            getString(R.string.git_changes),
            getString(R.string.git_stage),
            getString(R.string.git_unstage),
            getString(R.string.git_all));
    binding.changes.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.changes.setAdapter(changes);

    history =
        new CommitsAdapter(
            new CommitsAdapter.Listener() {
              @Override
              public void open(org.codirex.asm.domain.git.GitCommit commit) {
                GitDiffSheet.of(null, false, false, commit.hash(), commit.shortHash() + "  " + commit.subject())
                    .show(getChildFragmentManager(), "diff");
              }

              @Override
              public void actions(org.codirex.asm.domain.git.GitCommit commit) {
                commitActions(commit);
              }
            });
    binding.history.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.history.setAdapter(history);
    binding.filterAll.setChecked(model.allBranches());
    binding.filterAll.setOnCheckedChangeListener((b, checked) -> model.setAllBranches(checked));
    binding.filterMine.setOnCheckedChangeListener((b, checked) -> render(model.state().getValue()));

    binding.tabs.check(R.id.tabChanges);
    binding.tabs.addOnButtonCheckedListener(
        (group, id, checked) -> {
          if (!checked) {
            return;
          }
          if (id == R.id.tabBranches) {
            // The branches are a sheet, not a list of this screen: go back to the tab we came from.
            group.check(lastTab);
            new GitBranchesSheet().show(getChildFragmentManager(), "branches");
            return;
          }
          lastTab = id;
          showTab();
        });
    binding.branch.setOnClickListener(
        v -> new GitBranchesSheet().show(getChildFragmentManager(), "branches"));
    binding.fetch.setOnClickListener(v -> model.fetch());
    binding.pull.setOnClickListener(v -> model.pull(false));
    binding.push.setOnClickListener(v -> model.push());
    binding.init.setOnClickListener(v -> model.initialise());
    binding.commitPush.setOnClickListener(
        v -> {
          pushAfterCommit = true;
          model.commit(
              String.valueOf(binding.message.getText()),
              binding.amend.isChecked(),
              binding.signoff.isChecked());
        });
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
        });
    binding.commit.setOnClickListener(
        v ->
            model.commit(
                String.valueOf(binding.message.getText()),
                binding.amend.isChecked(),
                binding.signoff.isChecked()));
    android.text.TextWatcher watcher =
        new android.text.TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          @Override
          public void onTextChanged(CharSequence s, int a, int b, int c) {}

          @Override
          public void afterTextChanged(android.text.Editable s) {
            updateCommit(model.state().getValue());
          }
        };
    binding.message.addTextChangedListener(watcher);
    binding.amend.setOnCheckedChangeListener((b, checked) -> updateCommit(model.state().getValue()));

    model.state().observe(getViewLifecycleOwner(), this::render);
  }

  @Override
  public void onResume() {
    super.onResume();
    requireActivity().setTitle(R.string.git_title);
    // The files may have changed in the editor or the terminal since the screen was last shown.
    if (model != null && model.state().getValue() != null) {
      model.refresh();
    }
  }

  private boolean onHistory() {
    return binding.tabs.getCheckedButtonId() == R.id.tabHistory;
  }

  private void showTab() {
    render(model.state().getValue());
  }

  private void render(GitState state) {
    if (binding == null || state == null) {
      return;
    }
    boolean idle = state.busy == null;
    binding.progress.setVisibility(idle ? View.GONE : View.VISIBLE);
    binding.fetch.setEnabled(idle && state.status != null);
    binding.pull.setEnabled(idle && state.status != null);
    binding.push.setEnabled(idle && state.status != null);
    if (state.error != null) {
      binding.error.setVisibility(View.VISIBLE);
      binding.error.setText(state.error.trim());
    } else {
      binding.error.setVisibility(View.GONE);
    }
    if ("commit".equals(lastBusy) && idle) {
      boolean push = pushAfterCommit && state.error == null;
      pushAfterCommit = false;
      if (state.error == null) {
        binding.message.setText("");
        binding.amend.setChecked(false);
      }
      if (push) {
        model.push();
      }
    }
    lastBusy = state.busy;
    binding.opBanner.setVisibility(state.operation != null ? View.VISIBLE : View.GONE);
    if (state.operation != null) {
      binding.opText.setText(getString(R.string.git_op_text, state.operation));
      binding.opContinue.setEnabled(idle && (state.status == null || state.status.conflicts().isEmpty()));
    }

    GitStatus status = state.status;
    if (state.notRepository) {
      binding.branch.setText("");
      binding.branch.setVisibility(View.GONE);
      binding.ahead.setVisibility(View.GONE);
      binding.empty.setVisibility(View.VISIBLE);
      binding.emptyText.setText(R.string.git_not_repository);
      binding.init.setVisibility(View.VISIBLE);
      binding.changes.setVisibility(View.GONE);
      binding.history.setVisibility(View.GONE);
      binding.commitPanel.setVisibility(View.GONE);
      binding.historyFilters.setVisibility(View.GONE);
      binding.historyHint.setVisibility(View.GONE);
      binding.tabs.setVisibility(View.GONE);
      return;
    }
    binding.tabs.setVisibility(View.VISIBLE);
    binding.branch.setVisibility(View.VISIBLE);
    binding.init.setVisibility(View.GONE);
    if (status == null) {
      return;
    }
    binding.branch.setText(status.isDetached() ? getString(R.string.git_detached) : status.branch());
    StringBuilder counts = new StringBuilder();
    if (status.ahead() > 0) {
      counts.append("↑").append(status.ahead());
    }
    if (status.behind() > 0) {
      counts.append(counts.length() > 0 ? " " : "").append("↓").append(status.behind());
    }
    binding.ahead.setText(counts);
    binding.ahead.setVisibility(counts.length() > 0 ? View.VISIBLE : View.GONE);

    changes.submit(status);
    List<org.codirex.asm.domain.git.GitCommit> shown = visibleCommits(state);
    history.submit(shown);
    boolean history = onHistory();
    binding.changes.setVisibility(history ? View.GONE : View.VISIBLE);
    binding.history.setVisibility(history ? View.VISIBLE : View.GONE);
    binding.commitPanel.setVisibility(history ? View.GONE : View.VISIBLE);
    binding.historyFilters.setVisibility(history ? View.VISIBLE : View.GONE);
    binding.historyHint.setVisibility(history && !shown.isEmpty() ? View.VISIBLE : View.GONE);
    boolean nothing = history ? shown.isEmpty() : status.isClean();
    binding.empty.setVisibility(nothing ? View.VISIBLE : View.GONE);
    binding.emptyText.setText(history ? R.string.git_no_commits : R.string.git_clean);
    updateCommit(state);
  }

  /** The commits to list: all of them, or only those of the person in the git settings ("Mine"). */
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

  private void updateCommit(GitState state) {
    if (binding == null || state == null || state.status == null) {
      return;
    }
    int staged = state.status.staged().size();
    boolean message = binding.message.getText() != null && binding.message.getText().toString().trim().length() > 0;
    boolean amend = binding.amend.isChecked();
    binding.commit.setText(staged > 0 ? getString(R.string.git_commit_count, staged) : getString(R.string.git_commit));
    boolean canCommit = state.busy == null && ((staged > 0 && message) || amend);
    binding.commit.setEnabled(canCommit);
    binding.commitPush.setEnabled(canCommit);
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }
}
