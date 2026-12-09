package org.codirex.asm.feature.git;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import org.codirex.asm.domain.git.GitBranch;
import org.codirex.asm.domain.git.GitCommands;
import org.codirex.asm.feature.git.databinding.ItemGitBranchBinding;
import org.codirex.asm.feature.git.databinding.SheetGitBranchesBinding;

/**
 * Branches of the repository: switch, create, merge and delete, plus the stash (ADR-0044). A tap
 * on a branch asks what to do with it.
 */
public final class GitBranchesSheet extends BottomSheetDialogFragment {

  private SheetGitBranchesBinding binding;
  private GitViewModel model;
  private final List<GitBranch> branches = new ArrayList<>();
  private RecyclerView.Adapter<Holder> adapter;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
    binding = SheetGitBranchesBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
    model = new ViewModelProvider(requireParentFragment()).get(GitViewModel.class);
    adapter =
        new RecyclerView.Adapter<Holder>() {
          @NonNull
          @Override
          public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new Holder(ItemGitBranchBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
          }

          @Override
          public void onBindViewHolder(@NonNull Holder holder, int position) {
            holder.bind(branches.get(position));
          }

          @Override
          public int getItemCount() {
            return branches.size();
          }
        };
    binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.list.setAdapter(adapter);
    binding.create.setOnClickListener(v -> askName());
    binding.remotes.setOnClickListener(
        v -> {
          new GitRemotesSheet().show(getParentFragmentManager(), "remotes");
          dismiss();
        });
    binding.stash.setOnClickListener(
        v -> {
          model.stash();
          dismiss();
        });
    binding.stashPop.setOnClickListener(
        v -> {
          model.stashPop();
          dismiss();
        });
    model.loadBranches(
        list -> {
          if (binding == null) {
            return;
          }
          branches.clear();
          branches.addAll(list);
          adapter.notifyDataSetChanged();
          binding.empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
  }

  private void askName() {
    EditText input = new EditText(requireContext());
    input.setSingleLine(true);
    input.setHint(R.string.git_br_name_hint);
    int pad = (int) (20 * getResources().getDisplayMetrics().density);
    android.widget.FrameLayout box = new android.widget.FrameLayout(requireContext());
    box.setPadding(pad, pad / 2, pad, 0);
    box.addView(input);
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.git_br_new)
        .setView(box)
        .setPositiveButton(
            R.string.git_br_create,
            (d, w) -> {
              String name = input.getText().toString().trim();
              if (GitCommands.isSafeRef(name)) {
                model.createBranch(name);
                dismiss();
              } else {
                binding.empty.setVisibility(View.VISIBLE);
                binding.empty.setText(R.string.git_br_invalid);
              }
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void choose(GitBranch branch) {
    List<String> labels = new ArrayList<>();
    List<Runnable> actions = new ArrayList<>();
    String name = branch.name();
    if (!branch.isCurrent()) {
      labels.add(getString(R.string.git_br_switch));
      actions.add(
          () -> {
            // A remote branch is switched to by its own name: git makes the local one that tracks it.
            model.switchTo(branch.isRemote() ? name.substring(name.indexOf('/') + 1) : name);
            dismiss();
          });
      labels.add(getString(R.string.git_br_merge));
      actions.add(
          () -> {
            model.merge(name);
            dismiss();
          });
      labels.add(getString(R.string.git_br_rebase));
      actions.add(
          () -> {
            model.rebaseOnto(name);
            dismiss();
          });
    }
    if (!branch.isRemote() && !branch.isCurrent()) {
      labels.add(getString(R.string.git_br_delete));
      actions.add(
          () ->
              new MaterialAlertDialogBuilder(requireContext())
                  .setMessage(getString(R.string.git_br_delete_ask, name))
                  .setPositiveButton(
                      R.string.git_br_delete,
                      (d, w) -> {
                        model.deleteBranch(name, false);
                        dismiss();
                      })
                  .setNeutralButton(
                      R.string.git_br_force,
                      (d, w) -> {
                        model.deleteBranch(name, true);
                        dismiss();
                      })
                  .setNegativeButton(android.R.string.cancel, null)
                  .show());
    }
    if (labels.isEmpty()) {
      return;
    }
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(name)
        .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).run())
        .show();
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }

  private final class Holder extends RecyclerView.ViewHolder {
    private final ItemGitBranchBinding row;

    Holder(ItemGitBranchBinding row) {
      super(row.getRoot());
      this.row = row;
    }

    void bind(GitBranch branch) {
      row.name.setText(branch.isCurrent() ? "● " + branch.name() : branch.name());
      StringBuilder sub = new StringBuilder(branch.shortHash()).append("  ").append(branch.subject());
      if (branch.track() != null && !branch.track().isEmpty()) {
        sub.append("  ").append(branch.track());
      }
      row.detail.setText(sub);
      row.getRoot().setOnClickListener(v -> choose(branch));
    }
  }
}
