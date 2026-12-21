package org.codirex.asm;

import org.codirex.asm.domain.common.AtomicFiles;
import android.content.ClipData;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.DragEvent;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.codirex.asm.domain.layoutdesigner.ConstraintActions;
import org.codirex.asm.domain.layoutdesigner.Constraints;
import org.codirex.asm.domain.layoutdesigner.CustomWidgets;
import org.codirex.asm.domain.layoutdesigner.DropPoint;
import org.codirex.asm.domain.layoutdesigner.Guidelines;
import org.codirex.asm.domain.layoutdesigner.LayoutEditor;
import org.codirex.asm.domain.layoutdesigner.LayoutNode;
import org.codirex.asm.domain.layoutdesigner.LayoutParser;
import org.codirex.asm.domain.layoutdesigner.RenderOrder;
import org.codirex.asm.domain.layoutdesigner.WidgetCatalog;
import org.codirex.asm.domain.xmlassist.LibraryIndex;
import org.codirex.asm.feature.preview.PreviewResult;
import org.codirex.asm.feature.preview.PreviewSession;

/**
 * The layout designer (ADR-0040): the layout fills the screen, and three sheets slide over it: the
 * views to drag in (left), the attributes of the selected view (right) and the hierarchy with the
 * layout files (bottom). Every change is made on the XML text, so the file stays the source of truth
 * and keeps its formatting; it is written at once and the open editor tab reloads it. The app
 * composes it because features must not know each other (ADR-0010).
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
  private static final int LEFT = 0;
  private static final int RIGHT = 1;
  private static final int BOTTOM = 2;
  private static final String ALL = "";
  private static final String[] GROUPS = {
    "Layouts", "Text", "Buttons", "Widgets", "Containers", "Material", CustomWidgets.PROJECT, CustomWidgets.LIBRARIES
  };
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
  private final Deque<String> redo = new ArrayDeque<>();
  private final List<WidgetCatalog.Widget> custom = new ArrayList<>();
  private final View[] sheets = new View[3];
  private final View[] edges = new View[3];
  private final boolean[] open = new boolean[3];
  private String path;
  private String text = "";
  private LayoutNode root;
  private int[] selectedPath;
  private String category = ALL;
  private String query = "";
  private boolean showFiles;
  private boolean librariesLoaded;
  private boolean dragging;
  private boolean realMode = true;
  private int previewSerial;
  private String lastPreviewError = "";
  private PreviewSession preview;
  private TextView modeToggle;
  private boolean previewNight;
  private String previewTheme;
  private float previewRatio = 1.9f;
  private int previewDevice;
  private boolean previewLandscape;
  private boolean previewRtl;
  private final Runnable previewTask = this::requestPreview;

  private int surface;
  private int field;
  private int outline;
  private int onSurface;
  private int muted;

  private FrameLayout page;
  private DesignCanvas canvas;
  private TextView subtitle;
  private ImageButton undoButton;
  private ImageButton redoButton;
  private ImageButton deleteButton;
  private LinearLayout chips;
  private LinearLayout viewsBody;
  private LinearLayout propsBody;
  private TextView propsTitle;
  private LinearLayout treeBody;
  private TextView treeTabHierarchy;
  private TextView treeTabFiles;
  private TextView treeHandle;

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

  /** A color of the app theme looked up by attribute name, or {@code fallback}. */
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

  private boolean wide() {
    return getResources().getConfiguration().screenWidthDp >= 600;
  }

  // ---------------------------------------------------------------- building the screen

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    Context context = requireContext();
    path = requireArguments().getString(ARG_PATH);
    Arrays.fill(open, false);
    surface = themeColor(context, "colorSurfaceContainerHigh", 0xFF1C222B);
    field = themeColor(context, "colorSurfaceContainerHighest", 0xFF242B36);
    outline = themeColor(context, "colorOutlineVariant", 0xFF364050);
    onSurface = themeColor(context, "colorOnSurface", 0xFFE6EAF0);
    muted = (onSurface & 0x00FFFFFF) | 0x99000000;

    preview = new PreviewSession(context);
    page = new FrameLayout(context);
    page.setBackgroundColor(themeColor(context, "colorSurface", 0xFF0E1116));

    ScrollView canvasScroll = new ScrollView(context);
    canvasScroll.setFillViewport(true);
    canvas = new DesignCanvas(context);
    canvas.setListener(this);
    canvasScroll.addView(canvas, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    FrameLayout.LayoutParams scrollParams =
        new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    scrollParams.topMargin = dp(48);
    page.addView(canvasScroll, scrollParams);

    page.addView(topBar(context), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
    buildEdges(context);
    buildViewsSheet(context);
    buildAttributesSheet(context);
    buildTreeSheet(context);

    // The sheet that was open while a drag began fades back when the drag ends.
    page.setOnDragListener(
        (v, event) -> {
          if (event.getAction() == DragEvent.ACTION_DRAG_STARTED) {
            return true;
          }
          if (event.getAction() == DragEvent.ACTION_DRAG_ENDED) {
            endDrag();
          }
          return false;
        });
    return page;
  }

  private View topBar(Context context) {
    LinearLayout bar = new LinearLayout(context);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(4), 0, dp(4), 0);
    bar.setBackgroundColor((surface & 0x00FFFFFF) | 0xF2000000);
    bar.setElevation(dp(2));
    ImageButton back = iconButton(context, R.drawable.ic_designer_back, R.string.designer_back);
    back.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
    bar.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));

    LinearLayout titles = new LinearLayout(context);
    titles.setOrientation(LinearLayout.VERTICAL);
    TextView title = new TextView(context);
    title.setText(path.substring(path.lastIndexOf('/') + 1));
    title.setTextSize(14);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setTextColor(onSurface);
    title.setSingleLine(true);
    subtitle = new TextView(context);
    subtitle.setTextSize(11);
    subtitle.setTextColor(muted);
    subtitle.setSingleLine(true);
    titles.addView(title);
    titles.addView(subtitle);
    bar.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

    modeToggle = new TextView(context);
    modeToggle.setTextSize(12);
    modeToggle.setTypeface(Typeface.DEFAULT_BOLD);
    modeToggle.setTextColor(onSurface);
    modeToggle.setGravity(Gravity.CENTER);
    modeToggle.setPadding(dp(12), 0, dp(12), 0);
    modeToggle.setBackground(rounded(field, 14, true));
    modeToggle.setOnClickListener(
        v -> {
          realMode = !realMode;
          updateModeToggle();
          requestPreview();
        });
    updateModeToggle();
    LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
    toggleParams.setMarginEnd(dp(6));
    bar.addView(modeToggle, toggleParams);

    TextView nightToggle = new TextView(context);
    nightToggle.setTextSize(12);
    nightToggle.setTypeface(Typeface.DEFAULT_BOLD);
    nightToggle.setTextColor(onSurface);
    nightToggle.setGravity(Gravity.CENTER);
    nightToggle.setPadding(dp(10), 0, dp(10), 0);
    nightToggle.setBackground(rounded(field, 14, true));
    nightToggle.setText(R.string.designer_night);
    nightToggle.setAlpha(previewNight ? 1f : 0.55f);
    nightToggle.setOnClickListener(
        v -> {
          previewNight = !previewNight;
          nightToggle.setAlpha(previewNight ? 1f : 0.55f);
          requestPreview();
        });
    LinearLayout.LayoutParams nightParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
    nightParams.setMarginEnd(dp(6));
    bar.addView(nightToggle, nightParams);

    TextView themeToggle = new TextView(context);
    themeToggle.setTextSize(12);
    themeToggle.setTypeface(Typeface.DEFAULT_BOLD);
    themeToggle.setTextColor(onSurface);
    themeToggle.setGravity(Gravity.CENTER);
    themeToggle.setPadding(dp(10), 0, dp(10), 0);
    themeToggle.setBackground(rounded(field, 14, true));
    themeToggle.setText(R.string.designer_theme);
    themeToggle.setOnClickListener(v -> chooseTheme());
    LinearLayout.LayoutParams themeParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
    themeParams.setMarginEnd(dp(6));
    bar.addView(themeToggle, themeParams);

    TextView screenToggle = new TextView(context);
    screenToggle.setTextSize(12);
    screenToggle.setTypeface(Typeface.DEFAULT_BOLD);
    screenToggle.setTextColor(onSurface);
    screenToggle.setGravity(Gravity.CENTER);
    screenToggle.setPadding(dp(10), 0, dp(10), 0);
    screenToggle.setBackground(rounded(field, 14, true));
    screenToggle.setText(R.string.designer_screen);
    screenToggle.setOnClickListener(v -> chooseScreen());
    LinearLayout.LayoutParams screenParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(28));
    screenParams.setMarginEnd(dp(6));
    bar.addView(screenToggle, screenParams);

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

  /** Width and height in dp of the devices the preview can be drawn on; 0 fits the canvas. */
  private static final int[][] DEVICES = {{0, 0}, {320, 568}, {360, 800}, {412, 915}, {600, 960}, {800, 1280}};

  private static final int[] DEVICE_NAMES = {
    R.string.designer_screen_fit,
    R.string.designer_screen_small_phone,
    R.string.designer_screen_normal_phone,
    R.string.designer_screen_large_phone,
    R.string.designer_screen_tablet7,
    R.string.designer_screen_tablet10
  };

  /** Lets the person pick the device, its orientation and its language direction for the preview. */
  private void chooseScreen() {
    final String[] items = new String[DEVICES.length + 2];
    for (int i = 0; i < DEVICES.length; i++) {
      items[i] = (previewDevice == i ? "✓ " : "") + getString(DEVICE_NAMES[i]);
    }
    items[DEVICES.length] = (previewLandscape ? "✓ " : "") + getString(R.string.designer_screen_landscape);
    items[DEVICES.length + 1] = (previewRtl ? "✓ " : "") + getString(R.string.designer_screen_rtl);
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.designer_screen)
        .setItems(
            items,
            (d, which) -> {
              if (which < DEVICES.length) {
                previewDevice = which;
              } else if (which == DEVICES.length) {
                previewLandscape = !previewLandscape;
              } else {
                previewRtl = !previewRtl;
              }
              requestPreview();
            })
        .show();
  }

  /** Lets the person pick one of the themes the project's values files declare, or the manifest's. */
  private void chooseTheme() {
    File project = ((Host) requireActivity()).designerProjectDirectory();
    final List<String> names = new ArrayList<>();
    collectThemes(project, 0, names);
    Collections.sort(names);
    final String[] items = new String[names.size() + 1];
    items[0] = getString(R.string.designer_theme_manifest);
    for (int i = 0; i < names.size(); i++) {
      items[i + 1] = names.get(i);
    }
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.designer_theme)
        .setItems(
            items,
            (d, which) -> {
              previewTheme = which == 0 ? null : names.get(which - 1);
              requestPreview();
            })
        .show();
  }

  private static void collectThemes(File dir, int depth, List<String> out) {
    File[] children = dir.listFiles();
    if (children == null || depth > 9 || out.size() > 300) {
      return;
    }
    for (File child : children) {
      String name = child.getName();
      if (child.isDirectory()) {
        if (!name.equals("build") && !name.startsWith(".")) {
          collectThemes(child, depth + 1, out);
        }
      } else if (name.endsWith(".xml")
          && child.getParentFile() != null
          && child.getParentFile().getName().startsWith("values")) {
        try {
          String text = new String(Files.readAllBytes(child.toPath()), StandardCharsets.UTF_8);
          java.util.regex.Matcher m =
              java.util.regex.Pattern.compile("<style\\s+name=\"([^\"]+)\"")
                  .matcher(text);
          while (m.find()) {
            String style = m.group(1);
            if (style.contains("Theme") && !out.contains(style)) {
              out.add(style);
            }
          }
        } catch (IOException e) {
          // An unreadable values file offers no themes.
        }
      }
    }
  }

  private void updateModeToggle() {
    modeToggle.setText(realMode ? R.string.designer_design : R.string.designer_blueprint);
  }

  // ---------------------------------------------------------------- real preview (ADR-0040)

  private void schedulePreview() {
    handler.removeCallbacks(previewTask);
    handler.postDelayed(previewTask, 350);
  }

  private void requestPreview() {
    if (page == null) {
      return;
    }
    if (!realMode || root == null) {
      previewSerial++;
      canvas.setRender(null, null);
      return;
    }
    final int serial = ++previewSerial;
    final String snapshot = text;
    int[] device = DEVICES[previewDevice];
    int fitWidth = canvas.renderWidthDp();
    int w = device[0] > 0 ? device[0] : fitWidth;
    int h = device[0] > 0 ? device[1] : Math.round(fitWidth * previewRatio);
    final int widthDp = previewLandscape ? h : w;
    final int heightDp = previewLandscape ? w : h;
    File file = new File(((Host) requireActivity()).designerProjectDirectory(), path);
    preview.render(
        file,
        snapshot,
        widthDp,
        heightDp,
        previewTheme,
        previewNight,
        previewRtl,
        result -> {
          if (page == null || serial != previewSerial) {
            return;
          }
          showPreview(snapshot, result);
        });
  }

  private void showPreview(String snapshot, PreviewResult result) {
    if (!result.ok()) {
      canvas.setRender(null, null);
      String message =
          result.failure == PreviewResult.Failure.NEEDS_BUILD
              ? getString(R.string.designer_needs_build)
              : getString(R.string.designer_preview_failed, abbreviate(result.message));
      if (!message.equals(lastPreviewError)) {
        lastPreviewError = message;
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
      }
      return;
    }
    lastPreviewError = "";
    List<LayoutNode> nodes = RenderOrder.nodes(LayoutParser.parse(snapshot));
    Map<String, RectF> rects = new HashMap<>();
    for (int i = 0; i < result.orders.length && i * 4 + 3 < result.rects.length; i++) {
      int order = result.orders[i];
      if (order >= 0 && order < nodes.size()) {
        rects.put(
            Arrays.toString(nodes.get(order).path()),
            new RectF(result.rects[i * 4], result.rects[i * 4 + 1], result.rects[i * 4 + 2], result.rects[i * 4 + 3]));
      }
    }
    canvas.setRender(result.bitmap, rects);
  }

  private static String abbreviate(String message) {
    return message.length() > 160 ? message.substring(0, 160) + "…" : message;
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

  private GradientDrawable rounded(int fill, float radiusDp, boolean stroke) {
    GradientDrawable shape = new GradientDrawable();
    shape.setColor(fill);
    shape.setCornerRadius(dp(radiusDp));
    if (stroke) {
      shape.setStroke(dp(1), outline);
    }
    return shape;
  }

  private void buildEdges(Context context) {
    int[] icons = {R.drawable.ic_designer_views, R.drawable.ic_designer_tune};
    int[] labels = {R.string.designer_open_views, R.string.designer_open_attributes};
    for (int side = 0; side < 2; side++) {
      final int which = side;
      ImageButton tab = new ImageButton(context);
      tab.setImageResource(icons[side]);
      tab.setContentDescription(getString(labels[side]));
      tab.setImageTintList(ColorStateList.valueOf(side == RIGHT ? ACCENT : onSurface));
      float r = 14;
      GradientDrawable shape = new GradientDrawable();
      shape.setColor(surface);
      shape.setStroke(dp(1), outline);
      shape.setCornerRadii(
          side == LEFT
              ? new float[] {0, 0, dp(r), dp(r), dp(r), dp(r), 0, 0}
              : new float[] {dp(r), dp(r), 0, 0, 0, 0, dp(r), dp(r)});
      tab.setBackground(shape);
      tab.setOnClickListener(v -> toggle(which));
      FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(dp(28), dp(96));
      params.gravity = (side == LEFT ? Gravity.START : Gravity.END) | Gravity.CENTER_VERTICAL;
      page.addView(tab, params);
      edges[side] = tab;
    }
    LinearLayout handle = new LinearLayout(context);
    handle.setGravity(Gravity.CENTER);
    handle.setBackground(rounded(surface, 22, true));
    handle.setContentDescription(getString(R.string.designer_open_hierarchy));
    handle.setOnClickListener(v -> toggle(BOTTOM));
    ImageButton up = new ImageButton(context);
    up.setImageResource(R.drawable.ic_designer_up);
    up.setImageTintList(ColorStateList.valueOf(onSurface));
    up.setBackground(null);
    up.setClickable(false);
    handle.addView(up, new LinearLayout.LayoutParams(dp(24), dp(24)));
    treeHandle = new TextView(context);
    treeHandle.setTextSize(12);
    treeHandle.setTypeface(Typeface.DEFAULT_BOLD);
    treeHandle.setTextColor(onSurface);
    treeHandle.setPadding(dp(4), 0, dp(8), 0);
    handle.addView(treeHandle);
    FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
    params.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
    params.bottomMargin = dp(8);
    page.addView(handle, params);
    edges[BOTTOM] = handle;
  }

  private LinearLayout sheetShell(Context context, float topRadius, float bottomRadius) {
    LinearLayout sheet = new LinearLayout(context);
    sheet.setOrientation(LinearLayout.VERTICAL);
    GradientDrawable shape = new GradientDrawable();
    shape.setColor(surface);
    shape.setStroke(dp(1), outline);
    shape.setCornerRadii(
        new float[] {
          dp(topRadius), dp(topRadius), dp(topRadius), dp(topRadius),
          dp(bottomRadius), dp(bottomRadius), dp(bottomRadius), dp(bottomRadius)
        });
    sheet.setBackground(shape);
    sheet.setElevation(dp(12));
    sheet.setClickable(true);
    sheet.setVisibility(View.GONE);
    return sheet;
  }

  private LinearLayout sheetHeader(Context context, int title, final int which) {
    LinearLayout header = new LinearLayout(context);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(16), dp(4), dp(4), 0);
    TextView label = new TextView(context);
    label.setText(title);
    label.setTextSize(15);
    label.setTypeface(Typeface.DEFAULT_BOLD);
    label.setTextColor(onSurface);
    header.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    ImageButton close = iconButton(context, R.drawable.ic_designer_close, R.string.designer_close);
    close.setOnClickListener(v -> hide(which));
    header.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));
    return header;
  }

  private int sheetWidth(float dpWidth) {
    int screen = getResources().getDisplayMetrics().widthPixels;
    return Math.min(dp(dpWidth), (int) (screen * 0.82f));
  }

  private void buildViewsSheet(Context context) {
    LinearLayout sheet = sheetShell(context, 16, 16);
    sheet.addView(sheetHeader(context, R.string.designer_views, LEFT));

    EditText search = new EditText(context);
    search.setHint(R.string.designer_search);
    search.setSingleLine(true);
    search.setTextSize(13);
    search.setTextColor(onSurface);
    search.setHintTextColor(muted);
    search.setBackground(rounded(field, 10, false));
    search.setPadding(dp(14), 0, dp(14), 0);
    search.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {}

          @Override
          public void afterTextChanged(Editable s) {
            query = s.toString().trim();
            rebuildViews();
          }
        });
    LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
    searchParams.setMargins(dp(12), dp(4), dp(12), dp(4));
    sheet.addView(search, searchParams);

    HorizontalScrollView chipScroll = new HorizontalScrollView(context);
    chipScroll.setHorizontalScrollBarEnabled(false);
    chips = new LinearLayout(context);
    chips.setPadding(dp(12), dp(6), dp(12), dp(6));
    chipScroll.addView(chips);
    sheet.addView(chipScroll);

    ScrollView scroll = new ScrollView(context);
    viewsBody = new LinearLayout(context);
    viewsBody.setOrientation(LinearLayout.VERTICAL);
    viewsBody.setPadding(dp(12), 0, dp(12), dp(12));
    scroll.addView(viewsBody);
    sheet.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

    TextView hint = new TextView(context);
    hint.setText(R.string.designer_hint);
    hint.setTextSize(11);
    hint.setTextColor(muted);
    hint.setPadding(dp(16), dp(8), dp(16), dp(10));
    sheet.addView(hint);

    FrameLayout.LayoutParams params =
        new FrameLayout.LayoutParams(sheetWidth(244), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START);
    params.setMargins(dp(8), dp(56), 0, dp(60));
    page.addView(sheet, params);
    sheets[LEFT] = sheet;
    rebuildChips();
    rebuildViews();
  }

  private void buildAttributesSheet(Context context) {
    LinearLayout sheet = sheetShell(context, 16, 16);
    LinearLayout header = new LinearLayout(context);
    header.setGravity(Gravity.CENTER_VERTICAL);
    header.setPadding(dp(16), dp(4), dp(4), 0);
    propsTitle = new TextView(context);
    propsTitle.setTextSize(15);
    propsTitle.setTypeface(Typeface.DEFAULT_BOLD);
    propsTitle.setTextColor(onSurface);
    header.addView(propsTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    ImageButton close = iconButton(context, R.drawable.ic_designer_close, R.string.designer_close);
    close.setOnClickListener(v -> hide(RIGHT));
    header.addView(close, new LinearLayout.LayoutParams(dp(44), dp(44)));
    sheet.addView(header);

    ScrollView scroll = new ScrollView(context);
    propsBody = new LinearLayout(context);
    propsBody.setOrientation(LinearLayout.VERTICAL);
    propsBody.setPadding(dp(12), 0, dp(12), dp(12));
    scroll.addView(propsBody);
    sheet.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

    FrameLayout.LayoutParams params =
        new FrameLayout.LayoutParams(sheetWidth(264), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END);
    params.setMargins(0, dp(56), dp(8), dp(60));
    page.addView(sheet, params);
    sheets[RIGHT] = sheet;
    refreshProps();
  }

  private void buildTreeSheet(Context context) {
    LinearLayout sheet = sheetShell(context, 20, 0);
    View grabber = new View(context);
    grabber.setBackground(rounded(outline, 2, false));
    LinearLayout.LayoutParams grabberParams = new LinearLayout.LayoutParams(dp(36), dp(4));
    grabberParams.gravity = Gravity.CENTER_HORIZONTAL;
    grabberParams.topMargin = dp(8);
    sheet.addView(grabber, grabberParams);

    LinearLayout tabs = new LinearLayout(context);
    tabs.setBackground(rounded(field, 10, false));
    tabs.setPadding(dp(3), dp(3), dp(3), dp(3));
    treeTabHierarchy = tab(context, R.string.designer_hierarchy, false);
    treeTabFiles = tab(context, R.string.designer_layout_files, true);
    tabs.addView(treeTabHierarchy, new LinearLayout.LayoutParams(0, dp(32), 1));
    tabs.addView(treeTabFiles, new LinearLayout.LayoutParams(0, dp(32), 1));
    LinearLayout.LayoutParams tabsParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    tabsParams.setMargins(dp(12), dp(8), dp(12), dp(4));
    sheet.addView(tabs, tabsParams);

    ScrollView scroll = new ScrollView(context);
    treeBody = new LinearLayout(context);
    treeBody.setOrientation(LinearLayout.VERTICAL);
    treeBody.setPadding(dp(8), dp(4), dp(8), dp(8));
    scroll.addView(treeBody);
    sheet.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

    FrameLayout.LayoutParams params =
        new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(400), Gravity.BOTTOM);
    page.addView(sheet, params);
    sheets[BOTTOM] = sheet;
    refreshTree();
  }

  private TextView tab(Context context, int label, final boolean files) {
    TextView tab = new TextView(context);
    tab.setText(label);
    tab.setTextSize(12);
    tab.setGravity(Gravity.CENTER);
    tab.setOnClickListener(
        v -> {
          showFiles = files;
          refreshTree();
        });
    return tab;
  }

  // ---------------------------------------------------------------- sheets

  private void toggle(int which) {
    if (open[which]) {
      hide(which);
    } else {
      show(which);
    }
  }

  private void show(int which) {
    if (!wide()) {
      for (int other = 0; other < 3; other++) {
        if (other != which && open[other]) {
          hide(other);
        }
      }
    }
    final View sheet = sheets[which];
    sheet.animate().cancel();
    sheet.setVisibility(View.VISIBLE);
    sheet.setAlpha(1);
    sheet.setTranslationX(which == LEFT ? -sheetWidth(260) : which == RIGHT ? sheetWidth(280) : 0);
    sheet.setTranslationY(which == BOTTOM ? dp(400) : 0);
    sheet.animate().translationX(0).translationY(0).setDuration(200).start();
    open[which] = true;
    edges[which].setVisibility(View.GONE);
    if (which == BOTTOM) {
      refreshTree();
    }
  }

  private void hide(int which) {
    final View sheet = sheets[which];
    open[which] = false;
    edges[which].setVisibility(View.VISIBLE);
    sheet.animate().cancel();
    sheet.animate()
        .translationX(which == LEFT ? -sheetWidth(260) : which == RIGHT ? sheetWidth(280) : 0)
        .translationY(which == BOTTOM ? dp(400) : 0)
        .setDuration(180)
        .withEndAction(
            () -> {
              if (!open[which]) {
                sheet.setVisibility(View.GONE);
              }
            })
        .start();
  }

  private void beginDrag() {
    dragging = true;
    if (open[LEFT]) {
      sheets[LEFT].setAlpha(0.2f);
    }
  }

  private void endDrag() {
    if (!dragging) {
      return;
    }
    dragging = false;
    if (open[LEFT]) {
      sheets[LEFT].setAlpha(1);
      if (!wide()) {
        hide(LEFT);
      }
    }
  }

  // ---------------------------------------------------------------- views sheet

  private List<WidgetCatalog.Widget> allWidgets() {
    List<WidgetCatalog.Widget> all = new ArrayList<>(WidgetCatalog.all());
    all.addAll(custom);
    return all;
  }

  private int groupLabel(String group) {
    switch (group) {
      case "Layouts":
        return R.string.designer_group_layouts;
      case "Text":
        return R.string.designer_group_text;
      case "Buttons":
        return R.string.designer_group_buttons;
      case "Widgets":
        return R.string.designer_group_widgets;
      case "Containers":
        return R.string.designer_group_containers;
      case "Material":
        return R.string.designer_group_material;
      case CustomWidgets.PROJECT:
        return R.string.designer_group_project;
      default:
        return R.string.designer_group_libraries;
    }
  }

  private void rebuildChips() {
    if (chips == null) {
      return;
    }
    chips.removeAllViews();
    chips.addView(chip(getString(R.string.designer_all), ALL));
    for (String group : GROUPS) {
      boolean has = false;
      for (WidgetCatalog.Widget w : allWidgets()) {
        if (w.group().equals(group)) {
          has = true;
          break;
        }
      }
      if (has || group.equals(CustomWidgets.PROJECT) || group.equals(CustomWidgets.LIBRARIES)) {
        chips.addView(chip(getString(groupLabel(group)), group));
      }
    }
  }

  private View chip(String label, final String group) {
    TextView chip = new TextView(requireContext());
    chip.setText(label);
    chip.setTextSize(12);
    chip.setGravity(Gravity.CENTER);
    chip.setPadding(dp(12), 0, dp(12), 0);
    boolean active = category.equals(group);
    GradientDrawable shape = rounded(active ? 0x333DDC84 : 0, 16, false);
    shape.setStroke(dp(1), active ? ACCENT : outline);
    chip.setBackground(shape);
    chip.setTextColor(active ? ACCENT : onSurface);
    chip.setOnClickListener(
        v -> {
          category = group;
          rebuildChips();
          rebuildViews();
        });
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
    params.setMarginEnd(dp(6));
    chip.setLayoutParams(params);
    return chip;
  }

  private void rebuildViews() {
    if (viewsBody == null) {
      return;
    }
    viewsBody.removeAllViews();
    String q = query.toLowerCase(Locale.ROOT);
    boolean any = false;
    for (String group : GROUPS) {
      if (!category.equals(ALL) && !category.equals(group)) {
        continue;
      }
      List<WidgetCatalog.Widget> list = new ArrayList<>();
      for (WidgetCatalog.Widget w : allWidgets()) {
        if (w.group().equals(group) && (q.isEmpty() || w.label().toLowerCase(Locale.ROOT).contains(q))) {
          list.add(w);
        }
      }
      if (list.isEmpty()) {
        continue;
      }
      any = true;
      TextView label = new TextView(requireContext());
      label.setText(getString(groupLabel(group)).toUpperCase(Locale.getDefault()));
      label.setTextSize(10);
      label.setTypeface(Typeface.DEFAULT_BOLD);
      label.setLetterSpacing(0.08f);
      label.setTextColor(muted);
      label.setPadding(0, dp(10), 0, dp(6));
      viewsBody.addView(label);
      for (int i = 0; i < list.size(); i += 2) {
        LinearLayout row = new LinearLayout(requireContext());
        row.addView(tile(list.get(i)), tileParams(false));
        if (i + 1 < list.size()) {
          row.addView(tile(list.get(i + 1)), tileParams(true));
        } else {
          row.addView(new View(requireContext()), tileParams(true));
        }
        viewsBody.addView(row);
      }
    }
    if (!librariesLoaded
        && (category.equals(CustomWidgets.PROJECT) || category.equals(CustomWidgets.LIBRARIES) || !any)) {
      TextView empty = new TextView(requireContext());
      empty.setText(R.string.designer_no_libs);
      empty.setTextSize(12);
      empty.setTextColor(muted);
      empty.setPadding(0, dp(12), 0, 0);
      viewsBody.addView(empty);
    }
  }

  private LinearLayout.LayoutParams tileParams(boolean second) {
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(64), 1);
    params.topMargin = dp(4);
    if (second) {
      params.setMarginStart(dp(8));
    }
    return params;
  }

  private static final int[] BADGES = {0xFF5AB0FF, 0xFFFFC247, 0xFFC4A0FF, 0xFF3DDC84, 0xFFFF7B9C, 0xFFFFB86B};

  private View tile(final WidgetCatalog.Widget widget) {
    Context context = requireContext();
    LinearLayout tile = new LinearLayout(context);
    tile.setOrientation(LinearLayout.VERTICAL);
    tile.setGravity(Gravity.CENTER);
    tile.setPadding(dp(4), dp(4), dp(4), dp(4));
    GradientDrawable shape = rounded(field, 10, false);
    shape.setStroke(dp(1), outline);
    tile.setBackground(shape);
    TextView badge = new TextView(context);
    String label = widget.label();
    badge.setText(label.substring(0, 1).toUpperCase(Locale.ROOT));
    badge.setTextSize(11);
    badge.setTypeface(Typeface.DEFAULT_BOLD);
    badge.setGravity(Gravity.CENTER);
    int color = BADGES[Math.abs(label.hashCode()) % BADGES.length];
    badge.setTextColor(color);
    badge.setBackground(rounded((color & 0x00FFFFFF) | 0x33000000, 6, false));
    tile.addView(badge, new LinearLayout.LayoutParams(dp(22), dp(22)));
    TextView name = new TextView(context);
    name.setText(label);
    name.setTextSize(11);
    name.setTextColor(onSurface);
    name.setSingleLine(true);
    name.setPadding(0, dp(4), 0, 0);
    tile.addView(name);
    tile.setOnLongClickListener(
        v -> {
          v.startDragAndDrop(
              ClipData.newPlainText("widget", widget.label()),
              new View.DragShadowBuilder(v),
              new DesignCanvas.DragPayload(widget, null),
              0);
          beginDrag();
          return true;
        });
    tile.setOnClickListener(
        v -> Toast.makeText(requireContext(), R.string.designer_chip_hint, Toast.LENGTH_SHORT).show());
    return tile;
  }

  /** The views of the libraries and of the project, from the list the Gradle sync wrote. */
  private void loadLibraries(final File file, final File projectDirectory) {
    worker.execute(
        () -> {
          File module = null;
          for (File dir = file.getParentFile(); dir != null; dir = dir.getParentFile()) {
            if (LibraryIndex.listOf(dir) != null) {
              module = dir;
              break;
            }
            if (dir.equals(projectDirectory)) {
              break;
            }
          }
          final List<WidgetCatalog.Widget> found = new ArrayList<>();
          boolean loaded = false;
          if (module != null) {
            try {
              found.addAll(CustomWidgets.of(LibraryIndex.load(LibraryIndex.listOf(module)).views()));
              loaded = true;
            } catch (RuntimeException e) {
              // A broken list leaves the built-in palette.
            }
          }
          final boolean ok = loaded;
          handler.post(
              () -> {
                if (page == null) {
                  return;
                }
                custom.clear();
                custom.addAll(found);
                librariesLoaded = ok;
                rebuildChips();
                rebuildViews();
              });
        });
  }

  // ---------------------------------------------------------------- loading

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    updateButtons();
    final File projectDirectory = ((Host) requireActivity()).designerProjectDirectory();
    final File file = new File(projectDirectory, path);
    loadLibraries(file, projectDirectory);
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
                canvas.setTree(root, null);
                refreshAll();
                schedulePreview();
              });
        });
  }

  // ---------------------------------------------------------------- canvas gestures

  @Override
  public void onSelected(@Nullable int[] selected) {
    selectedPath = selected;
    refreshAll();
  }

  @Override
  public void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index, @Nullable DropPoint local) {
    int[] added = Arrays.copyOf(parentPath, parentPath.length + 1);
    added[parentPath.length] = index;
    apply(Constraints.add(text, parentPath, index, widget, local), added);
  }

  @Override
  public void onMoveNode(int[] from, int[] parentPath, int index, @Nullable DropPoint local) {
    apply(Constraints.move(text, from, parentPath, index, local), LayoutEditor.movedPath(text, from, parentPath, index));
  }

  @Override
  public void onMoveGuideline(int[] path, float positionDp, float parentSizeDp) {
    apply(Guidelines.set(text, path, positionDp, parentSizeDp), path);
  }

  @Override
  public void onResizeNode(int[] path, float widthDp, float heightDp) {
    String updated = text;
    if (widthDp > 0) {
      updated = LayoutEditor.setAttribute(updated, path, "android:layout_width", Math.round(widthDp) + "dp");
    }
    if (heightDp > 0 && updated != null) {
      updated = LayoutEditor.setAttribute(updated, path, "android:layout_height", Math.round(heightDp) + "dp");
    }
    apply(updated, path);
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
    redo.clear();
    show(updated, select);
  }

  private void show(String updated, @Nullable int[] select) {
    text = updated;
    save();
    root = LayoutParser.parse(text);
    selectedPath = root != null && select != null && LayoutParser.find(root, select) != null ? select : null;
    canvas.setTree(root, selectedPath);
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
    if (selectedPath != null && selectedPath.length > 0) {
      apply(Constraints.delete(text, selectedPath), null);
    }
  }

  private void save() {
    final String snapshot = text;
    final File file = new File(((Host) requireActivity()).designerProjectDirectory(), path);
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
                  ((Host) requireActivity()).designerChanged(path);
                }
              });
        });
  }

  private void refreshAll() {
    updateButtons();
    refreshProps();
    refreshTree();
    int count = count(root);
    if (subtitle != null) {
      File folder = new File(path).getParentFile();
      subtitle.setText((folder == null ? "" : folder.getName() + " · ") + count);
    }
    if (treeHandle != null) {
      treeHandle.setText(getString(R.string.designer_hierarchy) + " · " + count);
    }
  }

  private static int count(@Nullable LayoutNode node) {
    if (node == null) {
      return 0;
    }
    int n = 1;
    for (LayoutNode child : node.children()) {
      n += count(child);
    }
    return n;
  }

  private void updateButtons() {
    if (undoButton == null) {
      return;
    }
    undoButton.setEnabled(!undo.isEmpty());
    undoButton.setAlpha(undo.isEmpty() ? 0.35f : 1);
    redoButton.setEnabled(!redo.isEmpty());
    redoButton.setAlpha(redo.isEmpty() ? 0.35f : 1);
    boolean canDelete = selectedPath != null && selectedPath.length > 0;
    deleteButton.setEnabled(canDelete);
    deleteButton.setAlpha(canDelete ? 1 : 0.35f);
  }

  // ---------------------------------------------------------------- hierarchy and layout files

  private void refreshTree() {
    if (treeBody == null) {
      return;
    }
    styleTab(treeTabHierarchy, !showFiles);
    styleTab(treeTabFiles, showFiles);
    treeBody.removeAllViews();
    if (showFiles) {
      addLayoutFiles();
    } else if (root != null) {
      addTreeRows(root, 0);
    }
  }

  private void styleTab(TextView tab, boolean active) {
    tab.setBackground(active ? rounded(surface, 8, false) : null);
    tab.setTextColor(active ? onSurface : muted);
    tab.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
  }

  private void addTreeRows(final LayoutNode node, int depth) {
    Context context = requireContext();
    boolean isSelected = selectedPath != null && Arrays.equals(selectedPath, node.path());
    LinearLayout row = new LinearLayout(context);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(dp(8 + depth * 18), 0, dp(8), 0);
    row.setBackground(isSelected ? rounded(0x333DDC84, 10, false) : null);
    TextView badge = new TextView(context);
    String simple = node.simpleName();
    badge.setText(simple.substring(0, 1).toUpperCase(Locale.ROOT));
    badge.setTextSize(10);
    badge.setTypeface(Typeface.DEFAULT_BOLD);
    badge.setGravity(Gravity.CENTER);
    int color = BADGES[Math.abs(simple.hashCode()) % BADGES.length];
    badge.setTextColor(color);
    badge.setBackground(rounded((color & 0x00FFFFFF) | 0x33000000, 6, false));
    row.addView(badge, new LinearLayout.LayoutParams(dp(22), dp(22)));
    TextView name = new TextView(context);
    name.setText(simple);
    name.setTextSize(13);
    name.setTextColor(isSelected ? ACCENT : onSurface);
    name.setPadding(dp(8), 0, dp(8), 0);
    row.addView(name);
    TextView id = new TextView(context);
    id.setText(node.id() == null ? "" : "@+id/" + node.id());
    id.setTextSize(11);
    id.setTypeface(Typeface.MONOSPACE);
    id.setTextColor(muted);
    id.setSingleLine(true);
    row.addView(id, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    row.setOnClickListener(
        v -> {
          selectedPath = node.path();
          canvas.setTree(root, selectedPath);
          refreshAll();
        });
    if (node.parent() != null) {
      row.setOnLongClickListener(
          v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            v.startDragAndDrop(
                ClipData.newPlainText("view", simple),
                new View.DragShadowBuilder(v),
                new DesignCanvas.DragPayload(null, node.path()),
                0);
            return true;
          });
    }
    row.setOnDragListener((v, event) -> treeDrag(v, event, node));
    treeBody.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
    for (LayoutNode child : node.children()) {
      addTreeRows(child, depth + 1);
    }
  }

  private static final int ZONE_BEFORE = 0;
  private static final int ZONE_INSIDE = 1;
  private static final int ZONE_AFTER = 2;
  private static final int ZONE_NONE = -1;

  /** Where a view dragged over a row of the hierarchy would land: above it, below it or inside it. */
  private int treeZone(View row, DragEvent event, LayoutNode node, int[] movingPath) {
    LayoutNode moving = root == null ? null : LayoutParser.find(root, movingPath);
    if (moving == null || moving.contains(node)) {
      return ZONE_NONE;
    }
    if (node.parent() == null) {
      return node.isContainer() ? ZONE_INSIDE : ZONE_NONE;
    }
    float y = row.getHeight() == 0 ? 0.5f : event.getY() / row.getHeight();
    if (y < 0.25f) {
      return ZONE_BEFORE;
    }
    if (y > 0.75f) {
      return ZONE_AFTER;
    }
    return node.isContainer() ? ZONE_INSIDE : (y < 0.5f ? ZONE_BEFORE : ZONE_AFTER);
  }

  private Drawable treeRowBackground(LayoutNode node) {
    boolean isSelected = selectedPath != null && Arrays.equals(selectedPath, node.path());
    return isSelected ? rounded(0x333DDC84, 10, false) : null;
  }

  private Drawable treeZoneBackground(View row, int zone) {
    if (zone == ZONE_INSIDE) {
      return rounded(0x553DDC84, 10, false);
    }
    GradientDrawable line = new GradientDrawable();
    line.setColor(ACCENT);
    LayerDrawable layers = new LayerDrawable(new Drawable[] {line});
    int height = Math.max(row.getHeight(), dp(40));
    int thickness = dp(2);
    if (zone == ZONE_BEFORE) {
      layers.setLayerInset(0, 0, 0, 0, height - thickness);
    } else {
      layers.setLayerInset(0, 0, height - thickness, 0, 0);
    }
    return layers;
  }

  /** A view of the hierarchy dragged over a row: shows the landing place, and moves it on drop. */
  private boolean treeDrag(View row, DragEvent event, LayoutNode node) {
    Object state = event.getLocalState();
    if (!(state instanceof DesignCanvas.DragPayload) || ((DesignCanvas.DragPayload) state).path == null) {
      return false;
    }
    int[] moving = ((DesignCanvas.DragPayload) state).path;
    switch (event.getAction()) {
      case DragEvent.ACTION_DRAG_STARTED:
        return true;
      case DragEvent.ACTION_DRAG_ENTERED:
      case DragEvent.ACTION_DRAG_LOCATION:
        int zone = treeZone(row, event, node, moving);
        row.setBackground(zone == ZONE_NONE ? treeRowBackground(node) : treeZoneBackground(row, zone));
        return true;
      case DragEvent.ACTION_DROP:
        row.setBackground(treeRowBackground(node));
        int target = treeZone(row, event, node, moving);
        if (target == ZONE_NONE) {
          return false;
        }
        LayoutNode parent = target == ZONE_INSIDE ? node : node.parent();
        int index =
            target == ZONE_INSIDE
                ? node.children().size()
                : parent.children().indexOf(node) + (target == ZONE_AFTER ? 1 : 0);
        onMoveNode(moving, parent.path(), index, null);
        return true;
      case DragEvent.ACTION_DRAG_EXITED:
      case DragEvent.ACTION_DRAG_ENDED:
        row.setBackground(treeRowBackground(node));
        return true;
      default:
        return true;
    }
  }

  private void addLayoutFiles() {
    File projectDirectory = ((Host) requireActivity()).designerProjectDirectory();
    File current = new File(projectDirectory, path);
    File layoutDir = current.getParentFile();
    File res = layoutDir == null ? null : layoutDir.getParentFile();
    File[] dirs = res == null ? null : res.listFiles();
    List<File> files = new ArrayList<>();
    if (dirs != null) {
      for (File dir : dirs) {
        File[] inside = dir.getName().startsWith("layout") ? dir.listFiles() : null;
        if (inside != null) {
          for (File f : inside) {
            if (f.getName().endsWith(".xml")) {
              files.add(f);
            }
          }
        }
      }
    }
    Collections.sort(files);
    for (final File f : files) {
      TextView row = new TextView(requireContext());
      row.setText(f.getParentFile().getName() + "/" + f.getName());
      row.setTextSize(13);
      row.setTypeface(Typeface.MONOSPACE);
      boolean here = f.equals(current);
      row.setTextColor(here ? ACCENT : onSurface);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(dp(12), 0, dp(12), 0);
      row.setBackground(here ? rounded(0x333DDC84, 10, false) : null);
      row.setOnClickListener(
          v -> {
            if (!here) {
              String relative = projectDirectory.toURI().relativize(f.toURI()).getPath();
              getParentFragmentManager()
                  .beginTransaction()
                  .replace(R.id.container, DesignerFragment.newInstance(relative))
                  .addToBackStack(null)
                  .commit();
            }
          });
      treeBody.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
    }
  }

  // ---------------------------------------------------------------- attributes

  private void refreshProps() {
    if (propsBody == null) {
      return;
    }
    propsBody.removeAllViews();
    LayoutNode node = selectedNode();
    if (node == null) {
      propsTitle.setText(R.string.designer_attributes);
      TextView none = new TextView(requireContext());
      none.setText(R.string.designer_no_selection);
      none.setTextColor(muted);
      none.setTextSize(13);
      none.setPadding(0, dp(12), 0, 0);
      propsBody.addView(none);
      return;
    }
    propsTitle.setText(node.simpleName() + (node.id() == null ? "" : "  #" + node.id()));
    addActions(node);
    String lastSection = null;
    List<LayoutNode.Attr> attrs = new ArrayList<>(node.attributes());
    Collections.sort(
        attrs,
        (a, b) -> {
          int s = Integer.compare(sectionOrder(a.name()), sectionOrder(b.name()));
          return s != 0 ? s : 0;
        });
    for (LayoutNode.Attr attr : attrs) {
      if (attr.name().startsWith("xmlns")) {
        continue;
      }
      int order = sectionOrder(attr.name());
      String section = getString(sectionLabel(order));
      if (!section.equals(lastSection)) {
        TextView label = new TextView(requireContext());
        label.setText(section);
        label.setTextSize(10);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setLetterSpacing(0.08f);
        label.setTextColor(muted);
        label.setPadding(0, dp(12), 0, dp(4));
        propsBody.addView(label);
        lastSection = section;
      }
      addRow(attr.name(), attr.value());
    }
    TextView add = new TextView(requireContext());
    add.setText("+ " + getString(R.string.designer_add_attribute));
    add.setTextSize(12);
    add.setTextColor(muted);
    add.setGravity(Gravity.CENTER);
    GradientDrawable dashed = rounded(0, 10, false);
    dashed.setStroke(dp(1), outline, dp(4), dp(3));
    add.setBackground(dashed);
    add.setOnClickListener(v -> chooseNewAttribute(node));
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
    params.topMargin = dp(14);
    propsBody.addView(add, params);
  }

  // ---------------------------------------------------------------- constraint actions

  private TextView actionButton(String label, View.OnClickListener click) {
    TextView b = new TextView(requireContext());
    b.setText(label);
    b.setTextSize(12);
    b.setTextColor(onSurface);
    b.setGravity(Gravity.CENTER);
    b.setBackground(rounded(field, 10, false));
    b.setOnClickListener(click);
    return b;
  }

  private void addActionRow(String title, TextView... buttons) {
    TextView label = new TextView(requireContext());
    label.setText(title);
    label.setTextSize(10);
    label.setTypeface(Typeface.DEFAULT_BOLD);
    label.setLetterSpacing(0.08f);
    label.setTextColor(muted);
    label.setPadding(0, dp(12), 0, dp(4));
    propsBody.addView(label);
    LinearLayout row = new LinearLayout(requireContext());
    row.setOrientation(LinearLayout.HORIZONTAL);
    for (int i = 0; i < buttons.length; i++) {
      LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(40), 1);
      if (i < buttons.length - 1) {
        params.setMarginEnd(dp(6));
      }
      row.addView(buttons[i], params);
    }
    propsBody.addView(row);
  }

  /** Centre, chain and bias: what can be done to the ties of a view in a ConstraintLayout or a RelativeLayout. */
  private void addActions(final LayoutNode node) {
    final Constraints.Kind kind = Constraints.kindOf(node.parent());
    if (!Constraints.tied(kind) || Guidelines.isGuideline(node)) {
      return;
    }
    final int[] path = node.path();
    addActionRow(
        getString(R.string.designer_action_center),
        actionButton(
            getString(R.string.designer_axis_horizontal),
            v -> apply(ConstraintActions.center(text, path, ConstraintActions.Axis.HORIZONTAL), path)),
        actionButton(
            getString(R.string.designer_axis_vertical),
            v -> apply(ConstraintActions.center(text, path, ConstraintActions.Axis.VERTICAL), path)));
    if (kind != Constraints.Kind.CONSTRAINT) {
      return;
    }
    addActionRow(
        getString(R.string.designer_action_chain),
        actionButton(
            getString(R.string.designer_axis_horizontal),
            v -> chooseChain(node, ConstraintActions.Axis.HORIZONTAL)),
        actionButton(
            getString(R.string.designer_axis_vertical),
            v -> chooseChain(node, ConstraintActions.Axis.VERTICAL)));
    addBias(node, ConstraintActions.Axis.HORIZONTAL);
    addBias(node, ConstraintActions.Axis.VERTICAL);
  }

  /** A slider for how a view tied to both sides of an axis leans towards one of them. */
  private void addBias(final LayoutNode node, final ConstraintActions.Axis axis) {
    if (!ConstraintActions.hasBothTies(node, axis)) {
      return;
    }
    final boolean horizontal = axis == ConstraintActions.Axis.HORIZONTAL;
    final int title = horizontal ? R.string.designer_bias_horizontal : R.string.designer_bias_vertical;
    final int[] path = node.path();
    final TextView label = new TextView(requireContext());
    label.setTextSize(12);
    label.setTextColor(onSurface);
    label.setPadding(0, dp(10), 0, 0);
    int progress = (int) Math.round(ConstraintActions.bias(node, axis) * 100);
    label.setText(getString(title, String.format(Locale.US, "%.2f", progress / 100.0)));
    propsBody.addView(label);
    android.widget.SeekBar bar = new android.widget.SeekBar(requireContext());
    bar.setMax(100);
    bar.setProgress(progress);
    bar.setOnSeekBarChangeListener(
        new android.widget.SeekBar.OnSeekBarChangeListener() {
          @Override
          public void onProgressChanged(android.widget.SeekBar seekBar, int value, boolean fromUser) {
            label.setText(getString(title, String.format(Locale.US, "%.2f", value / 100.0)));
          }

          @Override
          public void onStartTrackingTouch(android.widget.SeekBar seekBar) {}

          @Override
          public void onStopTrackingTouch(android.widget.SeekBar seekBar) {
            apply(ConstraintActions.setBias(text, path, axis, seekBar.getProgress() / 100.0), path);
          }
        });
    propsBody.addView(bar);
  }

  /** Asks which of the views in the layout to chain, then in which style. */
  private void chooseChain(final LayoutNode node, final ConstraintActions.Axis axis) {
    final List<LayoutNode> candidates = new ArrayList<>();
    for (LayoutNode child : node.parent().children()) {
      if (!Guidelines.isGuideline(child)) {
        candidates.add(child);
      }
    }
    if (candidates.size() < 2) {
      Toast.makeText(requireContext(), R.string.designer_chain_needs_two, Toast.LENGTH_LONG).show();
      return;
    }
    final String[] names = new String[candidates.size()];
    final boolean[] checked = new boolean[names.length];
    for (int i = 0; i < names.length; i++) {
      LayoutNode child = candidates.get(i);
      names[i] = child.simpleName() + (child.id() == null ? "" : "  #" + child.id());
      checked[i] = Arrays.equals(child.path(), node.path());
    }
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.designer_chain_title)
        .setMultiChoiceItems(names, checked, (d, which, isChecked) -> checked[which] = isChecked)
        .setPositiveButton(R.string.designer_chain_next, (d, which) -> chooseChainStyle(candidates, checked, axis, node.path()))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void chooseChainStyle(
      List<LayoutNode> candidates, boolean[] checked, final ConstraintActions.Axis axis, final int[] select) {
    final List<int[]> picked = new ArrayList<>();
    for (int i = 0; i < checked.length; i++) {
      if (checked[i]) {
        picked.add(candidates.get(i).path());
      }
    }
    if (picked.size() < 2) {
      Toast.makeText(requireContext(), R.string.designer_chain_needs_two, Toast.LENGTH_LONG).show();
      return;
    }
    final String[] styles = {
      getString(R.string.designer_chain_spread),
      getString(R.string.designer_chain_spread_inside),
      getString(R.string.designer_chain_packed)
    };
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.designer_chain_style)
        .setItems(
            styles,
            (d, which) -> {
              ConstraintActions.ChainStyle style =
                  which == 0
                      ? ConstraintActions.ChainStyle.SPREAD
                      : which == 1 ? ConstraintActions.ChainStyle.SPREAD_INSIDE : ConstraintActions.ChainStyle.PACKED;
              apply(ConstraintActions.chain(text, picked.toArray(new int[0][]), axis, style), select);
            })
        .show();
  }

  private static int sectionOrder(String name) {
    String n = name.substring(name.indexOf(':') + 1);
    if (n.startsWith("layout_")) {
      return 0;
    }
    if (n.equals("text") || n.equals("hint") || n.startsWith("text") || n.equals("fontFamily")
        || n.equals("inputType") || n.equals("gravity") || n.equals("maxLines") || n.equals("lines")) {
      return 1;
    }
    if (n.equals("background") || n.equals("elevation") || n.equals("visibility") || n.equals("alpha")
        || n.equals("src") || n.equals("tint") || n.equals("style") || n.equals("contentDescription")) {
      return 2;
    }
    return 3;
  }

  private static int sectionLabel(int order) {
    switch (order) {
      case 0:
        return R.string.designer_section_layout;
      case 1:
        return R.string.designer_section_text;
      case 2:
        return R.string.designer_section_appearance;
      default:
        return R.string.designer_section_other;
    }
  }

  @Nullable
  private LayoutNode selectedNode() {
    return root == null || selectedPath == null ? null : LayoutParser.find(root, selectedPath);
  }

  private void addRow(final String name, String value) {
    Context context = requireContext();
    LinearLayout row = new LinearLayout(context);
    row.setOrientation(LinearLayout.VERTICAL);
    row.setPadding(dp(12), dp(8), dp(12), dp(8));
    row.setBackground(rounded(field, 10, false));
    TextView n = new TextView(context);
    n.setText(name);
    n.setTextSize(11);
    n.setTextColor(muted);
    TextView v = new TextView(context);
    v.setText(value);
    v.setTextSize(13);
    v.setTypeface(Typeface.MONOSPACE);
    v.setTextColor(onSurface);
    row.addView(n);
    row.addView(v);
    row.setOnClickListener(x -> editAttribute(name));
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    params.bottomMargin = dp(6);
    propsBody.addView(row, params);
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
    LayoutNode node = selectedNode();
    if (node == null) {
      return;
    }
    final EditText input = new EditText(requireContext());
    String current = node.attr(name);
    input.setText(current == null ? defaultFor(name) : current);
    input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    input.setSelection(input.getText().length());
    AlertDialog.Builder builder =
        new AlertDialog.Builder(requireContext())
            .setTitle(name)
            .setView(input)
            .setNegativeButton(R.string.resources_cancel, null)
            .setPositiveButton(
                R.string.resources_save, (d, which) -> setAttribute(name, input.getText().toString().trim()));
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
    page = null;
    propsBody = null;
    viewsBody = null;
    treeBody = null;
    chips = null;
    undoButton = null;
    redoButton = null;
    deleteButton = null;
    modeToggle = null;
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
