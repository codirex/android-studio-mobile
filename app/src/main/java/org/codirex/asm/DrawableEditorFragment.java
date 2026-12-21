package org.codirex.asm;

import org.codirex.asm.domain.common.AtomicFiles;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.codirex.asm.domain.layoutdesigner.DrawableCatalog;
import org.codirex.asm.domain.layoutdesigner.LayoutEditor;
import org.codirex.asm.domain.layoutdesigner.LayoutNode;
import org.codirex.asm.domain.layoutdesigner.LayoutParser;
import org.codirex.asm.domain.layoutdesigner.WidgetCatalog;
import org.codirex.asm.feature.preview.DrawablePictures;
import org.codirex.asm.feature.preview.PreviewResult;
import org.codirex.asm.feature.preview.PreviewSession;

/**
 * The drawable editor (ADR-0041): the drawable is drawn by the platform above, once for each state
 * when it reacts to states, and its elements and attributes are edited below. Every change is made
 * on the XML text, so the file stays the source of truth; it is written at once and the open editor
 * tab reloads it.
 */
public final class DrawableEditorFragment extends Fragment {

  private static final String ARG_PATH = "path";
  private static final int TILE_DP = 96;
  private static final int[] SWATCHES = {
    0xFFF44336, 0xFFE91E63, 0xFF9C27B0, 0xFF673AB7, 0xFF3F51B5, 0xFF2196F3,
    0xFF03A9F4, 0xFF00BCD4, 0xFF009688, 0xFF4CAF50, 0xFF8BC34A, 0xFFCDDC39,
    0xFFFFEB3B, 0xFFFFC107, 0xFFFF9800, 0xFFFF5722, 0xFF795548, 0xFF9E9E9E,
    0xFF607D8B, 0xFF000000, 0xFFFFFFFF, 0x00000000,
  };

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Deque<String> undo = new ArrayDeque<>();
  private final Deque<String> redo = new ArrayDeque<>();
  private final Runnable previewTask = this::requestPreview;
  private String path;
  private String text = "";
  private LayoutNode root;
  private int[] selected = new int[0];
  private int previewSerial;
  private String lastError = "";
  private PreviewSession preview;

  private int surface;
  private int field;
  private int outline;
  private int onSurface;
  private int muted;

  private LinearLayout page;
  private LinearLayout strip;
  private TextView status;
  private LinearLayout treeBody;
  private LinearLayout propsBody;
  private TextView propsTitle;
  private ImageButton undoButton;
  private ImageButton redoButton;
  private ImageButton deleteButton;
  private ImageButton upButton;
  private ImageButton downButton;

  static DrawableEditorFragment newInstance(String relativePath) {
    DrawableEditorFragment fragment = new DrawableEditorFragment();
    Bundle args = new Bundle();
    args.putString(ARG_PATH, relativePath);
    fragment.setArguments(args);
    return fragment;
  }

  private int dp(float value) {
    return (int) TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
  }

  private static int themeColor(Context context, String name, int fallback) {
    int id = context.getResources().getIdentifier(name, "attr", context.getPackageName());
    TypedValue value = new TypedValue();
    if (id == 0 || !context.getTheme().resolveAttribute(id, value, true)) {
      return fallback;
    }
    return value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT
        ? value.data
        : fallback;
  }

  private GradientDrawable rounded(int fill, float radiusDp, boolean stroke) {
    GradientDrawable shape = new GradientDrawable();
    shape.setColor(fill);
    shape.setCornerRadius(dp(radiusDp));
    if (stroke) {
      shape.setStroke(dp(1), outline);
    }
    return shape;
  }

  private ImageButton iconButton(Context context, int icon, int description) {
    ImageButton button = new ImageButton(context);
    button.setImageResource(icon);
    button.setContentDescription(getString(description));
    button.setImageTintList(ColorStateList.valueOf(onSurface));
    TypedValue ripple = new TypedValue();
    context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true);
    button.setBackgroundResource(ripple.resourceId);
    return button;
  }

  // ---------------------------------------------------------------- the screen

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
    Context context = requireContext();
    path = requireArguments().getString(ARG_PATH);
    surface = themeColor(context, "colorSurfaceContainerHigh", 0xFF1C222B);
    field = themeColor(context, "colorSurfaceContainerHighest", 0xFF242B36);
    outline = themeColor(context, "colorOutlineVariant", 0xFF364050);
    onSurface = themeColor(context, "colorOnSurface", 0xFFE6EAF0);
    muted = (onSurface & 0x00FFFFFF) | 0x99000000;
    preview = new PreviewSession(context);

    page = new LinearLayout(context);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setBackgroundColor(themeColor(context, "colorSurface", 0xFF0E1116));

    page.addView(topBar(context), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

    HorizontalScrollView stripScroll = new HorizontalScrollView(context);
    stripScroll.setBackgroundColor(surface);
    strip = new LinearLayout(context);
    strip.setOrientation(LinearLayout.VERTICAL);
    strip.setPadding(dp(12), dp(10), dp(12), dp(6));
    stripScroll.addView(strip, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    page.addView(stripScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    status = new TextView(context);
    status.setTextSize(12);
    status.setTextColor(muted);
    status.setPadding(dp(16), dp(6), dp(16), dp(2));
    status.setVisibility(View.GONE);
    page.addView(status, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    ScrollView scroll = new ScrollView(context);
    LinearLayout body = new LinearLayout(context);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(dp(12), dp(8), dp(12), dp(32));
    body.addView(elementsHeader(context));
    treeBody = new LinearLayout(context);
    treeBody.setOrientation(LinearLayout.VERTICAL);
    body.addView(treeBody);
    propsTitle = sectionHeader(context, getString(R.string.drawable_attributes));
    body.addView(propsTitle);
    propsBody = new LinearLayout(context);
    propsBody.setOrientation(LinearLayout.VERTICAL);
    body.addView(propsBody);
    scroll.addView(body, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
    return page;
  }

  private View topBar(Context context) {
    LinearLayout bar = new LinearLayout(context);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(4), 0, dp(4), 0);
    bar.setBackgroundColor(surface);
    bar.setElevation(dp(2));
    ImageButton back = iconButton(context, R.drawable.ic_designer_back, R.string.designer_back);
    back.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
    bar.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
    TextView title = new TextView(context);
    title.setText(path.substring(path.lastIndexOf('/') + 1));
    title.setTextSize(14);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setTextColor(onSurface);
    title.setSingleLine(true);
    bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    undoButton = iconButton(context, R.drawable.ic_designer_undo, R.string.designer_undo);
    undoButton.setOnClickListener(v -> undo());
    redoButton = iconButton(context, R.drawable.ic_designer_redo, R.string.designer_redo);
    redoButton.setOnClickListener(v -> redo());
    deleteButton = iconButton(context, R.drawable.ic_designer_delete, R.string.designer_delete);
    deleteButton.setOnClickListener(v -> deleteSelected());
    bar.addView(undoButton, new LinearLayout.LayoutParams(dp(44), dp(44)));
    bar.addView(redoButton, new LinearLayout.LayoutParams(dp(44), dp(44)));
    bar.addView(deleteButton, new LinearLayout.LayoutParams(dp(44), dp(44)));
    return bar;
  }

  private TextView sectionHeader(Context context, String label) {
    TextView header = new TextView(context);
    header.setText(label);
    header.setTextSize(12);
    header.setTypeface(Typeface.DEFAULT_BOLD);
    header.setTextColor(muted);
    header.setPadding(dp(4), dp(12), dp(4), dp(6));
    return header;
  }

  /** The heading of the elements, with the buttons that add and move them. */
  private View elementsHeader(Context context) {
    LinearLayout row = new LinearLayout(context);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.addView(
        sectionHeader(context, getString(R.string.drawable_elements)),
        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    ImageButton add = iconButton(context, R.drawable.ic_designer_add, R.string.drawable_add_element);
    add.setOnClickListener(v -> chooseElement());
    upButton = iconButton(context, R.drawable.ic_designer_up, R.string.drawable_move_up);
    upButton.setOnClickListener(v -> move(-1));
    downButton = iconButton(context, R.drawable.ic_designer_down, R.string.drawable_move_down);
    downButton.setOnClickListener(v -> move(1));
    row.addView(upButton, new LinearLayout.LayoutParams(dp(40), dp(40)));
    row.addView(downButton, new LinearLayout.LayoutParams(dp(40), dp(40)));
    row.addView(add, new LinearLayout.LayoutParams(dp(40), dp(40)));
    return row;
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    updateButtons();
    final File file = file();
    worker.execute(
        () -> {
          String read;
          try {
            read = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
          } catch (IOException e) {
            read = null;
          }
          final String loaded = read;
          handler.post(
              () -> {
                if (page == null) {
                  return;
                }
                if (loaded == null || LayoutParser.parse(loaded) == null) {
                  Toast.makeText(requireContext(), R.string.designer_invalid, Toast.LENGTH_LONG).show();
                  return;
                }
                text = loaded;
                root = LayoutParser.parse(text);
                selected = new int[0];
                refreshAll();
                schedulePreview();
              });
        });
  }

  private File file() {
    return new File(((DesignerFragment.Host) requireActivity()).designerProjectDirectory(), path);
  }

  // ---------------------------------------------------------------- preview

  private void schedulePreview() {
    handler.removeCallbacks(previewTask);
    handler.postDelayed(previewTask, 350);
  }

  private void requestPreview() {
    if (page == null || root == null) {
      return;
    }
    final int serial = ++previewSerial;
    final File file = file();
    preview.renderDrawables(
        Collections.singletonList(file),
        file,
        text,
        TILE_DP,
        true,
        pictures -> {
          if (page == null || serial != previewSerial) {
            return;
          }
          showPictures(pictures);
        });
  }

  private void showPictures(DrawablePictures pictures) {
    String message = null;
    if (pictures.failure == PreviewResult.Failure.NEEDS_BUILD) {
      message = getString(R.string.designer_needs_build);
    } else if (pictures.failure == PreviewResult.Failure.FAILED) {
      message = getString(R.string.designer_preview_failed, abbreviate(pictures.message));
    } else if (pictures.items.isEmpty()) {
      message = getString(R.string.designer_preview_failed, "");
    } else if (pictures.items.get(0).bitmap == null) {
      message = getString(R.string.designer_preview_failed, abbreviate(pictures.items.get(0).error));
    }
    if (message != null) {
      status.setText(message);
      status.setVisibility(View.VISIBLE);
      if (!message.equals(lastError)) {
        lastError = message;
      }
      return;
    }
    lastError = "";
    status.setVisibility(View.GONE);
    DrawablePictures.Item item = pictures.items.get(0);
    strip.removeAllViews();
    Context context = requireContext();
    int tiles = Math.max(1, item.tiles);
    ImageView image = new ImageView(context);
    image.setScaleType(ImageView.ScaleType.FIT_XY);
    image.setImageBitmap(item.bitmap);
    strip.addView(image, new LinearLayout.LayoutParams(dp(TILE_DP) * tiles, dp(TILE_DP)));
    if (tiles > 1) {
      LinearLayout names = new LinearLayout(context);
      int[] labels = {
        R.string.drawable_state_default, R.string.drawable_state_pressed, R.string.drawable_state_focused,
        R.string.drawable_state_selected, R.string.drawable_state_checked, R.string.drawable_state_disabled
      };
      for (int i = 0; i < tiles && i < labels.length; i++) {
        TextView name = new TextView(context);
        name.setText(labels[i]);
        name.setTextSize(11);
        name.setTextColor(muted);
        name.setGravity(Gravity.CENTER);
        names.addView(name, new LinearLayout.LayoutParams(dp(TILE_DP), ViewGroup.LayoutParams.WRAP_CONTENT));
      }
      strip.addView(names);
    }
  }

  private static String abbreviate(String message) {
    return message.length() > 200 ? message.substring(0, 200) + "…" : message;
  }

  // ---------------------------------------------------------------- editing

  private void apply(@Nullable String updated, @Nullable int[] select) {
    if (updated == null) {
      Toast.makeText(requireContext(), R.string.designer_invalid, Toast.LENGTH_LONG).show();
      return;
    }
    if (updated.equals(text)) {
      return;
    }
    undo.push(text);
    redo.clear();
    show(updated, select);
  }

  private void show(String updated, @Nullable int[] select) {
    text = updated;
    save();
    root = LayoutParser.parse(text);
    selected = root != null && select != null && LayoutParser.find(root, select) != null ? select : new int[0];
    refreshAll();
    schedulePreview();
  }

  private void undo() {
    if (!undo.isEmpty()) {
      redo.push(text);
      show(undo.pop(), null);
    }
  }

  private void redo() {
    if (!redo.isEmpty()) {
      undo.push(text);
      show(redo.pop(), null);
    }
  }

  private void deleteSelected() {
    if (selected.length > 0) {
      int[] parent = Arrays.copyOf(selected, selected.length - 1);
      apply(LayoutEditor.delete(text, selected), parent);
    }
  }

  private void move(int by) {
    if (selected.length == 0) {
      return;
    }
    int[] parent = Arrays.copyOf(selected, selected.length - 1);
    int index = selected[selected.length - 1];
    int target = by < 0 ? index - 1 : index + 2;
    if (target < 0) {
      return;
    }
    int[] moved = Arrays.copyOf(selected, selected.length);
    moved[moved.length - 1] = Math.max(0, index + by);
    apply(LayoutEditor.move(text, selected, parent, target), moved);
  }

  private void save() {
    final String snapshot = text;
    final File file = file();
    worker.execute(
        () -> {
          boolean failed = false;
          try {
            AtomicFiles.write(file, snapshot);
          } catch (IOException e) {
            failed = true;
          }
          final boolean bad = failed;
          handler.post(
              () -> {
                if (page == null) {
                  return;
                }
                if (bad) {
                  Toast.makeText(requireContext(), R.string.resources_failed, Toast.LENGTH_LONG).show();
                } else {
                  ((DesignerFragment.Host) requireActivity()).designerChanged(path);
                }
              });
        });
  }

  private void chooseElement() {
    LayoutNode node = selectedNode();
    if (node == null) {
      return;
    }
    final List<WidgetCatalog.Widget> options = DrawableCatalog.childrenFor(node.tag());
    if (options.isEmpty()) {
      return;
    }
    String[] labels = new String[options.size()];
    for (int i = 0; i < labels.length; i++) {
      labels[i] = options.get(i).label();
    }
    final int[] parent = selected;
    final int index = node.children().size();
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.drawable_add_element)
        .setItems(
            labels,
            (d, which) -> {
              int[] child = Arrays.copyOf(parent, parent.length + 1);
              child[parent.length] = index;
              apply(LayoutEditor.addPlain(text, parent, index, options.get(which)), child);
            })
        .show();
  }

  // ---------------------------------------------------------------- tree and attributes

  private LayoutNode selectedNode() {
    return root == null ? null : LayoutParser.find(root, selected);
  }

  private void updateButtons() {
    if (undoButton != null) {
      undoButton.setEnabled(!undo.isEmpty());
      undoButton.setAlpha(undo.isEmpty() ? 0.35f : 1f);
      redoButton.setEnabled(!redo.isEmpty());
      redoButton.setAlpha(redo.isEmpty() ? 0.35f : 1f);
      boolean child = selected.length > 0;
      deleteButton.setEnabled(child);
      deleteButton.setAlpha(child ? 1f : 0.35f);
      if (upButton != null) {
        upButton.setEnabled(child);
        upButton.setAlpha(child ? 1f : 0.35f);
        downButton.setEnabled(child);
        downButton.setAlpha(child ? 1f : 0.35f);
      }
    }
  }

  private void refreshAll() {
    updateButtons();
    treeBody.removeAllViews();
    if (root != null) {
      addTreeRows(root, 0);
    }
    refreshProps();
  }

  private void addTreeRows(final LayoutNode node, int depth) {
    Context context = requireContext();
    final int[] nodePath = node.path();
    boolean isSelected = Arrays.equals(nodePath, selected);
    TextView row = new TextView(context);
    String summary = "";
    for (String name : new String[] {"android:color", "android:drawable", "android:shape", "android:radius", "android:fillColor"}) {
      String value = node.attr(name);
      if (value != null) {
        summary = "  " + value;
        break;
      }
    }
    row.setText(node.tag() + summary);
    row.setTextSize(13);
    row.setSingleLine(true);
    row.setTypeface(isSelected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    row.setTextColor(onSurface);
    row.setPadding(dp(12 + depth * 16), dp(9), dp(12), dp(9));
    row.setBackground(rounded(isSelected ? ((0xFF3DDC84 & 0x00FFFFFF) | 0x33000000) : field, 8, isSelected));
    row.setOnClickListener(
        v -> {
          selected = nodePath;
          refreshAll();
        });
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    params.bottomMargin = dp(4);
    treeBody.addView(row, params);
    for (LayoutNode child : node.children()) {
      addTreeRows(child, depth + 1);
    }
  }

  private void refreshProps() {
    propsBody.removeAllViews();
    LayoutNode node = selectedNode();
    if (node == null) {
      return;
    }
    for (LayoutNode.Attr attr : node.attributes()) {
      if (!attr.name().startsWith("xmlns")) {
        addRow(attr.name(), attr.value());
      }
    }
    Context context = requireContext();
    TextView add = new TextView(context);
    add.setText("+  " + getString(R.string.designer_add_attribute));
    add.setTextSize(13);
    add.setTextColor(0xFF3DDC84);
    add.setPadding(dp(12), dp(10), dp(12), dp(10));
    add.setOnClickListener(v -> chooseAttribute(node));
    propsBody.addView(add);
  }

  private void addRow(final String name, final String value) {
    Context context = requireContext();
    LinearLayout row = new LinearLayout(context);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(dp(12), dp(8), dp(12), dp(8));
    row.setBackground(rounded(field, 10, false));
    LinearLayout texts = new LinearLayout(context);
    texts.setOrientation(LinearLayout.VERTICAL);
    TextView n = new TextView(context);
    n.setText(name);
    n.setTextSize(11);
    n.setTextColor(muted);
    TextView v = new TextView(context);
    v.setText(value);
    v.setTextSize(13);
    v.setTypeface(Typeface.MONOSPACE);
    v.setTextColor(onSurface);
    texts.addView(n);
    texts.addView(v);
    row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    Integer color = DrawableCatalog.parseColor(value);
    if (color != null) {
      View swatch = new View(context);
      swatch.setBackground(rounded(color, 6, true));
      row.addView(swatch, new LinearLayout.LayoutParams(dp(28), dp(28)));
    }
    row.setOnClickListener(x -> editAttribute(name));
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    params.bottomMargin = dp(6);
    propsBody.addView(row, params);
  }

  private void chooseAttribute(LayoutNode node) {
    final List<String> free = new ArrayList<>();
    for (String name : DrawableCatalog.attributesFor(node.tag())) {
      if (node.attr(name) == null) {
        free.add(name);
      }
    }
    free.add(getString(R.string.designer_custom));
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.designer_add_attribute)
        .setItems(
            free.toArray(new String[0]),
            (d, which) -> {
              if (which < free.size() - 1) {
                editAttribute(free.get(which));
              } else {
                editNewName();
              }
            })
        .show();
  }

  private void editNewName() {
    final EditText input = new EditText(requireContext());
    input.setHint("android:name");
    input.setSingleLine(true);
    input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    new AlertDialog.Builder(requireContext())
        .setView(input)
        .setNegativeButton(R.string.resources_cancel, null)
        .setPositiveButton(
            R.string.resources_save,
            (d, which) -> {
              String name = input.getText().toString().trim();
              if (!name.isEmpty()) {
                editAttribute(name);
              }
            })
        .show();
  }

  private void editAttribute(final String name) {
    LayoutNode node = selectedNode();
    if (node == null) {
      return;
    }
    final String[] options = DrawableCatalog.choices(node.tag(), name);
    if (options != null) {
      final String[] items = Arrays.copyOf(options, options.length + 1);
      items[options.length] = getString(R.string.designer_custom);
      new AlertDialog.Builder(requireContext())
          .setTitle(name)
          .setItems(
              items,
              (d, which) -> {
                if (which < options.length) {
                  setAttribute(name, options[which]);
                } else {
                  editText(name, false);
                }
              })
          .show();
    } else {
      editText(name, DrawableCatalog.isColor(name));
    }
  }

  private void editText(final String name, boolean color) {
    LayoutNode node = selectedNode();
    if (node == null) {
      return;
    }
    Context context = requireContext();
    final EditText input = new EditText(context);
    String current = node.attr(name);
    input.setText(current == null ? "" : current);
    input.setSingleLine(true);
    input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    input.setSelection(input.getText().length());
    LinearLayout box = new LinearLayout(context);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(20), dp(8), dp(20), 0);
    box.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    if (color) {
      final View swatchPreview = new View(context);
      swatchPreview.setBackground(rounded(0x00000000, 8, true));
      LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(28));
      previewParams.topMargin = dp(8);
      box.addView(swatchPreview, previewParams);
      input.addTextChangedListener(
          new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
              Integer parsed = DrawableCatalog.parseColor(s.toString().trim());
              swatchPreview.setBackground(rounded(parsed == null ? 0x00000000 : parsed, 8, true));
            }
          });
      Integer initial = DrawableCatalog.parseColor(input.getText().toString().trim());
      swatchPreview.setBackground(rounded(initial == null ? 0x00000000 : initial, 8, true));
      LinearLayout row = null;
      for (int i = 0; i < SWATCHES.length; i++) {
        if (i % 6 == 0) {
          row = new LinearLayout(context);
          LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
          rowParams.topMargin = dp(8);
          box.addView(row, rowParams);
        }
        final int value = SWATCHES[i];
        View swatch = new View(context);
        swatch.setBackground(rounded(value, 6, true));
        swatch.setOnClickListener(
            v -> {
              input.setText(DrawableCatalog.formatColor(value));
              input.setSelection(input.getText().length());
            });
        LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(0, dp(36), 1);
        swatchParams.setMarginEnd(dp(6));
        row.addView(swatch, swatchParams);
      }
    }
    AlertDialog.Builder builder =
        new AlertDialog.Builder(context)
            .setTitle(name)
            .setView(box)
            .setNegativeButton(R.string.resources_cancel, null)
            .setPositiveButton(
                R.string.resources_save,
                (d, which) -> {
                  String value = input.getText().toString().trim();
                  Integer parsed = DrawableCatalog.parseColor(value);
                  setAttribute(name, parsed != null ? DrawableCatalog.formatColor(parsed) : value);
                });
    if (current != null) {
      builder.setNeutralButton(R.string.designer_remove, (d, which) -> setAttribute(name, null));
    }
    builder.show();
  }

  private void setAttribute(String name, @Nullable String value) {
    apply(LayoutEditor.setAttribute(text, selected, name, value), selected);
  }

  @Override
  public void onDestroyView() {
    handler.removeCallbacksAndMessages(null);
    page = null;
    strip = null;
    status = null;
    treeBody = null;
    propsBody = null;
    propsTitle = null;
    undoButton = null;
    redoButton = null;
    deleteButton = null;
    upButton = null;
    downButton = null;
    super.onDestroyView();
  }

  @Override
  public void onDestroy() {
    worker.shutdown();
    if (preview != null) {
      preview.close();
    }
    super.onDestroy();
  }
}
