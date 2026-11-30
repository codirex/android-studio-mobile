package org.codirex.asm;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.BackgroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.PatternSyntaxException;
import org.codirex.asm.databinding.FragmentSearchBinding;
import org.codirex.asm.databinding.ItemSearchHitBinding;
import org.codirex.asm.domain.palette.ProjectSearch;

/**
 * Search in the text of the files of the open project: a field, two switches (case, regular
 * expression) and the matching lines. Typing searches again after a short pause and drops the
 * search that was still running. A tap opens the file at the line. The app composes it because
 * features must not know each other (ADR-0010).
 */
public final class SearchFragment extends Fragment {

  /** What the screen needs from the activity that shows it. */
  interface Host {
    File searchProjectDirectory();

    /** Goes back to the project and opens a file with the caret on {@code line} (1-based). */
    void searchOpen(String relativePath, int line);
  }

  private static final int MAX_HITS = 500;
  private static final long PAUSE_MS = 300;

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Runnable startSearch = this::search;
  private FragmentSearchBinding binding;
  private HitAdapter adapter;
  private int token;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentSearchBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    adapter = new HitAdapter(getLayoutInflater());
    binding.searchList.setAdapter(adapter);
    binding.searchList.setOnItemClickListener(
        (parent, row, position, id) -> {
          ProjectSearch.Hit hit = adapter.getItem(position);
          ((Host) requireActivity()).searchOpen(hit.path(), hit.line());
        });
    TextWatcher again =
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            schedule();
          }
        };
    binding.searchQuery.addTextChangedListener(again);
    binding.searchCase.setOnCheckedChangeListener((b, checked) -> schedule());
    binding.searchRegex.setOnCheckedChangeListener((b, checked) -> schedule());
    binding.searchQuery.setOnEditorActionListener(
        (v, actionId, event) -> {
          if (actionId == EditorInfo.IME_ACTION_SEARCH) {
            handler.removeCallbacks(startSearch);
            search();
            return true;
          }
          return false;
        });
    binding.searchQuery.requestFocus();
  }

  private void schedule() {
    handler.removeCallbacks(startSearch);
    handler.postDelayed(startSearch, PAUSE_MS);
  }

  private void search() {
    if (binding == null) {
      return;
    }
    final int mine = ++token;
    final String query = binding.searchQuery.getText().toString();
    final boolean matchCase = binding.searchCase.isChecked();
    final boolean regex = binding.searchRegex.isChecked();
    final File root = ((Host) requireActivity()).searchProjectDirectory();
    if (query.isEmpty()) {
      adapter.set(Collections.<ProjectSearch.Hit>emptyList());
      binding.searchStatus.setText("");
      return;
    }
    worker.execute(
        () -> {
          List<ProjectSearch.Hit> hits;
          boolean invalid = false;
          try {
            hits = ProjectSearch.search(root, query, matchCase, regex, MAX_HITS, () -> token != mine);
          } catch (PatternSyntaxException e) {
            hits = Collections.emptyList();
            invalid = true;
          }
          final List<ProjectSearch.Hit> found = hits;
          final boolean bad = invalid;
          handler.post(
              () -> {
                if (binding == null || token != mine) {
                  return;
                }
                adapter.set(found);
                binding.searchStatus.setText(
                    bad
                        ? getString(R.string.search_invalid)
                        : found.isEmpty()
                            ? getString(R.string.search_none)
                            : found.size() >= MAX_HITS
                                ? getString(R.string.search_limit, MAX_HITS)
                                : getString(R.string.search_matches, found.size()));
              });
        });
  }

  @Override
  public void onDestroyView() {
    token++;
    handler.removeCallbacksAndMessages(null);
    binding = null;
    super.onDestroyView();
  }

  @Override
  public void onDestroy() {
    worker.shutdownNow();
    super.onDestroy();
  }

  private static final class HitAdapter extends BaseAdapter {
    private final LayoutInflater inflater;
    private List<ProjectSearch.Hit> items = Collections.emptyList();

    HitAdapter(LayoutInflater inflater) {
      this.inflater = inflater;
    }

    void set(List<ProjectSearch.Hit> hits) {
      items = hits;
      notifyDataSetChanged();
    }

    @Override
    public int getCount() {
      return items.size();
    }

    @Override
    public ProjectSearch.Hit getItem(int position) {
      return items.get(position);
    }

    @Override
    public long getItemId(int position) {
      return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
      ItemSearchHitBinding row =
          convertView == null
              ? ItemSearchHitBinding.inflate(inflater, parent, false)
              : ItemSearchHitBinding.bind(convertView);
      ProjectSearch.Hit hit = getItem(position);
      row.hitLocation.setText(hit.path() + ":" + hit.line());
      SpannableString text = new SpannableString(hit.text());
      text.setSpan(
          new BackgroundColorSpan(Color.parseColor("#553DDC84")),
          hit.matchStart(),
          hit.matchEnd(),
          Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      row.hitText.setText(text);
      return row.getRoot();
    }
  }
}
