package org.codirex.asm.feature.git;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import org.codirex.asm.domain.git.GitCommands;
import org.codirex.asm.domain.git.GitRemote;
import org.codirex.asm.feature.git.databinding.ItemGitBranchBinding;
import org.codirex.asm.feature.git.databinding.SheetGitRemotesBinding;

/** The remotes and the tags of the repository: add, change, remove, create, push and delete (ADR-0044). */
public final class GitRemotesSheet extends BottomSheetDialogFragment {

  /** A row: a title and a detail line. */
  private static final class Row {
    final String title;
    final String detail;

    Row(String title, String detail) {
      this.title = title;
      this.detail = detail;
    }
  }

  private SheetGitRemotesBinding binding;
  private GitViewModel model;
  private final List<Row> rows = new ArrayList<>();
  private RecyclerView.Adapter<Holder> adapter;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
    binding = SheetGitRemotesBinding.inflate(inflater, container, false);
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
            holder.bind(rows.get(position));
          }

          @Override
          public int getItemCount() {
            return rows.size();
          }
        };
    binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.list.setAdapter(adapter);
    binding.tabs.check(R.id.tabRemotes);
    binding.tabs.addOnButtonCheckedListener((group, id, checked) -> {
      if (checked) {
        load();
      }
    });
    binding.add.setOnClickListener(v -> add());
    binding.publishGithub.setOnClickListener(v -> askPublish());
    load();
  }

  private boolean remotesTab() {
    return binding.tabs.getCheckedButtonId() == R.id.tabRemotes;
  }

  private void load() {
    binding.add.setText(remotesTab() ? R.string.git_rt_add_remote : R.string.git_rt_add_tag);
    binding.publishGithub.setVisibility(remotesTab() ? View.VISIBLE : View.GONE);
    if (remotesTab()) {
      model.loadRemotes(
          list -> {
            List<Row> next = new ArrayList<>();
            for (String[] r : list) {
              next.add(new Row(r[0], r[1]));
            }
            show(next, R.string.git_rt_no_remotes);
          });
    } else {
      model.loadTags(
          list -> {
            List<Row> next = new ArrayList<>();
            for (String t : list) {
              next.add(new Row(t, ""));
            }
            show(next, R.string.git_rt_no_tags);
          });
    }
  }

  private void show(List<Row> next, @StringRes int emptyText) {
    if (binding == null) {
      return;
    }
    rows.clear();
    rows.addAll(next);
    adapter.notifyDataSetChanged();
    binding.empty.setText(emptyText);
    binding.empty.setVisibility(next.isEmpty() ? View.VISIBLE : View.GONE);
  }

  private void add() {
    if (remotesTab()) {
      ask(
          R.string.git_rt_add_remote,
          R.string.git_rt_name_hint,
          R.string.git_rt_url_hint,
          "",
          "",
          (name, url) -> {
            if (!GitCommands.isSafeRef(name) || GitRemote.parse(url) == null) {
              note(R.string.git_rt_invalid);
              return;
            }
            model.addRemote(name, url);
            dismiss();
          });
    } else {
      ask(
          R.string.git_rt_add_tag,
          R.string.git_rt_tag_hint,
          R.string.git_rt_message_hint,
          "",
          "",
          (name, message) -> {
            if (!GitCommands.isSafeRef(name)) {
              note(R.string.git_br_invalid);
              return;
            }
            model.createTag(name, message);
            dismiss();
          });
    }
  }

  private void askPublish() {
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

  private void note(@StringRes int text) {
    if (binding != null) {
      binding.empty.setVisibility(View.VISIBLE);
      binding.empty.setText(text);
    }
  }

  private void choose(Row row) {
    List<String> labels = new ArrayList<>();
    List<Runnable> actions = new ArrayList<>();
    if (remotesTab()) {
      labels.add(getString(R.string.git_rt_change_url));
      actions.add(
          () ->
              ask(
                  R.string.git_rt_change_url,
                  R.string.git_rt_url_hint,
                  0,
                  row.detail,
                  "",
                  (url, ignored) -> {
                    if (GitRemote.parse(url) == null) {
                      note(R.string.git_rt_invalid);
                      return;
                    }
                    model.setRemoteUrl(row.title, url);
                    dismiss();
                  }));
      labels.add(getString(R.string.git_rt_remove));
      actions.add(
          () -> {
            model.removeRemote(row.title);
            dismiss();
          });
    } else {
      labels.add(getString(R.string.git_rt_push_tag));
      actions.add(
          () -> {
            model.pushTag(row.title);
            dismiss();
          });
      labels.add(getString(R.string.git_rt_delete_tag));
      actions.add(
          () -> {
            model.deleteTag(row.title);
            dismiss();
          });
    }
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(row.title)
        .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).run())
        .show();
  }

  private interface Pair {
    void done(String first, String second);
  }

  /** Asks for one or two texts; a second hint of 0 means only one field. */
  private void ask(
      @StringRes int title,
      @StringRes int firstHint,
      @StringRes int secondHint,
      String firstValue,
      String secondValue,
      Pair callback) {
    int pad = (int) (20 * getResources().getDisplayMetrics().density);
    LinearLayout box = new LinearLayout(requireContext());
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(pad, pad / 2, pad, 0);
    EditText first = new EditText(requireContext());
    first.setSingleLine(true);
    first.setHint(firstHint);
    first.setText(firstValue);
    box.addView(first);
    final EditText second = secondHint == 0 ? null : new EditText(requireContext());
    if (second != null) {
      second.setSingleLine(true);
      second.setHint(secondHint);
      second.setText(secondValue);
      box.addView(second);
    }
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(title)
        .setView(box)
        .setPositiveButton(
            android.R.string.ok,
            (d, w) ->
                callback.done(
                    first.getText().toString().trim(),
                    second == null ? "" : second.getText().toString().trim()))
        .setNegativeButton(android.R.string.cancel, null)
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

    void bind(Row item) {
      row.name.setText(item.title);
      row.detail.setText(item.detail);
      row.detail.setVisibility(item.detail.isEmpty() ? View.GONE : View.VISIBLE);
      row.getRoot().setOnClickListener(v -> choose(item));
    }
  }
}
