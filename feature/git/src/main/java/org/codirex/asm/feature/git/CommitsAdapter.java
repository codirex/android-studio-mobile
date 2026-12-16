package org.codirex.asm.feature.git;

import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import org.codirex.asm.domain.git.GitCommit;
import org.codirex.asm.feature.git.databinding.ItemGitCommitBinding;

/** The history, newest first: a rail with a dot per commit, and the branches and tags on each. */
final class CommitsAdapter extends RecyclerView.Adapter<CommitsAdapter.Holder> {

  interface Listener {
    void open(GitCommit commit);

    void actions(GitCommit commit);
  }

  /** At most this many refs are shown on a commit; the rest is counted ("+2"). */
  private static final int MAX_REFS = 3;

  private final List<GitCommit> commits = new ArrayList<>();
  private final Listener listener;

  CommitsAdapter(Listener listener) {
    this.listener = listener;
  }

  void submit(List<GitCommit> list) {
    commits.clear();
    commits.addAll(list);
    notifyDataSetChanged();
  }

  @NonNull
  @Override
  public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
    return new Holder(ItemGitCommitBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
  }

  @Override
  public void onBindViewHolder(@NonNull Holder holder, int position) {
    GitCommit c = commits.get(position);
    ItemGitCommitBinding b = holder.binding;
    b.subject.setText(c.subject());
    CharSequence when =
        DateUtils.getRelativeTimeSpanString(c.time() * 1000, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS);
    b.meta.setText(c.shortHash() + " · " + c.author() + " · " + when);
    showRefs(b.refs, c.refs());
    boolean head = c.refs().contains("HEAD");
    b.dot.setBackgroundResource(head ? R.drawable.bg_git_dot : R.drawable.bg_git_dot_ring);
    showRail(b, position == 0, position == commits.size() - 1);
    b.getRoot().setOnClickListener(v -> listener.open(c));
    b.getRoot().setOnLongClickListener(
        v -> {
          listener.actions(c);
          return true;
        });
  }

  /** The rail runs through the dot: it starts at the dot of the first commit, ends at the dot of the last. */
  private static void showRail(ItemGitCommitBinding b, boolean first, boolean last) {
    float density = b.getRoot().getResources().getDisplayMetrics().density;
    int dotCentre = Math.round(20 * density);
    FrameLayout.LayoutParams rail = (FrameLayout.LayoutParams) b.rail.getLayoutParams();
    rail.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
    rail.topMargin = first ? dotCentre : 0;
    rail.height = last ? dotCentre : ViewGroup.LayoutParams.MATCH_PARENT;
    b.rail.setLayoutParams(rail);
    b.rail.setVisibility(first && last ? View.INVISIBLE : View.VISIBLE);
  }

  /** The refs of a commit as small chips: {@code HEAD -> main, origin/main, tag: v0.1}. */
  private static void showRefs(LinearLayout row, String refs) {
    row.removeAllViews();
    if (refs == null || refs.trim().isEmpty()) {
      row.setVisibility(View.GONE);
      return;
    }
    String[] parts = refs.split(",");
    int shown = 0;
    for (String part : parts) {
      String name = part.trim();
      if (name.isEmpty()) {
        continue;
      }
      if (shown == MAX_REFS) {
        row.addView(chip(row, "+" + (parts.length - MAX_REFS), false));
        break;
      }
      boolean head = name.startsWith("HEAD");
      name = name.replace("HEAD -> ", "HEAD → ");
      if (name.startsWith("tag: ")) {
        name = name.substring("tag: ".length());
      }
      row.addView(chip(row, name, head));
      shown++;
    }
    row.setVisibility(row.getChildCount() == 0 ? View.GONE : View.VISIBLE);
  }

  private static TextView chip(LinearLayout row, String text, boolean head) {
    TextView chip = (TextView) LayoutInflater.from(row.getContext()).inflate(R.layout.item_git_ref, row, false);
    chip.setText(text);
    if (head) {
      chip.setBackgroundResource(R.drawable.bg_git_ref_head);
      chip.setTextColor(
          com.google.android.material.color.MaterialColors.getColor(
              chip, com.google.android.material.R.attr.colorOnPrimaryContainer));
    }
    return chip;
  }

  @Override
  public int getItemCount() {
    return commits.size();
  }

  static final class Holder extends RecyclerView.ViewHolder {
    final ItemGitCommitBinding binding;

    Holder(ItemGitCommitBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }
  }
}
