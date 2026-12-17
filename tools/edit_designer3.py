import pathlib
import shutil


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, s.count(old), old[:70])
        s = s.replace(old, new)
    p.write_text(s)


CANVAS = "app/src/main/java/org/codirex/asm/DesignCanvas.java"
FRAG = "app/src/main/java/org/codirex/asm/DesignerFragment.java"
DOMAIN = "domain/layoutdesigner/src/%s/java/org/codirex/asm/domain/layoutdesigner/"

# New and rewritten domain files travel under tools/stage and are put in place here.
for kind, name in (("main", "DropPoint.java"), ("main", "Constraints.java"), ("test", "ConstraintsTest.java")):
    shutil.copyfile("tools/stage/" + name, (DOMAIN % kind) + name)
shutil.rmtree("tools/stage")

ZOOM = '''  // ---------------------------------------------------------------- zoom

  /** Zooms the picture to {@code zoom} times its fitted size, keeping the point under the fingers still. */
  private void zoomTo(float zoom, float focusX, float focusY) {
    if (render == null) {
      return;
    }
    float fx = focusX / density;
    float fy = focusY / density;
    float picX = (fx - picLeft) / fit;
    float picY = (fy - PAD) / fit;
    userZoom = Math.max(1, Math.min(4, zoom));
    float newFit = baseFit * userZoom;
    float available = getWidth() / density - 2 * PAD;
    float scaledWidth = render.getWidth() / density * newFit;
    panX = scaledWidth <= available ? 0 : Math.max(available - scaledWidth, Math.min(0, fx - PAD - picX * newFit));
    pendingScroll = (PAD + picY * newFit - fy) * density;
    requestLayout();
    invalidate();
  }

  @Override
  protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
    super.onLayout(changed, left, top, right, bottom);
    if (pendingScroll != 0) {
      ScrollView scroll = scrollParent();
      float amount = pendingScroll;
      pendingScroll = 0;
      if (scroll != null) {
        scroll.scrollBy(0, Math.round(amount));
      }
    }
  }

'''

GUIDES = '''    if (drop != null && drop.parent != null && !drop.guides.isEmpty()) {
      RectF guideBox = bounds.get(drop.parent);
      if (guideBox != null) {
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1);
        stroke.setColor(0xFFFF4081);
        stroke.setPathEffect(new DashPathEffect(new float[] {4, 3}, 0));
        for (Constraints.Guide g : drop.guides) {
          if (g.vertical) {
            float gx = guideBox.left + (float) (g.position * fit);
            canvas.drawLine(gx, guideBox.top, gx, guideBox.bottom, stroke);
          } else {
            float gy = guideBox.top + (float) (g.position * fit);
            canvas.drawLine(guideBox.left, gy, guideBox.right, gy, stroke);
          }
        }
        stroke.setPathEffect(null);
      }
    }
'''

edit(CANVAS, [
    ("import android.view.MotionEvent;\n", "import android.view.MotionEvent;\nimport android.view.ScaleGestureDetector;\n"),
    ("import org.codirex.asm.domain.layoutdesigner.LayoutNode;\n",
     "import org.codirex.asm.domain.layoutdesigner.Constraints;\nimport org.codirex.asm.domain.layoutdesigner.DropPoint;\nimport org.codirex.asm.domain.layoutdesigner.LayoutNode;\n"),
    ("    /** {@code local} is {x, y, parentWidth, parentHeight} in dp, from the parent's top-left corner. */\n"
     "    void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index, @Nullable double[] local);\n\n"
     "    void onMoveNode(int[] from, int[] parentPath, int index, @Nullable double[] local);\n",
     "    /** {@code local} is where the view was dropped in its parent, with the views next to it. */\n"
     "    void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index, @Nullable DropPoint local);\n\n"
     "    void onMoveNode(int[] from, int[] parentPath, int index, @Nullable DropPoint local);\n"),
    ("    /** The drop point in dp from the top-left corner of {@code parent}, and its size. */\n    double[] local;\n",
     "    /** The drop point in dp from the top-left corner of {@code parent}, and its size. */\n"
     "    DropPoint local;\n"
     "    /** The edges the drop snaps to, for a parent that places its children by ties. */\n"
     "    List<Constraints.Guide> guides = new ArrayList<>();\n"),
    ("  private float picLeft = PAD;\n",
     "  private float picLeft = PAD;\n"
     "  /** The zoom of the picture on top of fitting it to the width (1 to 4), and how far it is panned. */\n"
     "  private float baseFit = 1;\n"
     "  private float userZoom = 1;\n"
     "  private float panX;\n"
     "  private float pendingScroll;\n"
     "  private final ScaleGestureDetector scaler;\n"),
    ("              @Override\n              public boolean onDown(MotionEvent e) {\n                return true;\n              }\n",
     "              @Override\n              public boolean onDown(MotionEvent e) {\n                return true;\n              }\n\n"
     "              @Override\n"
     "              public boolean onDoubleTap(MotionEvent e) {\n"
     "                if (render == null) {\n"
     "                  return false;\n"
     "                }\n"
     "                zoomTo(userZoom > 1.01f ? 1 : 2.5f, e.getX(), e.getY());\n"
     "                return true;\n"
     "              }\n\n"
     "              @Override\n"
     "              public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {\n"
     "                if (render == null || userZoom <= 1.001f || resizing != null || Math.abs(distanceX) < Math.abs(distanceY)) {\n"
     "                  return false;\n"
     "                }\n"
     "                panX -= distanceX / density;\n"
     "                requestLayout();\n"
     "                return true;\n"
     "              }\n"),
    ("  void setListener(Listener listener) {\n",
     "  void setListener(Listener listener) {\n"),
    ("      fit = picWidth > available && available > 0 ? available / picWidth : 1;\n"
     "      picLeft = PAD + Math.max(0, (available - picWidth * fit) / 2);\n",
     "      baseFit = picWidth > available && available > 0 ? available / picWidth : 1;\n"
     "      fit = baseFit * userZoom;\n"
     "      float scaledWidth = picWidth * fit;\n"
     "      if (scaledWidth <= available) {\n"
     "        panX = 0;\n"
     "        picLeft = PAD + (available - scaledWidth) / 2;\n"
     "      } else {\n"
     "        panX = Math.max(available - scaledWidth, Math.min(0, panX));\n"
     "        picLeft = PAD + panX;\n"
     "      }\n"),
    ("    if (resizeTouch(event)) {\n      return true;\n    }\n    return gestures.onTouchEvent(event) || super.onTouchEvent(event);\n",
     "    if (resizeTouch(event)) {\n      return true;\n    }\n"
     "    scaler.onTouchEvent(event);\n"
     "    if (scaler.isInProgress() || event.getPointerCount() > 1) {\n"
     "      if (getParent() != null) {\n"
     "        getParent().requestDisallowInterceptTouchEvent(true);\n"
     "      }\n"
     "      return true;\n"
     "    }\n"
     "    return gestures.onTouchEvent(event) || super.onTouchEvent(event);\n"),
    ("    if (drop != null && drop.indicator != null) {\n      fill.setStyle(Paint.Style.FILL);\n",
     GUIDES + "    if (drop != null && drop.indicator != null) {\n      fill.setStyle(Paint.Style.FILL);\n"),
    ("  // ---------------------------------------------------------------- resize handles\n",
     ZOOM + "  // ---------------------------------------------------------------- resize handles\n"),
    ("    d.local = new double[] {(x - box.left) / fit, (y - box.top) / fit, box.width() / fit, box.height() / fit};\n",
     "    d.local = new DropPoint((x - box.left) / fit, (y - box.top) / fit, box.width() / fit, box.height() / fit);\n"
     "    for (LayoutNode child : kids) {\n"
     "      RectF c = bounds.get(child);\n"
     "      if (c != null && child != moving) {\n"
     "        d.local.sibling(\n"
     "            child.id(),\n"
     "            (c.left - box.left) / fit,\n"
     "            (c.top - box.top) / fit,\n"
     "            (c.right - box.left) / fit,\n"
     "            (c.bottom - box.top) / fit);\n"
     "      }\n"
     "    }\n"
     "    d.guides = Constraints.guides(node, moving, d.local);\n"),
])

# The scale detector is built once the gesture detector exists, at the end of the constructor.
edit(CANVAS, [
    ("                if (hit != null && hit.parent() != null) {\n                  pickUp(hit);\n                }\n              }\n            });\n  }\n",
     "                if (hit != null && hit.parent() != null) {\n                  pickUp(hit);\n                }\n              }\n            });\n"
     "    scaler =\n"
     "        new ScaleGestureDetector(\n"
     "            context,\n"
     "            new ScaleGestureDetector.SimpleOnScaleGestureListener() {\n"
     "              @Override\n"
     "              public boolean onScale(ScaleGestureDetector detector) {\n"
     "                if (render == null) {\n"
     "                  return false;\n"
     "                }\n"
     "                zoomTo(userZoom * detector.getScaleFactor(), detector.getFocusX(), detector.getFocusY());\n"
     "                return true;\n"
     "              }\n"
     "            });\n"
     "  }\n"),
])

edit(FRAG, [
    ("import org.codirex.asm.domain.layoutdesigner.CustomWidgets;\n",
     "import org.codirex.asm.domain.layoutdesigner.CustomWidgets;\nimport org.codirex.asm.domain.layoutdesigner.DropPoint;\n"),
    ("  public void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index, @Nullable double[] local) {\n",
     "  public void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index, @Nullable DropPoint local) {\n"),
    ("  public void onMoveNode(int[] from, int[] parentPath, int index, @Nullable double[] local) {\n",
     "  public void onMoveNode(int[] from, int[] parentPath, int index, @Nullable DropPoint local) {\n"),
    ("      apply(LayoutEditor.delete(text, selectedPath), null);\n",
     "      apply(Constraints.delete(text, selectedPath), null);\n"),
])
