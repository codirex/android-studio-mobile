import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, s.count(old), old[:70])
        s = s.replace(old, new)
    p.write_text(s)


CANVAS = "app/src/main/java/org/codirex/asm/DesignCanvas.java"
FRAG = "app/src/main/java/org/codirex/asm/DesignerFragment.java"
SESSION = "feature/preview/src/main/java/org/codirex/asm/feature/preview/PreviewSession.java"
RENDERER = "feature/preview/src/main/java/org/codirex/asm/feature/preview/PreviewRenderer.java"
PROTOCOL = "feature/preview/src/main/java/org/codirex/asm/feature/preview/PreviewProtocol.java"

edit(CANVAS, [
    ("import android.view.GestureDetector;\n",
     "import android.view.GestureDetector;\nimport android.view.HapticFeedbackConstants;\n"),
    ("import android.view.View;\nimport androidx.annotation.Nullable;\n",
     "import android.view.View;\nimport android.widget.ScrollView;\nimport androidx.annotation.Nullable;\n"),
    ("  private Drop drop;\n",
     "  private Drop drop;\n"
     "  /** What is being dragged, and where the finger is, for scrolling and for the tick of a new target. */\n"
     "  private DragPayload lastPayload;\n"
     "  private float dragX;\n"
     "  private float dragVisibleY;\n"
     "  private int scrollDirection;\n"
     "  private String dropKey = \"\";\n"
     "  private final Runnable scroller = this::autoScroll;\n"
     "  /** How much the picture is shrunk to fit the canvas (1 when it fits), and where it starts. */\n"
     "  private float fit = 1;\n"
     "  private float picLeft = PAD;\n"),
    ("            : new RectF(px.left / density + PAD, px.top / density + PAD, px.right / density + PAD, px.bottom / density + PAD);\n",
     "            : new RectF(\n"
     "                px.left / density * fit + picLeft,\n"
     "                px.top / density * fit + PAD,\n"
     "                px.right / density * fit + picLeft,\n"
     "                px.bottom / density * fit + PAD);\n"),
    ("      float h = render.getHeight() / density;\n"
     "      placeReal(root, new RectF(PAD, PAD, PAD + render.getWidth() / density, PAD + h));\n"
     "      contentHeight = h + 2 * PAD;\n",
     "      float picWidth = render.getWidth() / density;\n"
     "      float available = width / density - 2 * PAD;\n"
     "      fit = picWidth > available && available > 0 ? available / picWidth : 1;\n"
     "      picLeft = PAD + Math.max(0, (available - picWidth * fit) / 2);\n"
     "      float h = render.getHeight() / density * fit;\n"
     "      placeReal(root, new RectF(picLeft, PAD, picLeft + picWidth * fit, PAD + h));\n"
     "      contentHeight = h + 2 * PAD;\n"),
    ("      RectF screen = new RectF(PAD, PAD, PAD + render.getWidth() / density, PAD + render.getHeight() / density);\n",
     "      RectF screen =\n"
     "          new RectF(\n"
     "              picLeft,\n"
     "              PAD,\n"
     "              picLeft + render.getWidth() / density * fit,\n"
     "              PAD + render.getHeight() / density * fit);\n"),
    ("    if (drop != null && drop.indicator != null) {\n      fill.setStyle(Paint.Style.FILL);\n",
     "    if (drop != null && drop.parent != null) {\n"
     "      RectF box = bounds.get(drop.parent);\n"
     "      if (box != null) {\n"
     "        fill.setStyle(Paint.Style.FILL);\n"
     "        fill.setColor(0x223DDC84);\n"
     "        canvas.drawRoundRect(box, 4, 4, fill);\n"
     "        stroke.setStyle(Paint.Style.STROKE);\n"
     "        stroke.setStrokeWidth(1.5f);\n"
     "        stroke.setColor(ACCENT);\n"
     "        canvas.drawRoundRect(box, 4, 4, stroke);\n"
     "      }\n"
     "    }\n"
     "    if (drop != null && drop.indicator != null) {\n      fill.setStyle(Paint.Style.FILL);\n"),
    ("  private void pickUp(final LayoutNode node) {\n    final String label = node.simpleName();\n",
     "  private void pickUp(final LayoutNode node) {\n    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);\n    final String label = node.simpleName();\n"),
    ("      case DragEvent.ACTION_DRAG_ENTERED:\n"
     "      case DragEvent.ACTION_DRAG_LOCATION:\n"
     "        drop = findDrop(event.getX(), event.getY(), payload);\n"
     "        invalidate();\n"
     "        return true;\n"
     "      case DragEvent.ACTION_DROP:\n"
     "        Drop target = findDrop(event.getX(), event.getY(), payload);\n"
     "        drop = null;\n"
     "        invalidate();\n",
     "      case DragEvent.ACTION_DRAG_ENTERED:\n"
     "      case DragEvent.ACTION_DRAG_LOCATION:\n"
     "        lastPayload = payload;\n"
     "        dragX = event.getX();\n"
     "        dragVisibleY = event.getY() - scrolled();\n"
     "        setDrop(findDrop(event.getX(), event.getY(), payload));\n"
     "        updateAutoScroll();\n"
     "        return true;\n"
     "      case DragEvent.ACTION_DROP:\n"
     "        stopAutoScroll();\n"
     "        Drop target = findDrop(event.getX(), event.getY(), payload);\n"
     "        setDrop(null);\n"),
    ("      case DragEvent.ACTION_DRAG_EXITED:\n"
     "      case DragEvent.ACTION_DRAG_ENDED:\n"
     "        drop = null;\n"
     "        invalidate();\n"
     "        return true;\n",
     "      case DragEvent.ACTION_DRAG_EXITED:\n"
     "      case DragEvent.ACTION_DRAG_ENDED:\n"
     "        stopAutoScroll();\n"
     "        setDrop(null);\n"
     "        return true;\n"),
    ("  @Nullable\n  private Drop findDrop(float px, float py, DragPayload payload) {\n",
     "  @Nullable\n"
     "  private ScrollView scrollParent() {\n"
     "    return getParent() instanceof ScrollView ? (ScrollView) getParent() : null;\n"
     "  }\n\n"
     "  private int scrolled() {\n"
     "    ScrollView scroll = scrollParent();\n"
     "    return scroll == null ? 0 : scroll.getScrollY();\n"
     "  }\n\n"
     "  /** Shows where the drop would land, with a tick each time the target changes. */\n"
     "  private void setDrop(@Nullable Drop next) {\n"
     "    String key = next == null ? \"\" : Arrays.toString(next.parent.path()) + \"@\" + next.index;\n"
     "    if (!key.equals(dropKey)) {\n"
     "      dropKey = key;\n"
     "      if (next != null) {\n"
     "        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);\n"
     "      }\n"
     "    }\n"
     "    drop = next;\n"
     "    invalidate();\n"
     "  }\n\n"
     "  /** Scrolls the page while the dragged view is held near its top or bottom edge. */\n"
     "  private void updateAutoScroll() {\n"
     "    ScrollView scroll = scrollParent();\n"
     "    if (scroll == null) {\n"
     "      scrollDirection = 0;\n"
     "      return;\n"
     "    }\n"
     "    float edge = 72 * density;\n"
     "    int next = dragVisibleY < edge ? -1 : dragVisibleY > scroll.getHeight() - edge ? 1 : 0;\n"
     "    boolean start = next != 0 && scrollDirection == 0;\n"
     "    scrollDirection = next;\n"
     "    if (start) {\n"
     "      postOnAnimation(scroller);\n"
     "    }\n"
     "  }\n\n"
     "  private void autoScroll() {\n"
     "    ScrollView scroll = scrollParent();\n"
     "    if (scrollDirection == 0 || scroll == null || lastPayload == null) {\n"
     "      return;\n"
     "    }\n"
     "    float edge = 72 * density;\n"
     "    float depth = scrollDirection < 0 ? edge - dragVisibleY : dragVisibleY - (scroll.getHeight() - edge);\n"
     "    float speed = 2 + 14 * Math.min(1f, Math.max(0f, depth / edge));\n"
     "    scroll.scrollBy(0, Math.round(speed * density) * scrollDirection);\n"
     "    setDrop(findDrop(dragX, dragVisibleY + scroll.getScrollY(), lastPayload));\n"
     "    postOnAnimation(scroller);\n"
     "  }\n\n"
     "  private void stopAutoScroll() {\n"
     "    scrollDirection = 0;\n"
     "    removeCallbacks(scroller);\n"
     "    lastPayload = null;\n"
     "  }\n\n"
     "  @Nullable\n  private Drop findDrop(float px, float py, DragPayload payload) {\n"),
])

OLD_SCREEN = '''  /** Lets the person pick the shape of the screen the preview is drawn on. */
  private void chooseScreen() {
    final float[] ratios = {2.17f, 1.9f, 1.78f, 1.6f, 1.33f};
    final String[] items = {
      getString(R.string.designer_screen_tall),
      getString(R.string.designer_screen_phone),
      getString(R.string.designer_screen_classic),
      getString(R.string.designer_screen_small_tablet),
      getString(R.string.designer_screen_tablet)
    };
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.designer_screen)
        .setItems(
            items,
            (d, which) -> {
              previewRatio = ratios[which];
              requestPreview();
            })
        .show();
  }
'''
NEW_SCREEN = '''  /** Width and height in dp of the devices the preview can be drawn on; 0 fits the canvas. */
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
'''

edit(FRAG, [
    ("import android.view.Gravity;\n",
     "import android.view.Gravity;\nimport android.view.HapticFeedbackConstants;\n"),
    ("import android.graphics.drawable.GradientDrawable;\n",
     "import android.graphics.drawable.Drawable;\nimport android.graphics.drawable.GradientDrawable;\nimport android.graphics.drawable.LayerDrawable;\n"),
    ("  private float previewRatio = 1.9f;\n",
     "  private float previewRatio = 1.9f;\n  private int previewDevice;\n  private boolean previewLandscape;\n  private boolean previewRtl;\n"),
    (OLD_SCREEN, NEW_SCREEN),
    ("    final int widthDp = canvas.renderWidthDp();\n",
     "    int[] device = DEVICES[previewDevice];\n"
     "    int fitWidth = canvas.renderWidthDp();\n"
     "    int w = device[0] > 0 ? device[0] : fitWidth;\n"
     "    int h = device[0] > 0 ? device[1] : Math.round(fitWidth * previewRatio);\n"
     "    final int widthDp = previewLandscape ? h : w;\n"
     "    final int heightDp = previewLandscape ? w : h;\n"),
    ("        widthDp,\n        Math.round(widthDp * previewRatio),\n        previewTheme,\n        previewNight,\n",
     "        widthDp,\n        heightDp,\n        previewTheme,\n        previewNight,\n        previewRtl,\n"),
    ("    row.setOnClickListener(\n        v -> {\n          selectedPath = node.path();\n          canvas.setTree(root, selectedPath);\n          refreshAll();\n        });\n    treeBody.addView(row,",
     "    row.setOnClickListener(\n        v -> {\n          selectedPath = node.path();\n          canvas.setTree(root, selectedPath);\n          refreshAll();\n        });\n"
     "    if (node.parent() != null) {\n"
     "      row.setOnLongClickListener(\n"
     "          v -> {\n"
     "            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);\n"
     "            v.startDragAndDrop(\n"
     "                ClipData.newPlainText(\"view\", simple),\n"
     "                new View.DragShadowBuilder(v),\n"
     "                new DesignCanvas.DragPayload(null, node.path()),\n"
     "                0);\n"
     "            return true;\n"
     "          });\n"
     "    }\n"
     "    row.setOnDragListener((v, event) -> treeDrag(v, event, node));\n"
     "    treeBody.addView(row,"),
    ("  private void addLayoutFiles() {\n",
     "  private static final int ZONE_BEFORE = 0;\n"
     "  private static final int ZONE_INSIDE = 1;\n"
     "  private static final int ZONE_AFTER = 2;\n"
     "  private static final int ZONE_NONE = -1;\n\n"
     "  /** Where a view dragged over a row of the hierarchy would land: above it, below it or inside it. */\n"
     "  private int treeZone(View row, DragEvent event, LayoutNode node, int[] movingPath) {\n"
     "    LayoutNode moving = root == null ? null : LayoutParser.find(root, movingPath);\n"
     "    if (moving == null || moving.contains(node)) {\n"
     "      return ZONE_NONE;\n"
     "    }\n"
     "    if (node.parent() == null) {\n"
     "      return node.isContainer() ? ZONE_INSIDE : ZONE_NONE;\n"
     "    }\n"
     "    float y = row.getHeight() == 0 ? 0.5f : event.getY() / row.getHeight();\n"
     "    if (y < 0.25f) {\n"
     "      return ZONE_BEFORE;\n"
     "    }\n"
     "    if (y > 0.75f) {\n"
     "      return ZONE_AFTER;\n"
     "    }\n"
     "    return node.isContainer() ? ZONE_INSIDE : (y < 0.5f ? ZONE_BEFORE : ZONE_AFTER);\n"
     "  }\n\n"
     "  private Drawable treeRowBackground(LayoutNode node) {\n"
     "    boolean isSelected = selectedPath != null && Arrays.equals(selectedPath, node.path());\n"
     "    return isSelected ? rounded(0x333DDC84, 10, false) : null;\n"
     "  }\n\n"
     "  private Drawable treeZoneBackground(View row, int zone) {\n"
     "    if (zone == ZONE_INSIDE) {\n"
     "      return rounded(0x553DDC84, 10, false);\n"
     "    }\n"
     "    GradientDrawable line = new GradientDrawable();\n"
     "    line.setColor(ACCENT);\n"
     "    LayerDrawable layers = new LayerDrawable(new Drawable[] {line});\n"
     "    int height = Math.max(row.getHeight(), dp(40));\n"
     "    int thickness = dp(2);\n"
     "    if (zone == ZONE_BEFORE) {\n"
     "      layers.setLayerInset(0, 0, 0, 0, height - thickness);\n"
     "    } else {\n"
     "      layers.setLayerInset(0, 0, height - thickness, 0, 0);\n"
     "    }\n"
     "    return layers;\n"
     "  }\n\n"
     "  /** A view of the hierarchy dragged over a row: shows the landing place, and moves it on drop. */\n"
     "  private boolean treeDrag(View row, DragEvent event, LayoutNode node) {\n"
     "    Object state = event.getLocalState();\n"
     "    if (!(state instanceof DesignCanvas.DragPayload) || ((DesignCanvas.DragPayload) state).path == null) {\n"
     "      return false;\n"
     "    }\n"
     "    int[] moving = ((DesignCanvas.DragPayload) state).path;\n"
     "    switch (event.getAction()) {\n"
     "      case DragEvent.ACTION_DRAG_STARTED:\n"
     "        return true;\n"
     "      case DragEvent.ACTION_DRAG_ENTERED:\n"
     "      case DragEvent.ACTION_DRAG_LOCATION:\n"
     "        int zone = treeZone(row, event, node, moving);\n"
     "        row.setBackground(zone == ZONE_NONE ? treeRowBackground(node) : treeZoneBackground(row, zone));\n"
     "        return true;\n"
     "      case DragEvent.ACTION_DROP:\n"
     "        row.setBackground(treeRowBackground(node));\n"
     "        int target = treeZone(row, event, node, moving);\n"
     "        if (target == ZONE_NONE) {\n"
     "          return false;\n"
     "        }\n"
     "        LayoutNode parent = target == ZONE_INSIDE ? node : node.parent();\n"
     "        int index =\n"
     "            target == ZONE_INSIDE\n"
     "                ? node.children().size()\n"
     "                : parent.children().indexOf(node) + (target == ZONE_AFTER ? 1 : 0);\n"
     "        onMoveNode(moving, parent.path(), index);\n"
     "        return true;\n"
     "      case DragEvent.ACTION_DRAG_EXITED:\n"
     "      case DragEvent.ACTION_DRAG_ENDED:\n"
     "        row.setBackground(treeRowBackground(node));\n"
     "        return true;\n"
     "      default:\n"
     "        return true;\n"
     "    }\n"
     "  }\n\n"
     "  private void addLayoutFiles() {\n"),
])

edit(SESSION, [
    ("      final boolean night,\n      final Callback callback) {",
     "      final boolean night,\n      final boolean rtl,\n      final Callback callback) {"),
    ("run(layoutFile, xml, widthDp, heightDp, theme, night);",
     "run(layoutFile, xml, widthDp, heightDp, theme, night, rtl);"),
    ("  private PreviewResult run(File layoutFile, String xml, int widthDp, int heightDp, String theme, boolean night) {",
     "  private PreviewResult run(\n      File layoutFile, String xml, int widthDp, int heightDp, String theme, boolean night, boolean rtl) {"),
    ("      request.putBoolean(PreviewProtocol.NIGHT, night);\n      request.putString(PreviewProtocol.OUT_PNG, png.getPath());\n",
     "      request.putBoolean(PreviewProtocol.NIGHT, night);\n      request.putBoolean(PreviewProtocol.RTL, rtl);\n      request.putString(PreviewProtocol.OUT_PNG, png.getPath());\n"),
])

edit(PROTOCOL, [
    ("  static final String NIGHT = \"night\";\n",
     "  static final String NIGHT = \"night\";\n  /** Draw in Arabic, right to left. */\n  static final String RTL = \"rtl\";\n"),
])

edit(RENDERER, [
    ("    boolean night = request.getBoolean(PreviewProtocol.NIGHT);\n    if (baseApk == null",
     "    boolean night = request.getBoolean(PreviewProtocol.NIGHT);\n    boolean rtl = request.getBoolean(PreviewProtocol.RTL);\n    if (baseApk == null"),
    ("            | (night ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);\n",
     "            | (night ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);\n"
     "    if (rtl) {\n"
     "      configuration.setLocale(new java.util.Locale(\"ar\"));\n"
     "      configuration.setLayoutDirection(new java.util.Locale(\"ar\"));\n"
     "    }\n"),
    ("    FrameLayout root = new FrameLayout(context);\n    applyWindowBackground(context, resources, root);\n",
     "    FrameLayout root = new FrameLayout(context);\n"
     "    root.setLayoutDirection(\n"
     "        request.getBoolean(PreviewProtocol.RTL) ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);\n"
     "    applyWindowBackground(context, resources, root);\n"),
])

def strings(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    add = "".join('    <string name="%s">%s</string>\n' % kv for kv in pairs)
    assert s.count("</resources>") == 1
    p.write_text(s.replace("</resources>", add + "</resources>"))

strings("app/src/main/res/values/strings_designer_screen.xml", [
    ("designer_screen_fit", "Fit to width"),
    ("designer_screen_small_phone", "Small phone · 320×568 dp"),
    ("designer_screen_normal_phone", "Phone · 360×800 dp"),
    ("designer_screen_large_phone", "Large phone · 412×915 dp"),
    ("designer_screen_tablet7", "Tablet 7″ · 600×960 dp"),
    ("designer_screen_tablet10", "Tablet 10″ · 800×1280 dp"),
    ("designer_screen_landscape", "Landscape"),
    ("designer_screen_rtl", "Arabic · right to left"),
])
strings("app/src/main/res/values-ar/strings_designer_screen.xml", [
    ("designer_screen_fit", "ملاءمة العرض"),
    ("designer_screen_small_phone", "هاتف صغير · 320×568 dp"),
    ("designer_screen_normal_phone", "هاتف · 360×800 dp"),
    ("designer_screen_large_phone", "هاتف كبير · 412×915 dp"),
    ("designer_screen_tablet7", "تابلت 7″ · 600×960 dp"),
    ("designer_screen_tablet10", "تابلت 10″ · 800×1280 dp"),
    ("designer_screen_landscape", "أفقي"),
    ("designer_screen_rtl", "عربي · من اليمين لليسار"),
])
