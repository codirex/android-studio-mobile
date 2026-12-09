package org.codirex.asm.feature.git;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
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
    binding.title.setText(args.getString(TITLE));
    final String filePath = args.getString(PATH);
    boolean fileLevel = filePath != null && commit == null && !untracked;
    binding.fileActions.setVisibility(fileLevel ? View.VISIBLE : View.GONE);
    binding.blame.setOnClickListener(
        v -> GitBlameSheet.of(filePath).show(getParentFragmentManager(), "blame"));
    binding.history.setOnClickListener(v -> showHistory(filePath));
    String label = commit != null || untracked ? null : getString(staged ? R.string.git_unstage : R.string.git_stage);
    adapter =
        new DiffAdapter(
            (file, hunk) -> model.applyHunk(file, hunk, staged, this::load),
            label);
    binding.lines.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.lines.setAdapter(adapter);
    load();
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
          boolean empty = files.isEmpty();
          binding.note.setVisibility(empty ? View.VISIBLE : View.GONE);
          binding.note.setText(error != null ? error : getString(R.string.git_no_diff));
        });
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }
}
