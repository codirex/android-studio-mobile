package org.codirex.asm.feature.git;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import java.util.List;
import org.codirex.asm.domain.git.GitBlame;
import org.codirex.asm.feature.git.databinding.SheetGitBlameBinding;

/** The lines of a file, each with the commit and author that last changed it; a tap opens that commit. */
public final class GitBlameSheet extends BottomSheetDialogFragment {

  private static final String PATH = "path";

  static GitBlameSheet of(String path) {
    Bundle args = new Bundle();
    args.putString(PATH, path);
    GitBlameSheet sheet = new GitBlameSheet();
    sheet.setArguments(args);
    return sheet;
  }

  private SheetGitBlameBinding binding;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
    binding = SheetGitBlameBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
    GitViewModel model = new ViewModelProvider(requireParentFragment()).get(GitViewModel.class);
    String path = requireArguments().getString(PATH);
    binding.title.setText(getString(R.string.git_blame_title, path));
    binding.lines.setLayoutManager(new LinearLayoutManager(requireContext()));
    model.loadBlame(
        path,
        (lines, error) -> {
          if (binding == null) {
            return;
          }
          binding.lines.setAdapter(new LinesAdapter(lines, this::open));
          boolean empty = lines.isEmpty();
          binding.note.setVisibility(empty ? View.VISIBLE : View.GONE);
          binding.note.setText(error != null ? error : getString(R.string.git_blame_empty));
        });
  }

  private void open(GitBlame.Line line) {
    if (!line.committed()) {
      return;
    }
    GitDiffSheet.of(null, false, false, line.hash(), line.shortHash() + "  " + line.author())
        .show(getParentFragmentManager(), "diff");
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }

  private interface Opener {
    void open(GitBlame.Line line);
  }

  private static final class LinesAdapter extends RecyclerView.Adapter<LinesAdapter.Holder> {

    private final List<GitBlame.Line> lines;
    private final Opener opener;

    LinesAdapter(List<GitBlame.Line> lines, Opener opener) {
      this.lines = lines;
      this.opener = opener;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
      TextView view = new TextView(parent.getContext());
      view.setTypeface(Typeface.MONOSPACE);
      view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
      view.setSingleLine(true);
      view.setEllipsize(TextUtils.TruncateAt.END);
      int h = (int) (16 * parent.getResources().getDisplayMetrics().density);
      int v = (int) (2 * parent.getResources().getDisplayMetrics().density);
      view.setPadding(h, v, h, v);
      view.setLayoutParams(
          new RecyclerView.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
      return new Holder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
      GitBlame.Line line = lines.get(position);
      String author = line.author().length() > 10 ? line.author().substring(0, 10) : line.author();
      String prefix = String.format("%-7.7s %-10s ", line.committed() ? line.shortHash() : "", author);
      SpannableStringBuilder text = new SpannableStringBuilder(prefix);
      int hue = (line.hash().hashCode() & 0x7fffffff) % 360;
      text.setSpan(
          new ForegroundColorSpan(Color.HSVToColor(new float[] {hue, 0.5f, 0.85f})),
          0,
          prefix.length(),
          Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      text.append(line.text().replace("\t", "  "));
      holder.view.setText(text);
      holder.view.setOnClickListener(v -> opener.open(line));
    }

    @Override
    public int getItemCount() {
      return lines.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
      final TextView view;

      Holder(TextView view) {
        super(view);
        this.view = view;
      }
    }
  }
}
