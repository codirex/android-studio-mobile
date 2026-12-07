package org.codirex.asm.feature.git;

import android.graphics.Color;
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

/** A diff as rows: a line per file, a line per hunk (with its button) and the lines of the hunks. */
final class DiffAdapter extends RecyclerView.Adapter<DiffAdapter.Holder> {

  /** The button of a hunk. */
  interface Listener {
    void hunk(GitDiff.FileDiff file, GitDiff.Hunk hunk);
  }

  private static final class Row {
    final GitDiff.FileDiff file;
    final GitDiff.Hunk hunk;
    final GitDiff.Line line;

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
        rows.add(new Row(f, h, null));
        for (GitDiff.Line l : h.lines()) {
          rows.add(new Row(f, h, l));
        }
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
    b.text.setTypeface(Typeface.MONOSPACE);
    b.text.setTextColor(
        com.google.android.material.color.MaterialColors.getColor(
            b.text, com.google.android.material.R.attr.colorOnSurface));
    b.getRoot().setBackgroundColor(Color.TRANSPARENT);
    if (row.line != null) {
      GitDiff.Line l = row.line;
      int number = l.kind() == GitDiff.Kind.REMOVED ? l.oldNumber() : l.newNumber();
      b.number.setText(number > 0 ? String.valueOf(number) : "");
      String sign = l.kind() == GitDiff.Kind.ADDED ? "+" : l.kind() == GitDiff.Kind.REMOVED ? "-" : " ";
      b.text.setText(l.kind() == GitDiff.Kind.NOTE ? l.text() : sign + l.text());
      if (l.kind() == GitDiff.Kind.ADDED) {
        b.getRoot().setBackgroundColor(Color.argb(0x33, 0x43, 0xA0, 0x47));
      } else if (l.kind() == GitDiff.Kind.REMOVED) {
        b.getRoot().setBackgroundColor(Color.argb(0x33, 0xE5, 0x39, 0x35));
      }
    } else if (row.hunk != null) {
      b.number.setText("");
      b.text.setText(row.hunk.header());
      b.text.setTextColor(Color.parseColor("#1E88E5"));
      b.getRoot().setBackgroundColor(Color.argb(0x22, 0x1E, 0x88, 0xE5));
      if (hunkLabel != null && !row.file.isBinary()) {
        b.action.setVisibility(View.VISIBLE);
        b.action.setText(hunkLabel);
        b.action.setOnClickListener(v -> listener.hunk(row.file, row.hunk));
      }
    } else {
      b.number.setText("");
      b.text.setText(row.file.path() + "   +" + row.file.additions() + " -" + row.file.deletions());
      b.text.setTypeface(Typeface.DEFAULT_BOLD);
    }
  }

  @Override
  public int getItemCount() {
    return rows.size();
  }

  static final class Holder extends RecyclerView.ViewHolder {
    final ItemGitDiffBinding binding;

    Holder(ItemGitDiffBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }
  }
}
