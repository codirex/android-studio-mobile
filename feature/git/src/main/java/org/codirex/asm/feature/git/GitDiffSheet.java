package org.codirex.asm.feature.git;

import android.graphics.Color;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import java.util.Collections;
import java.util.List;
import org.codirex.asm.domain.git.GitDiff;
import org.codirex.asm.feature.git.databinding.SheetGitDiffBinding;

/**
 * The diff of one file (changes in the work tree or in the index) or of a whole commit, with a
 * button on each hunk to stage or unstage just that hunk (ADR-0044).
 */
public final class GitDiffSheet extends BottomSheetDialogFragment {

  private static final String PATH = "path";
  private static final String STAGED = "staged";
  private static final String UNTRACKED = "untracked";
  private static final String COMMIT = "commit";
  private static final String TITLE = "title";

  static GitDiffSheet of(String path, boolean staged, boolean untracked, String commit, String title) {
    Bundle args = new Bundle();
    args.putString(PATH, path);
    args.putBoolean(STAGED, staged);
    args.putBoolean(UNTRACKED, untracked);
    args.putString(COMMIT, commit);
    args.putString(TITLE, title);
    GitDiffSheet sheet = new GitDiffSheet();
    sheet.setArguments(args);
    return sheet;
  }

  private SheetGitDiffBinding binding;
  private GitViewModel model;
  private DiffAdapter adapter;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
    binding = SheetGitDiffBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
    model = new ViewModelProvider(requireParentFragment()).get(GitViewModel.class);
    Bundle args = requireArguments();
    boolean staged = args.getBoolean(STAGED);
    boolean untracked = args.getBoolean(UNTRACKED);
    String commit = args.getString(COMMIT);
    final String filePath = args.getString(PATH);
    boolean oneFile = filePath != null && commit == null;
    if (oneFile) {
      // The name on top, the folder under it.
      int slash = filePath.lastIndexOf('/');
      binding.title.setText(slash < 0 ? filePath : filePath.substring(slash + 1));
      binding.subtitle.setText(slash < 0 ? "" : filePath.substring(0, slash));
      binding.subtitle.setVisibility(slash < 0 ? View.GONE : View.VISIBLE);
    } else {
      binding.title.setText(args.getString(TITLE));
    }
    boolean fileLevel = oneFile && !untracked;
    binding.fileActions.setVisibility(fileLevel ? View.VISIBLE : View.GONE);
    binding.blame.setOnClickListener(
        v -> GitBlameSheet.of(filePath).show(getParentFragmentManager(), "blame"));
    binding.history.setOnClickListener(v -> showHistory(filePath));
    bindBottomBar(oneFile, filePath, staged, untracked);
    String label = commit != null || untracked ? null : getString(staged ? R.string.git_unstage : R.string.git_stage);
    adapter =
        new DiffAdapter(
            (file, hunk) -> model.applyHunk(file, hunk, staged, this::load),
            label);
    binding.lines.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.lines.setAdapter(adapter);
    load();
  }

  /** Stage (or unstage) the whole file, or take its changes back. */
  private void bindBottomBar(boolean oneFile, String path, boolean staged, boolean untracked) {
    binding.bottomBar.setVisibility(oneFile ? View.VISIBLE : View.GONE);
    if (!oneFile) {
      return;
    }
    binding.stageFile.setText(staged ? R.string.git_unstage_file : R.string.git_stage_file);
    binding.stageFile.setOnClickListener(
        v -> {
          List<String> one = Collections.singletonList(path);
          if (staged) {
            model.unstage(one);
          } else {
            model.stage(one);
          }
          dismissAllowingStateLoss();
        });
    // Changes in the index are taken out with Unstage; Revert is for the work tree.
    binding.revert.setVisibility(staged ? View.GONE : View.VISIBLE);
    binding.revert.setText(untracked ? R.string.git_delete_file : R.string.git_revert);
    binding.revert.setOnClickListener(
        v ->
            new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.git_discard_title)
                .setMessage(getString(R.string.git_discard_message, path))
                .setPositiveButton(
                    R.string.git_discard,
                    (d, w) -> {
                      model.discard(path, untracked);
                      dismissAllowingStateLoss();
                    })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
  }

  /** {@code +9  −3} in green and red. */
  private void showSummary(List<GitDiff.FileDiff> files) {
    int added = 0;
    int removed = 0;
    for (GitDiff.FileDiff f : files) {
      added += f.additions();
      removed += f.deletions();
    }
    if (files.isEmpty()) {
      binding.summary.setVisibility(View.GONE);
      return;
    }
    SpannableStringBuilder text = new SpannableStringBuilder();
    text.append("+").append(String.valueOf(added));
    text.setSpan(new ForegroundColorSpan(Color.parseColor("#43A047")), 0, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    int start = text.length();
    text.append("  −").append(String.valueOf(removed));
    text.setSpan(new ForegroundColorSpan(Color.parseColor("#E53935")), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    binding.summary.setText(text);
    binding.summary.setVisibility(View.VISIBLE);
  }

  /** The commits that changed the file; a tap opens one of them. */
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

  private void load() {
    Bundle args = requireArguments();
    String commit = args.getString(COMMIT);
    model.loadDiff(
        args.getString(PATH),
        args.getBoolean(STAGED),
        args.getBoolean(UNTRACKED),
        commit,
        (List<GitDiff.FileDiff> files, String error) -> {
          if (binding == null) {
            return;
          }
          adapter.submit(files, commit != null);
          showSummary(files);
          boolean empty = files.isEmpty();
          binding.note.setVisibility(empty ? View.VISIBLE : View.GONE);
          binding.note.setText(error != null ? error : getString(R.string.git_no_diff));
        });
  }

  @Override
  public void onStart() {
    super.onStart();
    // The diff is long: open the sheet all the way up, with the buttons at the bottom of the screen.
    if (getDialog() instanceof com.google.android.material.bottomsheet.BottomSheetDialog) {
      com.google.android.material.bottomsheet.BottomSheetBehavior<?> behavior =
          ((com.google.android.material.bottomsheet.BottomSheetDialog) getDialog()).getBehavior();
      behavior.setSkipCollapsed(true);
      behavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
    }
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }
}
