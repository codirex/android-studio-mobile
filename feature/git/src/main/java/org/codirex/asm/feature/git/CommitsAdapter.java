package org.codirex.asm.feature.git;

import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;
import org.codirex.asm.domain.git.GitCommit;
import org.codirex.asm.feature.git.databinding.ItemGitCommitBinding;

/** The history, newest first. */
final class CommitsAdapter extends RecyclerView.Adapter<CommitsAdapter.Holder> {

  interface Listener {
    void open(GitCommit commit);

    void actions(GitCommit commit);
  }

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
    holder.binding.subject.setText(c.subject());
    CharSequence when =
        DateUtils.getRelativeTimeSpanString(c.time() * 1000, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS);
    holder.binding.meta.setText(c.shortHash() + " · " + c.author() + " · " + when);
    holder.binding.refs.setText(c.refs());
    holder.binding.refs.setVisibility(c.refs().isEmpty() ? View.GONE : View.VISIBLE);
    holder.binding.getRoot().setOnClickListener(v -> listener.open(c));
    holder.binding.getRoot().setOnLongClickListener(
        v -> {
          listener.actions(c);
          return true;
        });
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
