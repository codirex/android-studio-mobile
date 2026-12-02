package org.codirex.asm;

import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import org.codirex.asm.databinding.DialogResourceEditBinding;
import org.codirex.asm.databinding.FragmentResourcesBinding;
import org.codirex.asm.databinding.ItemResourceRowBinding;
import org.codirex.asm.domain.resmanager.ResourceEditor;
import org.codirex.asm.domain.resmanager.ResourceEntry;
import org.codirex.asm.domain.resmanager.ResourceTable;

/**
 * The value resources of the open project (strings, colors, dimensions, integers, booleans) with
 * their translations side by side: search, add, edit and delete without opening the XML. Strings
 * that lack a language of the project are marked. The files are changed with the smallest edit, and
 * the editor reloads the ones that are open. The app composes it because features must not know each
 * other (ADR-0010).
 */
public final class ResourcesFragment extends Fragment {

  /** What the screen needs from the activity that shows it. */
  interface Host {
    File resourcesProjectDirectory();

    /** Files (relative to the project) that were written; open tabs of them must reload. */
    void resourcesChanged(List<String> files);
  }

  private static final long PAUSE_MS = 250;
  private static final Pattern LANGUAGE = Pattern.compile("[a-z]{2,3}(-r[A-Z]{2})?");

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Runnable refilter = this::showRows;
  private FragmentResourcesBinding binding;
  private RowAdapter adapter;
  private ResourceTable table = ResourceTable.empty();

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentResourcesBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    adapter = new RowAdapter(getLayoutInflater());
    binding.resourcesList.setAdapter(adapter);
    binding.resourcesList.setOnItemClickListener(
        (parent, row, position, id) -> edit(adapter.getItem(position)));

    List<String> labels = new ArrayList<>();
    labels.add(getString(R.string.resources_all));
    for (String type : ResourceTable.TYPES) {
      labels.add(typeLabel(type));
    }
    ArrayAdapter<String> types =
        new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, labels);
    binding.resourcesType.setAdapter(types);
    binding.resourcesType.setOnItemSelectedListener(
        new AdapterView.OnItemSelectedListener() {
          @Override
          public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
            showRows();
          }

          @Override
          public void onNothingSelected(AdapterView<?> parent) {}
        });
    binding.resourcesQuery.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            handler.removeCallbacks(refilter);
            handler.postDelayed(refilter, PAUSE_MS);
          }
        });
    binding.resourcesAdd.setOnClickListener(v -> edit(null));
    reload();
  }

  private String typeLabel(String type) {
    switch (type) {
      case "string":
        return getString(R.string.resources_type_string);
      case "color":
        return getString(R.string.resources_type_color);
      case "dimen":
        return getString(R.string.resources_type_dimen);
      case "integer":
        return getString(R.string.resources_type_integer);
      default:
        return getString(R.string.resources_type_bool);
    }
  }

  /** The type chosen in the spinner, or null for all of them. */
  @Nullable
  private String selectedType() {
    int position = binding.resourcesType.getSelectedItemPosition();
    return position <= 0 ? null : ResourceTable.TYPES.get(position - 1);
  }

  private File root() {
    return ((Host) requireActivity()).resourcesProjectDirectory();
  }

  private void reload() {
    final File root = root();
    worker.execute(
        () -> {
          final ResourceTable scanned = ResourceTable.scan(root);
          handler.post(
              () -> {
                if (binding == null) {
                  return;
                }
                table = scanned;
                showRows();
              });
        });
  }

  private void showRows() {
    if (binding == null) {
      return;
    }
    List<ResourceTable.Row> rows =
        table.filter(selectedType(), binding.resourcesQuery.getText().toString());
    adapter.set(rows);
    int missing = table.untranslated();
    binding.resourcesStatus.setText(
        rows.isEmpty()
            ? getString(R.string.resources_none)
            : missing > 0
                ? getString(R.string.resources_count_missing, rows.size(), missing)
                : getString(R.string.resources_count, rows.size()));
  }

  /** Opens the editor of a row, or of a new resource when {@code row} is null. */
  private void edit(@Nullable ResourceTable.Row row) {
    if (table.resFolders().isEmpty()) {
      Toast.makeText(requireContext(), R.string.resources_no_project, Toast.LENGTH_SHORT).show();
      return;
    }
    final DialogResourceEditBinding form = DialogResourceEditBinding.inflate(getLayoutInflater());
    final Map<String, EditText> fields = new LinkedHashMap<>();
    final String type;
    if (row == null) {
      String chosen = selectedType();
      type = chosen == null ? "string" : chosen;
      List<String> labels = new ArrayList<>();
      for (String t : ResourceTable.TYPES) {
        labels.add(typeLabel(t));
      }
      form.dialogResType.setAdapter(
          new ArrayAdapter<>(requireContext(), android.R.layout.simple_spinner_dropdown_item, labels));
      form.dialogResType.setSelection(ResourceTable.TYPES.indexOf(type));
      addField(form, fields, "", "");
    } else {
      type = row.type();
      form.dialogResName.setText(row.name());
      form.dialogResName.setEnabled(false);
      form.dialogResType.setVisibility(View.GONE);
      List<String> qualifiers = row.qualifiers();
      if (!qualifiers.contains("")) {
        qualifiers.add(0, "");
      }
      if (type.equals("string")) {
        for (String locale : table.locales(row.resFolder())) {
          if (!qualifiers.contains(locale)) {
            qualifiers.add(locale);
          }
        }
      }
      for (String qualifier : qualifiers) {
        ResourceEntry entry = row.get(qualifier);
        addField(form, fields, qualifier, entry == null ? "" : entry.value());
      }
    }
    form.dialogResLocale.setVisibility(type.equals("string") || row == null ? View.VISIBLE : View.GONE);
    form.dialogResLocale.setOnClickListener(v -> askLanguage(form, fields));

    AlertDialog.Builder builder =
        new AlertDialog.Builder(requireContext())
            .setTitle(row == null ? getString(R.string.resources_new) : row.name())
            .setView(form.getRoot())
            .setNegativeButton(R.string.resources_cancel, null)
            .setPositiveButton(R.string.resources_save, null);
    if (row != null) {
      builder.setNeutralButton(R.string.resources_delete, null);
    }
    final AlertDialog dialog = builder.create();
    dialog.setOnShowListener(
        d -> {
          // The buttons are set again here so that a rejected form keeps the dialog open.
          dialog
              .getButton(AlertDialog.BUTTON_POSITIVE)
              .setOnClickListener(
                  v -> {
                    if (save(form, fields, row)) {
                      dialog.dismiss();
                    }
                  });
          if (row != null) {
            dialog
                .getButton(AlertDialog.BUTTON_NEUTRAL)
                .setOnClickListener(
                    v -> {
                      dialog.dismiss();
                      confirmDelete(row);
                    });
          }
        });
    dialog.show();
  }

  private void addField(
      DialogResourceEditBinding form, Map<String, EditText> fields, String qualifier, String value) {
    EditText field = new EditText(requireContext());
    field.setHint(qualifier.isEmpty() ? getString(R.string.resources_default) : qualifier);
    field.setText(value);
    field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
    field.setMinLines(1);
    field.setMaxLines(6);
    form.dialogResFields.addView(field);
    fields.put(qualifier, field);
  }

  private void askLanguage(DialogResourceEditBinding form, Map<String, EditText> fields) {
    final EditText code = new EditText(requireContext());
    code.setHint(R.string.resources_language_hint);
    code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.resources_add_language)
        .setView(code)
        .setNegativeButton(R.string.resources_cancel, null)
        .setPositiveButton(
            R.string.resources_add,
            (d, which) -> {
              String language = code.getText().toString().trim();
              if (!LANGUAGE.matcher(language).matches()) {
                Toast.makeText(requireContext(), R.string.resources_language_invalid, Toast.LENGTH_SHORT)
                    .show();
              } else if (!fields.containsKey(language)) {
                addField(form, fields, language, "");
              }
            })
        .show();
  }

  /** Writes what the form holds. Returns false (and says why) when the form cannot be saved yet. */
  private boolean save(
      DialogResourceEditBinding form, Map<String, EditText> fields, @Nullable ResourceTable.Row row) {
    final File root = root();
    final Map<String, String> values = new LinkedHashMap<>();
    for (Map.Entry<String, EditText> field : fields.entrySet()) {
      values.put(field.getKey(), field.getValue().getText().toString());
    }
    if (row != null) {
      final ResourceTable.Row existing = row;
      run(
          () -> {
            List<String> written = new ArrayList<>();
            for (Map.Entry<String, String> value : values.entrySet()) {
              ResourceEntry old = existing.get(value.getKey());
              String before = old == null ? "" : old.value();
              if (!value.getValue().equals(before)) {
                ResourceEditor.apply(root, existing, value.getKey(), value.getValue(), written);
              }
            }
            return written;
          });
      return true;
    }
    final String name = form.dialogResName.getText().toString().trim();
    if (!ResourceEditor.validName(name)) {
      Toast.makeText(requireContext(), R.string.resources_invalid_name, Toast.LENGTH_LONG).show();
      return false;
    }
    final String type = ResourceTable.TYPES.get(form.dialogResType.getSelectedItemPosition());
    if (values.get("").trim().isEmpty()) {
      Toast.makeText(requireContext(), R.string.resources_needs_value, Toast.LENGTH_SHORT).show();
      return false;
    }
    final String folder = table.resFolders().get(0);
    for (ResourceTable.Row other : table.rows()) {
      if (other.type().equals(type) && other.name().equals(name) && other.resFolder().equals(folder)) {
        Toast.makeText(requireContext(), getString(R.string.resources_exists, name), Toast.LENGTH_SHORT).show();
        return false;
      }
    }
    run(
        () -> {
          List<String> written = new ArrayList<>();
          for (Map.Entry<String, String> value : values.entrySet()) {
            if (value.getValue().isEmpty()) {
              continue;
            }
            String path = ResourceEditor.add(root, folder, value.getKey(), type, name, value.getValue(), true);
            if (path != null && !written.contains(path)) {
              written.add(path);
            }
          }
          return written;
        });
    return true;
  }

  private void confirmDelete(final ResourceTable.Row row) {
    new AlertDialog.Builder(requireContext())
        .setTitle(getString(R.string.resources_delete_title, row.name()))
        .setMessage(R.string.resources_delete_message)
        .setNegativeButton(R.string.resources_cancel, null)
        .setPositiveButton(
            R.string.resources_delete,
            (d, which) -> {
              final File root = root();
              run(
                  () -> {
                    List<String> written = new ArrayList<>();
                    for (String qualifier : row.qualifiers()) {
                      String path = ResourceEditor.remove(root, row.get(qualifier));
                      if (path != null && !written.contains(path)) {
                        written.add(path);
                      }
                    }
                    return written;
                  });
            })
        .show();
  }

  /** A change of files that can fail on I/O. */
  private interface Change {
    List<String> run() throws IOException;
  }

  private void run(final Change change) {
    worker.execute(
        () -> {
          List<String> written;
          boolean failed = false;
          try {
            written = change.run();
          } catch (IOException e) {
            written = Collections.emptyList();
            failed = true;
          }
          final List<String> files = written;
          final boolean bad = failed;
          handler.post(
              () -> {
                if (binding == null) {
                  return;
                }
                if (bad) {
                  Toast.makeText(requireContext(), R.string.resources_failed, Toast.LENGTH_LONG).show();
                } else if (!files.isEmpty()) {
                  ((Host) requireActivity()).resourcesChanged(files);
                }
                reload();
              });
        });
  }

  @Override
  public void onDestroyView() {
    handler.removeCallbacksAndMessages(null);
    binding = null;
    super.onDestroyView();
  }

  @Override
  public void onDestroy() {
    worker.shutdownNow();
    super.onDestroy();
  }

  private final class RowAdapter extends BaseAdapter {
    private final LayoutInflater inflater;
    private List<ResourceTable.Row> items = Collections.emptyList();

    RowAdapter(LayoutInflater inflater) {
      this.inflater = inflater;
    }

    void set(List<ResourceTable.Row> rows) {
      items = rows;
      notifyDataSetChanged();
    }

    @Override
    public int getCount() {
      return items.size();
    }

    @Override
    public ResourceTable.Row getItem(int position) {
      return items.get(position);
    }

    @Override
    public long getItemId(int position) {
      return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
      ItemResourceRowBinding view =
          convertView == null
              ? ItemResourceRowBinding.inflate(inflater, parent, false)
              : ItemResourceRowBinding.bind(convertView);
      ResourceTable.Row row = getItem(position);
      ResourceEntry shown = row.base() != null ? row.base() : row.get(row.qualifiers().get(0));
      view.resName.setText(row.name());
      view.resValue.setText(shown.value());
      Integer color = row.type().equals("color") ? parseColor(shown.value()) : null;
      if (color != null) {
        view.resSwatch.setBackgroundColor(color);
        view.resSwatch.setVisibility(View.VISIBLE);
      } else {
        view.resSwatch.setVisibility(View.GONE);
      }
      List<String> missing = row.missing(table);
      if (missing.isEmpty()) {
        view.resMissing.setVisibility(View.GONE);
      } else {
        view.resMissing.setText(getString(R.string.resources_missing_in, join(missing)));
        view.resMissing.setVisibility(View.VISIBLE);
      }
      return view.getRoot();
    }
  }

  @Nullable
  private static Integer parseColor(String value) {
    if (!value.startsWith("#")) {
      return null;
    }
    try {
      return Color.parseColor(value);
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  private static String join(List<String> items) {
    StringBuilder out = new StringBuilder();
    for (String item : items) {
      if (out.length() > 0) {
        out.append(", ");
      }
      out.append(item);
    }
    return out.toString();
  }
}
