package org.codirex.asm.feature.git;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import org.codirex.asm.domain.git.GitStatus;
import org.codirex.asm.feature.git.databinding.ItemGitChangeBinding;
import org.codirex.asm.feature.git.databinding.ItemGitHeaderBinding;

/** The files of the status in three groups: conflicts, staged and changes. */
final class ChangesAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

  /** What the person can do with a row. */
  interface Listener {
    void open(GitStatus.Entry entry, boolean staged);

    void toggle(GitStatus.Entry entry, boolean staged);

    void toggleAll(List<GitStatus.Entry> entries, boolean staged);

    void discard(GitStatus.Entry entry);

    void resolve(GitStatus.Entry entry);
  }

  private static final int HEADER = 0;
  private static final int ENTRY = 1;

  private static final class Row {
    final String title;
    final GitStatus.Entry entry;
    final List<GitStatus.Entry> group;
    final boolean staged;

    Row(String title, GitStatus.Entry entry, List<GitStatus.Entry> group, boolean staged) {
      this.title = title;
      this.entry = entry;
      this.group = group;
      this.staged = staged;
    }
  }

  private final List<Row> rows = new ArrayList<>();
  private final Listener listener;
  private final String conflictsTitle;
  private final String stagedTitle;
  private final String changesTitle;
  private final String stageLabel;
  private final String unstageLabel;
  private final String allLabel;

  ChangesAdapter(
      Listener listener,
      String conflictsTitle,
      String stagedTitle,
      String changesTitle,
      String stageLabel,
      String unstageLabel,
      String allLabel) {
    this.listener = listener;
    this.conflictsTitle = conflictsTitle;
    this.stagedTitle = stagedTitle;
    this.changesTitle = changesTitle;
    this.stageLabel = stageLabel;
    this.unstageLabel = unstageLabel;
    this.allLabel = allLabel;
  }

  void submit(GitStatus status) {
    rows.clear();
    if (status != null) {
      add(conflictsTitle, status.conflicts(), false);
      add(stagedTitle, status.staged(), true);
      add(changesTitle, status.unstaged(), false);
    }
    notifyDataSetChanged();
  }

  private void add(String title, List<GitStatus.Entry> entries, boolean staged) {
    if (entries.isEmpty()) {
      return;
    }
    rows.add(new Row(title + " · " + entries.size(), null, entries, staged));
    for (GitStatus.Entry e : entries) {
      rows.add(new Row(null, e, entries, staged));
    }
  }

  @Override
  public int getItemCount() {
    return rows.size();
  }

  @Override
  public int getItemViewType(int position) {
    return rows.get(position).entry == null ? HEADER : ENTRY;
  }

  @NonNull
  @Override
  public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
    LayoutInflater inflater = LayoutInflater.from(parent.getContext());
    if (type == HEADER) {
      return new HeaderHolder(ItemGitHeaderBinding.inflate(inflater, parent, false));
    }
    return new EntryHolder(ItemGitChangeBinding.inflate(inflater, parent, false));
  }

  @Override
  public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
    Row row = rows.get(position);
    if (holder instanceof HeaderHolder) {
      HeaderHolder h = (HeaderHolder) holder;
      h.binding.title.setText(row.title);
      boolean conflicts = row.group.get(0).isConflict();
      h.binding.action.setVisibility(conflicts ? View.GONE : View.VISIBLE);
      h.binding.action.setText(row.staged ? unstageLabel + " " + allLabel : stageLabel + " " + allLabel);
      h.binding.action.setOnClickListener(v -> listener.toggleAll(row.group, row.staged));
      return;
    }
    EntryHolder h = (EntryHolder) holder;
    GitStatus.Entry e = row.entry;
    String path = e.path();
    int slash = path.lastIndexOf('/');
    h.binding.name.setText(slash >= 0 ? path.substring(slash + 1) : path);
    h.binding.folder.setText(slash >= 0 ? path.substring(0, slash) : "");
    h.binding.folder.setVisibility(slash >= 0 ? View.VISIBLE : View.GONE);
    char letter = row.staged ? e.index() : e.isUntracked() ? 'U' : e.isConflict() ? '!' : e.worktree();
    h.binding.badge.setText(String.valueOf(letter == '?' ? 'U' : letter));
    h.binding.badge.setTextColor(color(letter));
    h.binding.action.setVisibility(e.isConflict() ? View.GONE : View.VISIBLE);
    h.binding.action.setIconResource(row.staged ? R.drawable.ic_git_minus : R.drawable.ic_git_plus);
    h.binding.action.setContentDescription(row.staged ? unstageLabel : stageLabel);
    h.binding.action.setOnClickListener(v -> listener.toggle(e, row.staged));
    h.binding.getRoot().setOnClickListener(v -> listener.open(e, row.staged));
    h.binding.getRoot().setOnLongClickListener(
        v -> {
          if (e.isConflict()) {
            listener.resolve(e);
            return true;
          }
          if (row.staged) {
            return false;
          }
          listener.discard(e);
          return true;
        });
  }

  private static int color(char letter) {
    switch (letter) {
      case 'A':
      case '?':
      case 'U':
        return Color.parseColor("#43A047");
      case 'D':
        return Color.parseColor("#E53935");
      case '!':
        return Color.parseColor("#FB8C00");
      default:
        return Color.parseColor("#1E88E5");
    }
  }

  private static final class HeaderHolder extends RecyclerView.ViewHolder {
    final ItemGitHeaderBinding binding;

    HeaderHolder(ItemGitHeaderBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }
  }

  private static final class EntryHolder extends RecyclerView.ViewHolder {
    final ItemGitChangeBinding binding;

    EntryHolder(ItemGitChangeBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }
  }
}
