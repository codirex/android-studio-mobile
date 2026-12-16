package org.codirex.asm.feature.git;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import org.codirex.asm.domain.git.GitDiff;
import org.codirex.asm.feature.git.databinding.ItemGitDiffBinding;

/**
 * A diff as rows: a line per file (for a commit), then each hunk as a card: its header with the
 * Stage button, and its lines tinted green and red.
 */
final class DiffAdapter extends RecyclerView.Adapter<DiffAdapter.Holder> {

  /** The button of a hunk. */
  interface Listener {
    void hunk(GitDiff.FileDiff file, GitDiff.Hunk hunk);
  }

  private static final class Row {
    final GitDiff.FileDiff file;
    final GitDiff.Hunk hunk;
    final GitDiff.Line line;
    /** The last row of its hunk: the card ends here. */
    boolean last;

    Row(GitDiff.FileDiff file, GitDiff.Hunk hunk, GitDiff.Line line) {
      this.file = file;
      this.hunk = hunk;
      this.line = line;
    }
  }

  private final List<Row> rows = new ArrayList<>();
  private final Listener listener;
  private final String hunkLabel;

  DiffAdapter(Listener listener, String hunkLabel) {
    this.listener = listener;
    this.hunkLabel = hunkLabel;
  }

  void submit(List<GitDiff.FileDiff> files, boolean showFileNames) {
    rows.clear();
    for (GitDiff.FileDiff f : files) {
      if (showFileNames) {
        rows.add(new Row(f, null, null));
      }
      for (GitDiff.Hunk h : f.hunks()) {
        Row header = new Row(f, h, null);
        rows.add(header);
        Row previous = header;
        for (GitDiff.Line l : h.lines()) {
          previous = new Row(f, h, l);
          rows.add(previous);
        }
        previous.last = true;
      }
    }
    notifyDataSetChanged();
  }

  @NonNull
  @Override
  public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
    return new Holder(ItemGitDiffBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
  }

  @Override
  public void onBindViewHolder(@NonNull Holder holder, int position) {
    Row row = rows.get(position);
    ItemGitDiffBinding b = holder.binding;
    b.action.setVisibility(View.GONE);
    b.text.setTypeface(holder.mono);
    b.text.setTextColor(
        com.google.android.material.color.MaterialColors.getColor(
            b.text, com.google.android.material.R.attr.colorOnSurface));
    b.getRoot().setBackground(null);
    float density = b.getRoot().getResources().getDisplayMetrics().density;
    ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) b.getRoot().getLayoutParams();
    margins.bottomMargin = row.last ? Math.round(10 * density) : 0;
    margins.topMargin = 0;
    if (row.line != null) {
      GitDiff.Line l = row.line;
      int number = l.kind() == GitDiff.Kind.REMOVED ? l.oldNumber() : l.newNumber();
      b.number.setText(number > 0 ? String.valueOf(number) : "");
      String sign = l.kind() == GitDiff.Kind.ADDED ? "+" : l.kind() == GitDiff.Kind.REMOVED ? "-" : " ";
      b.text.setText(l.kind() == GitDiff.Kind.NOTE ? l.text() : sign + l.text());
      int background;
      if (l.kind() == GitDiff.Kind.ADDED) {
        background = row.last ? R.drawable.bg_diff_add_last : R.drawable.bg_diff_add;
      } else if (l.kind() == GitDiff.Kind.REMOVED) {
        background = row.last ? R.drawable.bg_diff_rem_last : R.drawable.bg_diff_rem;
      } else {
        background = row.last ? R.drawable.bg_diff_ctx_last : R.drawable.bg_diff_ctx;
      }
      b.getRoot().setBackgroundResource(background);
    } else if (row.hunk != null) {
      b.number.setText("");
      b.text.setText(row.hunk.header());
      b.text.setTextColor(
          com.google.android.material.color.MaterialColors.getColor(
              b.text, com.google.android.material.R.attr.colorPrimary));
      b.getRoot().setBackgroundResource(R.drawable.bg_diff_head);
      if (hunkLabel != null && !row.file.isBinary()) {
        b.action.setVisibility(View.VISIBLE);
        b.action.setText(hunkLabel);
        b.action.setOnClickListener(v -> listener.hunk(row.file, row.hunk));
      }
    } else {
      b.number.setText("");
      b.text.setText(row.file.path() + "   +" + row.file.additions() + " -" + row.file.deletions());
      b.text.setTypeface(Typeface.create(holder.mono, Typeface.BOLD));
      margins.topMargin = Math.round(8 * density);
    }
    b.getRoot().setLayoutParams(margins);
  }

  @Override
  public int getItemCount() {
    return rows.size();
  }

  static final class Holder extends RecyclerView.ViewHolder {
    final ItemGitDiffBinding binding;
    /** The font of the layout (JetBrains Mono), kept to come back to after a bold title row. */
    final Typeface mono;

    Holder(ItemGitDiffBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
      this.mono = binding.text.getTypeface();
    }
  }
}
