package org.codirex.asm;

import android.content.ClipData;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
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
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.codirex.asm.domain.layoutdesigner.LayoutEditor;
import org.codirex.asm.domain.layoutdesigner.LayoutNode;
import org.codirex.asm.domain.layoutdesigner.LayoutParser;
import org.codirex.asm.domain.layoutdesigner.WidgetCatalog;

/**
 * The layout designer: a palette of views, a wireframe of the open layout where views are dropped,
 * moved and selected, and the attributes of the selected view. Every change is made on the XML text
 * (so the file stays the source of truth and keeps its formatting), written at once, and the open
 * editor tab reloads it. The app composes it because features must not know each other (ADR-0010).
 */
public final class DesignerFragment extends Fragment implements DesignCanvas.Listener {

  /** What the screen needs from the activity that shows it. */
  interface Host {
    File designerProjectDirectory();

    /** The layout file was written; its editor tab must read it again. */
    void designerChanged(String relativePath);
  }

  private static final String ARG_PATH = "path";
  private static final int ACCENT = 0xFF3DDC84;
  private static final String[] COMMON =
      new String[] {
        "android:id", "android:layout_width", "android:layout_height", "android:text", "android:hint",
        "android:textSize", "android:textColor", "android:background", "android:layout_margin",
        "android:padding", "android:layout_weight", "android:gravity", "android:layout_gravity",
        "android:orientation", "android:visibility", "android:contentDescription", "android:src",
        "android:inputType", "style"
      };

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Deque<String> undo = new ArrayDeque<>();
  private String path;
  private String text = "";
  private LayoutNode root;
  private int[] selectedPath;
  private DesignCanvas canvas;
  private LinearLayout props;
  private Button undoButton;
  private Button deleteButton;

  static DesignerFragment newInstance(String relativePath) {
    DesignerFragment fragment = new DesignerFragment();
    Bundle args = new Bundle();
    args.putString(ARG_PATH, relativePath);
    fragment.setArguments(args);
    return fragment;
  }

  private int dp(float value) {
    return (int) TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
  }

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    Context context = requireContext();
    path = requireArguments().getString(ARG_PATH);
    TypedArray a = context.obtainStyledAttributes(new int[] {android.R.attr.colorBackground});
    int background = a.getColor(0, Color.BLACK);
    a.recycle();

    LinearLayout page = new LinearLayout(context);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setBackgroundColor(background);

    LinearLayout header = new LinearLayout(context);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(16), dp(4), dp(8), dp(4));
    TextView title = new TextView(context);
    title.setText(path.substring(path.lastIndexOf('/') + 1));
    title.setSingleLine(true);
    title.setTextSize(16);
    header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    undoButton = flatButton(context, R.string.designer_undo);
    undoButton.setOnClickListener(v -> undo());
    deleteButton = flatButton(context, R.string.designer_delete);
    deleteButton.setOnClickListener(v -> deleteSelected());
    header.addView(undoButton);
    header.addView(deleteButton);
    page.addView(header);

    HorizontalScrollView paletteScroll = new HorizontalScrollView(context);
    paletteScroll.setHorizontalScrollBarEnabled(false);
    LinearLayout palette = new LinearLayout(context);
    palette.setPadding(dp(8), dp(4), dp(8), dp(4));
    for (WidgetCatalog.Widget widget : WidgetCatalog.all()) {
      palette.addView(chip(context, widget));
    }
    paletteScroll.addView(palette);
    page.addView(paletteScroll);

    TextView hint = new TextView(context);
    hint.setText(R.string.designer_hint);
    hint.setTextSize(12);
    hint.setAlpha(0.7f);
    hint.setPadding(dp(16), dp(2), dp(16), dp(6));
    page.addView(hint);

    ScrollView canvasScroll = new ScrollView(context);
    canvas = new DesignCanvas(context);
    canvas.setListener(this);
    canvasScroll.addView(canvas, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    page.addView(canvasScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

    View line = new View(context);
    line.setBackgroundColor(0x33808080);
    page.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

    ScrollView propsScroll = new ScrollView(context);
    props = new LinearLayout(context);
    props.setOrientation(LinearLayout.VERTICAL);
    props.setPadding(dp(16), dp(8), dp(16), dp(8));
    propsScroll.addView(props);
    page.addView(propsScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190)));
    return page;
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    updateButtons();
    refreshProps();
    final File file = new File(((Host) requireActivity()).designerProjectDirectory(), path);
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
                if (canvas == null) {
                  return;
                }
                if (loaded == null || LayoutParser.parse(loaded) == null) {
                  Toast.makeText(requireContext(), R.string.designer_invalid, Toast.LENGTH_LONG).show();
                  return;
                }
                text = loaded;
                root = LayoutParser.parse(text);
                canvas.setTree(root, null);
                refreshProps();
              });
        });
  }

  private Button flatButton(Context context, int label) {
    Button button = new Button(context, null, android.R.attr.borderlessButtonStyle);
    button.setText(label);
    return button;
  }

  private View chip(Context context, final WidgetCatalog.Widget widget) {
    TextView chip = new TextView(context);
    chip.setText(widget.label());
    chip.setTextSize(13);
    chip.setPadding(dp(12), dp(8), dp(12), dp(8));
    GradientDrawable shape = new GradientDrawable();
    shape.setCornerRadius(dp(16));
    shape.setStroke(dp(1), 0x66808080);
    chip.setBackground(shape);
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    params.setMarginEnd(dp(6));
    chip.setLayoutParams(params);
    chip.setOnLongClickListener(
        v -> {
          v.startDragAndDrop(
              ClipData.newPlainText("widget", widget.label()),
              new View.DragShadowBuilder(v),
              new DesignCanvas.DragPayload(widget, null),
              0);
          return true;
        });
    chip.setOnClickListener(
        v -> Toast.makeText(requireContext(), R.string.designer_chip_hint, Toast.LENGTH_SHORT).show());
    return chip;
  }

  // ---------------------------------------------------------------- canvas gestures

  @Override
  public void onSelected(@Nullable int[] selected) {
    selectedPath = selected;
    refreshProps();
    updateButtons();
  }

  @Override
  public void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index) {
    int[] added = Arrays.copyOf(parentPath, parentPath.length + 1);
    added[parentPath.length] = index;
    apply(LayoutEditor.add(text, parentPath, index, widget), added);
  }

  @Override
  public void onMoveNode(int[] from, int[] parentPath, int index) {
    apply(LayoutEditor.move(text, from, parentPath, index), null);
  }

  // ---------------------------------------------------------------- editing

  /** Takes the result of an edit: shows it, writes it, and remembers the old text for undo. */
  private void apply(@Nullable String updated, @Nullable int[] select) {
    if (updated == null) {
      Toast.makeText(requireContext(), R.string.designer_invalid, Toast.LENGTH_LONG).show();
      return;
    }
    if (updated.equals(text)) {
      return;
    }
    undo.push(text);
    show(updated, select);
  }

  private void show(String updated, @Nullable int[] select) {
    text = updated;
    save();
    root = LayoutParser.parse(text);
    selectedPath = select;
    canvas.setTree(root, select);
    if (root == null || select == null || LayoutParser.find(root, select) == null) {
      selectedPath = null;
    }
    refreshProps();
    updateButtons();
  }

  private void undo() {
    if (!undo.isEmpty()) {
      show(undo.pop(), null);
    }
  }

  private void deleteSelected() {
    if (selectedPath != null && selectedPath.length > 0) {
      apply(LayoutEditor.delete(text, selectedPath), null);
    }
  }

  private void save() {
    final String snapshot = text;
    final File file = new File(((Host) requireActivity()).designerProjectDirectory(), path);
    worker.execute(
        () -> {
          boolean failed = false;
          try {
            Files.write(file.toPath(), snapshot.getBytes(StandardCharsets.UTF_8));
          } catch (IOException e) {
            failed = true;
          }
          final boolean bad = failed;
          handler.post(
              () -> {
                if (canvas == null) {
                  return;
                }
                if (bad) {
                  Toast.makeText(requireContext(), R.string.resources_failed, Toast.LENGTH_LONG).show();
                } else {
                  ((Host) requireActivity()).designerChanged(path);
                }
              });
        });
  }

  private void updateButtons() {
    if (undoButton == null) {
      return;
    }
    undoButton.setEnabled(!undo.isEmpty());
    deleteButton.setEnabled(selectedPath != null && selectedPath.length > 0);
  }

  // ---------------------------------------------------------------- attributes

  private void refreshProps() {
    if (props == null) {
      return;
    }
    props.removeAllViews();
    LayoutNode node = root == null || selectedPath == null ? null : LayoutParser.find(root, selectedPath);
    if (node == null) {
      TextView none = new TextView(requireContext());
      none.setText(R.string.designer_no_selection);
      none.setAlpha(0.7f);
      props.addView(none);
      return;
    }
    TextView head = new TextView(requireContext());
    head.setText(node.simpleName() + (node.id() == null ? "" : "  #" + node.id()));
    head.setTextSize(15);
    head.setTextColor(ACCENT);
    props.addView(head);
    for (LayoutNode.Attr attr : node.attributes()) {
      if (attr.name().startsWith("xmlns")) {
        continue;
      }
      addRow(attr.name(), attr.value());
    }
    Button add = flatButton(requireContext(), R.string.designer_add_attribute);
    add.setOnClickListener(v -> chooseNewAttribute(node));
    props.addView(add);
  }

  private void addRow(final String name, String value) {
    LinearLayout row = new LinearLayout(requireContext());
    row.setOrientation(LinearLayout.VERTICAL);
    row.setPadding(0, dp(6), 0, dp(6));
    TextView n = new TextView(requireContext());
    n.setText(name);
    n.setTextSize(11);
    n.setAlpha(0.7f);
    TextView v = new TextView(requireContext());
    v.setText(value);
    v.setTextSize(14);
    row.addView(n);
    row.addView(v);
    row.setOnClickListener(x -> editAttribute(name));
    props.addView(row);
  }

  private void chooseNewAttribute(LayoutNode node) {
    final List<String> free = new ArrayList<>();
    for (String name : COMMON) {
      if (node.attr(name) == null) {
        free.add(name);
      }
    }
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.designer_add_attribute)
        .setItems(free.toArray(new String[0]), (d, which) -> editAttribute(free.get(which)))
        .show();
  }

  private static String[] choices(String name) {
    switch (name) {
      case "android:layout_width":
      case "android:layout_height":
        return new String[] {"match_parent", "wrap_content"};
      case "android:orientation":
        return new String[] {"vertical", "horizontal"};
      case "android:visibility":
        return new String[] {"visible", "invisible", "gone"};
      default:
        return null;
    }
  }

  private void editAttribute(final String name) {
    final String[] options = choices(name);
    if (options == null) {
      editText(name);
      return;
    }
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
                editText(name);
              }
            })
        .show();
  }

  private void editText(final String name) {
    LayoutNode node = root == null || selectedPath == null ? null : LayoutParser.find(root, selectedPath);
    if (node == null) {
      return;
    }
    final EditText field = new EditText(requireContext());
    String current = node.attr(name);
    field.setText(current == null ? defaultFor(name) : current);
    field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    field.setSelection(field.getText().length());
    AlertDialog.Builder builder =
        new AlertDialog.Builder(requireContext())
            .setTitle(name)
            .setView(field)
            .setNegativeButton(R.string.resources_cancel, null)
            .setPositiveButton(
                R.string.resources_save, (d, which) -> setAttribute(name, field.getText().toString().trim()));
    if (current != null) {
      builder.setNeutralButton(R.string.designer_remove, (d, which) -> setAttribute(name, null));
    }
    builder.show();
  }

  private static String defaultFor(String name) {
    return name.equals("android:id") ? "@+id/" : "";
  }

  private void setAttribute(String name, @Nullable String value) {
    if (selectedPath == null) {
      return;
    }
    apply(LayoutEditor.setAttribute(text, selectedPath, name, value), selectedPath);
  }

  @Override
  public void onDestroyView() {
    handler.removeCallbacksAndMessages(null);
    canvas = null;
    props = null;
    undoButton = null;
    deleteButton = null;
    super.onDestroyView();
  }

  @Override
  public void onDestroy() {
    worker.shutdown();
    super.onDestroy();
  }
}
