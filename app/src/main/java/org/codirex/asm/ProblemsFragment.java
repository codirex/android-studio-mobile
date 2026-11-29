package org.codirex.asm;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import java.util.Collections;
import java.util.List;
import org.codirex.asm.databinding.FragmentProblemsBinding;
import org.codirex.asm.databinding.ItemProjectProblemBinding;
import org.codirex.asm.domain.editor.Problem;
import org.codirex.asm.domain.editor.ProblemBoard;

/**
 * The problems of the open project on one screen: what the language servers found in the files
 * and what the last build complained about, errors first. A tap opens the file at the line. The
 * app composes it because the editor and the build screen must not know each other (ADR-0010).
 */
public final class ProblemsFragment extends Fragment {

  /** What the screen needs from the activity that shows it. */
  interface Host {
    ProblemBoard problemBoard();

    /** Goes back to the project and opens a file with the caret on {@code line} (1-based). */
    void problemOpen(String relativePath, int line);
  }

  private FragmentProblemsBinding binding;
  private ProblemAdapter adapter;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentProblemsBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    adapter = new ProblemAdapter(getLayoutInflater());
    binding.problemsList.setAdapter(adapter);
    binding.problemsList.setOnItemClickListener(
        (parent, row, position, id) -> {
          Problem problem = adapter.getItem(position);
          if (!problem.path().isEmpty()) {
            ((Host) requireActivity()).problemOpen(problem.path(), Math.max(problem.line(), 1));
          }
        });
    refresh();
  }

  /** Reads the board again; called when it changes. */
  void refresh() {
    if (binding == null) {
      return;
    }
    ProblemBoard board = ((Host) requireActivity()).problemBoard();
    adapter.set(board.snapshot());
    binding.problemsSummary.setText(
        getString(
            R.string.problems_summary,
            board.count(Problem.Severity.ERROR),
            board.count(Problem.Severity.WARNING)));
    binding.problemsEmpty.setVisibility(adapter.getCount() == 0 ? View.VISIBLE : View.GONE);
  }

  @Override
  public void onDestroyView() {
    binding = null;
    super.onDestroyView();
  }

  private static final class ProblemAdapter extends BaseAdapter {
    private final LayoutInflater inflater;
    private List<Problem> items = Collections.emptyList();

    ProblemAdapter(LayoutInflater inflater) {
      this.inflater = inflater;
    }

    void set(List<Problem> problems) {
      items = problems;
      notifyDataSetChanged();
    }

    @Override
    public int getCount() {
      return items.size();
    }

    @Override
    public Problem getItem(int position) {
      return items.get(position);
    }

    @Override
    public long getItemId(int position) {
      return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
      ItemProjectProblemBinding row =
          convertView == null
              ? ItemProjectProblemBinding.inflate(inflater, parent, false)
              : ItemProjectProblemBinding.bind(convertView);
      Problem problem = getItem(position);
      row.problemMessage.setText(problem.message());
      String where = problem.path().isEmpty() ? "" : problem.path();
      if (problem.line() > 0) {
        where += ":" + problem.line();
      }
      row.problemLocation.setText(
          where.isEmpty() ? problem.source() : problem.source() + " · " + where);
      int color =
          problem.severity() == Problem.Severity.ERROR
              ? Color.parseColor("#FFFF6B6B")
              : problem.severity() == Problem.Severity.WARNING
                  ? Color.parseColor("#FFFFB300")
                  : Color.parseColor("#FF8AB4F8");
      GradientDrawable dot = new GradientDrawable();
      dot.setShape(GradientDrawable.OVAL);
      dot.setColor(color);
      row.problemBadge.setBackground(dot);
      row.problemBadge.setText(
          problem.severity() == Problem.Severity.ERROR
              ? "!"
              : problem.severity() == Problem.Severity.WARNING ? "▲" : "i");
      return row.getRoot();
    }
  }
}
