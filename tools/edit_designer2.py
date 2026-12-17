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

RESIZE = '''  // ---------------------------------------------------------------- resize handles

  private static final int HANDLE_NONE = 0;
  private static final int HANDLE_RIGHT = 1;
  private static final int HANDLE_BOTTOM = 2;
  private static final int HANDLE_CORNER = 3;
  private static final float HANDLE_RADIUS = 6;
  private static final float HANDLE_TOUCH = 22;
  private static final float MIN_SIZE = 16;

  @Nullable
  private LayoutNode selectedNode() {
    return root == null || selected == null ? null : LayoutParser.find(root, selected);
  }

  /** The handles of a view: the middle of its right side, of its bottom, and its corner. */
  private static float[][] handlePoints(RectF r) {
    return new float[][] {{r.right, r.centerY()}, {r.centerX(), r.bottom}, {r.right, r.bottom}};
  }

  private int handleAt(RectF r, float x, float y) {
    float best = HANDLE_TOUCH * HANDLE_TOUCH;
    int found = HANDLE_NONE;
    float[][] points = handlePoints(r);
    for (int i = 0; i < points.length; i++) {
      float dx = points[i][0] - x;
      float dy = points[i][1] - y;
      float distance = dx * dx + dy * dy;
      if (distance <= best) {
        best = distance;
        found = i + 1;
      }
    }
    return found;
  }

  /** Takes the gestures that start on a handle of the selected view, and gives the new size on release. */
  private boolean resizeTouch(MotionEvent e) {
    float x = e.getX() / density;
    float y = e.getY() / density;
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        LayoutNode node = selectedNode();
        RectF box = node == null || node.parent() == null ? null : bounds.get(node);
        int handle = box == null ? HANDLE_NONE : handleAt(box, x, y);
        if (handle == HANDLE_NONE) {
          return false;
        }
        resizing = node;
        resizeHandle = handle;
        resizeStart = new RectF(box);
        resizeNow = new RectF(box);
        resizeDownX = x;
        resizeDownY = y;
        if (getParent() != null) {
          getParent().requestDisallowInterceptTouchEvent(true);
        }
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        invalidate();
        return true;
      case MotionEvent.ACTION_MOVE:
        if (resizing == null) {
          return false;
        }
        resizeNow.set(resizeStart);
        float min = MIN_SIZE * fit;
        if (resizeHandle != HANDLE_BOTTOM) {
          resizeNow.right = Math.max(resizeStart.left + min, resizeStart.right + x - resizeDownX);
        }
        if (resizeHandle != HANDLE_RIGHT) {
          resizeNow.bottom = Math.max(resizeStart.top + min, resizeStart.bottom + y - resizeDownY);
        }
        invalidate();
        return true;
      case MotionEvent.ACTION_UP:
        if (resizing == null) {
          return false;
        }
        LayoutNode done = resizing;
        boolean wider = resizeHandle != HANDLE_BOTTOM && Math.abs(resizeNow.width() - resizeStart.width()) >= 0.5f;
        boolean taller = resizeHandle != HANDLE_RIGHT && Math.abs(resizeNow.height() - resizeStart.height()) >= 0.5f;
        float widthDp = wider ? resizeNow.width() / fit : -1;
        float heightDp = taller ? resizeNow.height() / fit : -1;
        endResize();
        if (listener != null && (wider || taller)) {
          listener.onResizeNode(done.path(), widthDp, heightDp);
        }
        return true;
      case MotionEvent.ACTION_CANCEL:
        if (resizing == null) {
          return false;
        }
        endResize();
        return true;
      default:
        return false;
    }
  }

  private void endResize() {
    resizing = null;
    resizeHandle = HANDLE_NONE;
    resizeStart = null;
    resizeNow = null;
    invalidate();
  }

  /** The handles of the selected view, and while one is dragged the new outline with its size. */
  private void drawHandles(Canvas canvas) {
    LayoutNode node = selectedNode();
    if (node == null || node.parent() == null) {
      return;
    }
    RectF r = resizing == node && resizeNow != null ? resizeNow : bounds.get(node);
    if (r == null) {
      return;
    }
    if (resizing == node) {
      stroke.setStyle(Paint.Style.STROKE);
      stroke.setStrokeWidth(1.5f);
      stroke.setColor(ACCENT);
      stroke.setPathEffect(new DashPathEffect(new float[] {6, 4}, 0));
      canvas.drawRect(r, stroke);
      stroke.setPathEffect(null);
      text.setColor(ACCENT);
      canvas.drawText(Math.round(r.width() / fit) + " \\u00d7 " + Math.round(r.height() / fit) + " dp", r.left, Math.max(12, r.top - 5), text);
    }
    for (float[] p : handlePoints(r)) {
      fill.setStyle(Paint.Style.FILL);
      fill.setColor(0xFFFFFFFF);
      canvas.drawCircle(p[0], p[1], HANDLE_RADIUS, fill);
      stroke.setStyle(Paint.Style.STROKE);
      stroke.setStrokeWidth(2);
      stroke.setColor(ACCENT);
      canvas.drawCircle(p[0], p[1], HANDLE_RADIUS, stroke);
    }
  }

'''

edit(CANVAS, [
    ("import android.graphics.Canvas;\n", "import android.graphics.Canvas;\nimport android.graphics.DashPathEffect;\n"),
    ("    void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index);\n\n"
     "    void onMoveNode(int[] from, int[] parentPath, int index);\n",
     "    /** {@code local} is {x, y, parentWidth, parentHeight} in dp, from the parent's top-left corner. */\n"
     "    void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index, @Nullable double[] local);\n\n"
     "    void onMoveNode(int[] from, int[] parentPath, int index, @Nullable double[] local);\n\n"
     "    /** A handle was dragged: the new size in dp, or -1 for a side that did not change. */\n"
     "    void onResizeNode(int[] path, float widthDp, float heightDp);\n"),
    ("    RectF indicator;\n  }\n", "    RectF indicator;\n    /** The drop point in dp from the top-left corner of {@code parent}, and its size. */\n    double[] local;\n  }\n"),
    ("    text.setTextSize(11 * density);\n", "    text.setTextSize(11);\n"),
    ("  private String dropKey = \"\";\n",
     "  private String dropKey = \"\";\n"
     "  private LayoutNode resizing;\n"
     "  private int resizeHandle;\n"
     "  private RectF resizeStart;\n"
     "  private RectF resizeNow;\n"
     "  private float resizeDownX;\n"
     "  private float resizeDownY;\n"),
    ("    } else if (root != null) {\n      float w = width / density - 2 * PAD;\n",
     "    } else if (root != null) {\n      fit = 1;\n      picLeft = PAD;\n      float w = width / density - 2 * PAD;\n"),
    ("      canvas.drawRoundRect(drop.indicator, 2, 2, fill);\n    }\n    canvas.restore();\n",
     "      canvas.drawRoundRect(drop.indicator, 2, 2, fill);\n    }\n    drawHandles(canvas);\n    canvas.restore();\n"),
    ("  // ---------------------------------------------------------------- touch and drag\n",
     RESIZE + "  // ---------------------------------------------------------------- touch and drag\n"),
    ("    return gestures.onTouchEvent(event) || super.onTouchEvent(event);\n",
     "    if (resizeTouch(event)) {\n      return true;\n    }\n    return gestures.onTouchEvent(event) || super.onTouchEvent(event);\n"),
    ("          listener.onDropWidget(payload.widget, target.parent.path(), target.index);\n",
     "          listener.onDropWidget(payload.widget, target.parent.path(), target.index, target.local);\n"),
    ("          listener.onMoveNode(payload.path, target.parent.path(), target.index);\n",
     "          listener.onMoveNode(payload.path, target.parent.path(), target.index, target.local);\n"),
    ("    if (box == null) {\n      return null;\n    }\n    if (kids.isEmpty()) {\n",
     "    if (box == null) {\n      return null;\n    }\n"
     "    d.local = new double[] {(x - box.left) / fit, (y - box.top) / fit, box.width() / fit, box.height() / fit};\n"
     "    if (kids.isEmpty()) {\n"),
])

edit(FRAG, [
    ("import org.codirex.asm.domain.layoutdesigner.CustomWidgets;\n",
     "import org.codirex.asm.domain.layoutdesigner.Constraints;\nimport org.codirex.asm.domain.layoutdesigner.CustomWidgets;\n"),
    ("  public void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index) {\n"
     "    int[] added = Arrays.copyOf(parentPath, parentPath.length + 1);\n"
     "    added[parentPath.length] = index;\n"
     "    apply(LayoutEditor.add(text, parentPath, index, widget), added);\n"
     "  }\n\n"
     "  @Override\n"
     "  public void onMoveNode(int[] from, int[] parentPath, int index) {\n"
     "    apply(LayoutEditor.move(text, from, parentPath, index), null);\n"
     "  }\n",
     "  public void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index, @Nullable double[] local) {\n"
     "    int[] added = Arrays.copyOf(parentPath, parentPath.length + 1);\n"
     "    added[parentPath.length] = index;\n"
     "    apply(Constraints.add(text, parentPath, index, widget, local), added);\n"
     "  }\n\n"
     "  @Override\n"
     "  public void onMoveNode(int[] from, int[] parentPath, int index, @Nullable double[] local) {\n"
     "    apply(Constraints.move(text, from, parentPath, index, local), LayoutEditor.movedPath(text, from, parentPath, index));\n"
     "  }\n\n"
     "  @Override\n"
     "  public void onResizeNode(int[] path, float widthDp, float heightDp) {\n"
     "    String updated = text;\n"
     "    if (widthDp > 0) {\n"
     "      updated = LayoutEditor.setAttribute(updated, path, \"android:layout_width\", Math.round(widthDp) + \"dp\");\n"
     "    }\n"
     "    if (heightDp > 0 && updated != null) {\n"
     "      updated = LayoutEditor.setAttribute(updated, path, \"android:layout_height\", Math.round(heightDp) + \"dp\");\n"
     "    }\n"
     "    apply(updated, path);\n"
     "  }\n"),
    ("        onMoveNode(moving, parent.path(), index);\n", "        onMoveNode(moving, parent.path(), index, null);\n"),
])

edit("domain/layoutdesigner/src/main/java/org/codirex/asm/domain/layoutdesigner/LayoutEditor.java", [
    ("  /** Removes the node at {@code path} (not the root). */\n",
     """  /** The path the node at {@code path} has after {@link #move} put it at {@code index} of {@code parentPath}. */
  public static int[] movedPath(String text, int[] path, int[] parentPath, int index) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    LayoutNode parent = root == null ? null : LayoutParser.find(root, parentPath);
    if (node == null || parent == null || node.parent() == null || node.contains(parent)) {
      return null;
    }
    int at = index;
    if (node.parent() == parent && parent.children().indexOf(node) < index) {
      at = index - 1;
    }
    int remaining = parent.children().size() - (node.parent() == parent ? 1 : 0);
    int[] newParent = adjustedPath(root, parentPath, node);
    int[] out = java.util.Arrays.copyOf(newParent, newParent.length + 1);
    out[newParent.length] = Math.max(0, Math.min(at, remaining));
    return out;
  }

  /** Removes the node at {@code path} (not the root). */
"""),
])
