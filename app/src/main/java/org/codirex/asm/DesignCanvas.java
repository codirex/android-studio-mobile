package org.codirex.asm;

import android.content.ClipData;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.widget.ScrollView;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.codirex.asm.domain.layoutdesigner.Constraints;
import org.codirex.asm.domain.layoutdesigner.DropPoint;
import org.codirex.asm.domain.layoutdesigner.Guidelines;
import org.codirex.asm.domain.layoutdesigner.LayoutNode;
import org.codirex.asm.domain.layoutdesigner.LayoutParser;
import org.codirex.asm.domain.layoutdesigner.ResizeSnap;
import org.codirex.asm.domain.layoutdesigner.WidgetCatalog;

/**
 * A wireframe of a layout: every view is a box with its name, laid out the way a LinearLayout would
 * (other containers are drawn stacked). It is not the real rendering, since views of the app's own
 * themes and libraries cannot be inflated here, but it is exact about the structure, which is what
 * dragging changes. A tap selects a view, a long press picks it up to move it, and a widget dragged
 * from the palette is dropped between views or into containers. The screen that owns it changes the
 * text (see {@link org.codirex.asm.domain.layoutdesigner.LayoutEditor}) and gives the new tree back.
 */
final class DesignCanvas extends View {

  /** What the owner of the canvas does with the gestures. */
  interface Listener {
    void onSelected(@Nullable int[] path);

    /** {@code local} is where the view was dropped in its parent, with the views next to it. */
    void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index, @Nullable DropPoint local);

    void onMoveNode(int[] from, int[] parentPath, int index, @Nullable DropPoint local);

    /** A handle was dragged: the new size in dp, or -1 for a side that did not change. */
    void onResizeNode(int[] path, float widthDp, float heightDp);

    /** A guideline was dragged: its new position in dp from the start of its parent, and the parent's size. */
    void onMoveGuideline(int[] path, float positionDp, float parentSizeDp);
  }

  /** Where a drop would land: inside {@code parent}, as child number {@code index}. */
  private static final class Drop {
    LayoutNode parent;
    int index;
    RectF indicator;
    /** The drop point in dp from the top-left corner of {@code parent}, and its size. */
    DropPoint local;
    /** The edges the drop snaps to, for a parent that places its children by ties. */
    List<Constraints.Guide> guides = new ArrayList<>();
  }

  private static final float PAD = 8;
  private static final float GAP = 4;
  private static final int ACCENT = 0xFF3DDC84;

  private final float density = getResources().getDisplayMetrics().density;
  private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Map<LayoutNode, RectF> bounds = new IdentityHashMap<>();
  private final GestureDetector gestures;
  private final int textColor;
  private LayoutNode root;
  private int[] selected;
  private Drop drop;
  /** What is being dragged, and where the finger is, for scrolling and for the tick of a new target. */
  private DragPayload lastPayload;
  private float dragX;
  private float dragVisibleY;
  private int scrollDirection;
  private String dropKey = "";
  private LayoutNode resizing;
  private int resizeHandle;
  private RectF resizeStart;
  private RectF resizeNow;
  private float resizeDownX;
  private float resizeDownY;
  /** Where the edge that is being resized snapped to, on each axis, or NaN. */
  private float snapX = Float.NaN;
  private float snapY = Float.NaN;
  /** The guideline that is being dragged, and where its line is. */
  private LayoutNode guiding;
  private float guideNow;
  private final Runnable scroller = this::autoScroll;
  /** How much the picture is shrunk to fit the canvas (1 when it fits), and where it starts. */
  private float fit = 1;
  private float picLeft = PAD;
  /** The zoom of the picture on top of fitting it to the width (1 to 4), and how far it is panned. */
  private float baseFit = 1;
  private float userZoom = 1;
  private float panX;
  private float pendingScroll;
  private final ScaleGestureDetector scaler;
  private Listener listener;
  private float contentHeight;
  private Bitmap render;
  private final Map<String, RectF> real = new java.util.HashMap<>();

  DesignCanvas(Context context) {
    super(context);
    TypedArray a = context.obtainStyledAttributes(new int[] {android.R.attr.textColorPrimary});
    textColor = a.getColor(0, 0xFF888888);
    a.recycle();
    stroke.setStyle(Paint.Style.STROKE);
    text.setTextSize(11);
    gestures =
        new GestureDetector(
            context,
            new GestureDetector.SimpleOnGestureListener() {
              @Override
              public boolean onDown(MotionEvent e) {
                return true;
              }

              @Override
              public boolean onDoubleTap(MotionEvent e) {
                if (render == null) {
                  return false;
                }
                zoomTo(userZoom > 1.01f ? 1 : 2.5f, e.getX(), e.getY());
                return true;
              }

              @Override
              public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
                if (render == null || userZoom <= 1.001f || resizing != null || Math.abs(distanceX) < Math.abs(distanceY)) {
                  return false;
                }
                panX -= distanceX / density;
                requestLayout();
                return true;
              }

              @Override
              public boolean onSingleTapUp(MotionEvent e) {
                LayoutNode hit = hitTest(e.getX(), e.getY(), null);
                selected = hit == null ? null : hit.path();
                invalidate();
                if (listener != null) {
                  listener.onSelected(selected);
                }
                return true;
              }

              @Override
              public void onLongPress(MotionEvent e) {
                LayoutNode hit = hitTest(e.getX(), e.getY(), null);
                if (hit != null && hit.parent() != null) {
                  pickUp(hit);
                }
              }
            });
    scaler =
        new ScaleGestureDetector(
            context,
            new ScaleGestureDetector.SimpleOnScaleGestureListener() {
              @Override
              public boolean onScale(ScaleGestureDetector detector) {
                if (render == null) {
                  return false;
                }
                zoomTo(userZoom * detector.getScaleFactor(), detector.getFocusX(), detector.getFocusY());
                return true;
              }
            });
  }

  void setListener(Listener listener) {
    this.listener = listener;
  }

  /** Shows a tree; {@code selectedPath} keeps the selection after an edit (null for none). */
  void setTree(@Nullable LayoutNode root, @Nullable int[] selectedPath) {
    this.root = root;
    this.selected = root != null && selectedPath != null && LayoutParser.find(root, selectedPath) != null
        ? selectedPath
        : null;
    requestLayout();
    invalidate();
  }

  /**
   * Shows the real rendering of the layout instead of the boxes (ADR-0040). {@code rectsPx} holds
   * the rectangle of each view in pixels of the bitmap, by path (see {@code Arrays.toString}); the
   * boxes are still used for what has none. Null brings the wireframe back.
   */
  void setRender(@Nullable Bitmap bitmap, @Nullable Map<String, RectF> rectsPx) {
    render = bitmap;
    real.clear();
    if (bitmap != null && rectsPx != null) {
      real.putAll(rectsPx);
    }
    requestLayout();
    invalidate();
  }

  boolean hasRender() {
    return render != null;
  }

  /** The width of the screen to render, in dp, for the current size of the canvas. */
  int renderWidthDp() {
    float width = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
    return Math.max(200, (int) (width / density - 2 * PAD));
  }

  private void placeReal(LayoutNode node, RectF fallback) {
    RectF px = real.get(Arrays.toString(node.path()));
    RectF box =
        px == null
            ? fallback
            : new RectF(
                px.left / density * fit + picLeft,
                px.top / density * fit + PAD,
                px.right / density * fit + picLeft,
                px.bottom / density * fit + PAD);
    bounds.put(node, box);
    for (LayoutNode child : node.children()) {
      placeReal(child, box);
    }
  }

  @Override
  protected void onMeasure(int widthSpec, int heightSpec) {
    int width = MeasureSpec.getSize(widthSpec);
    bounds.clear();
    contentHeight = 0;
    if (root != null && render != null) {
      float picWidth = render.getWidth() / density;
      float available = width / density - 2 * PAD;
      baseFit = picWidth > available && available > 0 ? available / picWidth : 1;
      fit = baseFit * userZoom;
      float scaledWidth = picWidth * fit;
      if (scaledWidth <= available) {
        panX = 0;
        picLeft = PAD + (available - scaledWidth) / 2;
      } else {
        panX = Math.max(available - scaledWidth, Math.min(0, panX));
        picLeft = PAD + panX;
      }
      float h = render.getHeight() / density * fit;
      placeReal(root, new RectF(picLeft, PAD, picLeft + picWidth * fit, PAD + h));
      contentHeight = h + 2 * PAD;
    } else if (root != null) {
      fit = 1;
      picLeft = PAD;
      float w = width / density - 2 * PAD;
      float h = height(root, w);
      place(root, PAD, PAD, w, h);
      contentHeight = h + 2 * PAD;
    }
    int minHeight = MeasureSpec.getMode(heightSpec) == MeasureSpec.UNSPECIFIED ? 0 : MeasureSpec.getSize(heightSpec);
    setMeasuredDimension(width, Math.max((int) (contentHeight * density), minHeight));
  }

  // ---------------------------------------------------------------- sizes (dp)

  private boolean horizontal(LayoutNode node) {
    return node.simpleName().equals("LinearLayout") && "horizontal".equals(node.attr("android:orientation"));
  }

  private float fixed(String value) {
    if (value == null) {
      return -1;
    }
    try {
      if (value.endsWith("dp") || value.endsWith("dip")) {
        return Float.parseFloat(value.substring(0, value.indexOf('d')));
      }
      if (value.endsWith("px")) {
        return Float.parseFloat(value.substring(0, value.length() - 2)) / density;
      }
    } catch (NumberFormatException e) {
      return -1;
    }
    return -1;
  }

  private String label(LayoutNode node) {
    String t = node.attr("android:text");
    if (t == null) {
      t = node.attr("android:hint");
    }
    return t == null || t.startsWith("@") ? node.simpleName() : t;
  }

  private float leafWidth(LayoutNode node) {
    switch (node.simpleName()) {
      case "ImageView":
      case "ImageButton":
        return 64;
      case "ProgressBar":
        return 48;
      case "SeekBar":
        return 160;
      case "View":
        return 48;
      default:
        return Math.max(56, 16 + 7 * label(node).length());
    }
  }

  private float leafHeight(LayoutNode node) {
    switch (node.simpleName()) {
      case "ImageView":
      case "ImageButton":
        return 64;
      case "Button":
      case "MaterialButton":
        return 44;
      case "EditText":
      case "Spinner":
      case "ProgressBar":
        return 48;
      case "TextView":
        return 24;
      case "SeekBar":
        return 32;
      case "RecyclerView":
        return 120;
      case "View":
        return 6;
      default:
        return 40;
    }
  }

  /** The width a wrap_content view asks for. */
  private float natural(LayoutNode node) {
    if (!node.isContainer()) {
      return leafWidth(node);
    }
    float sum = 0;
    float max = 0;
    for (LayoutNode child : node.children()) {
      float cw = widthOf(child, 0);
      sum += cw;
      max = Math.max(max, cw);
    }
    float inner = horizontal(node) ? sum + GAP * Math.max(0, node.children().size() - 1) : max;
    return Math.max(96, inner + 2 * PAD);
  }

  private float widthOf(LayoutNode node, float available) {
    String value = node.attr("android:layout_width");
    float dp = fixed(value);
    if (dp >= 0) {
      return dp;
    }
    if ("match_parent".equals(value) || "fill_parent".equals(value)) {
      return available;
    }
    float n = natural(node);
    return available > 0 ? Math.min(n, available) : n;
  }

  private float height(LayoutNode node, float width) {
    String value = node.attr("android:layout_height");
    float dp = fixed(value);
    if (dp >= 0) {
      return Math.max(dp, 4);
    }
    if (!node.isContainer()) {
      return leafHeight(node);
    }
    float inner = width - 2 * PAD;
    float sum = 0;
    float max = 0;
    for (LayoutNode child : node.children()) {
      float ch = height(child, widthOf(child, inner));
      sum += ch;
      max = Math.max(max, ch);
    }
    int count = node.children().size();
    float content = count == 0 ? 48 : horizontal(node) ? max : sum + GAP * (count - 1);
    float h = content + 2 * PAD;
    if (node == root && "match_parent".equals(value) && getParent() != null) {
      h = Math.max(h, 320);
    }
    return h;
  }

  private void place(LayoutNode node, float x, float y, float w, float h) {
    bounds.put(node, new RectF(x, y, x + w, y + h));
    if (!node.isContainer()) {
      return;
    }
    float inner = w - 2 * PAD;
    float cursorX = x + PAD;
    float cursorY = y + PAD;
    boolean row = horizontal(node);
    for (LayoutNode child : node.children()) {
      if (Guidelines.isGuideline(child)) {
        place(child, cursorX, cursorY, 0, 0);
        continue;
      }
      float available = row ? Math.max(40, x + w - PAD - cursorX) : inner;
      float cw = widthOf(child, available);
      float ch = height(child, cw);
      place(child, cursorX, cursorY, cw, ch);
      if (row) {
        cursorX += cw + GAP;
      } else {
        cursorY += ch + GAP;
      }
    }
  }

  // ---------------------------------------------------------------- drawing

  @Override
  protected void onDraw(Canvas canvas) {
    if (root == null) {
      return;
    }
    alignGuidelines(root);
    canvas.save();
    canvas.scale(density, density);
    if (render != null) {
      RectF screen =
          new RectF(
              picLeft,
              PAD,
              picLeft + render.getWidth() / density * fit,
              PAD + render.getHeight() / density * fit);
      canvas.drawBitmap(render, null, screen, null);
      stroke.setStyle(Paint.Style.STROKE);
      stroke.setStrokeWidth(2);
      stroke.setColor(0xFF6B7280);
      canvas.drawRoundRect(screen, 12, 12, stroke);
      drawGuidelines(canvas, root);
      drawSelection(canvas);
    } else {
      draw(canvas, root, 0);
    }
    if (drop != null && drop.parent != null) {
      RectF box = bounds.get(drop.parent);
      if (box != null) {
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0x223DDC84);
        canvas.drawRoundRect(box, 4, 4, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.5f);
        stroke.setColor(ACCENT);
        canvas.drawRoundRect(box, 4, 4, stroke);
      }
    }
    if (drop != null && drop.parent != null && !drop.guides.isEmpty()) {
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
    if (drop != null && drop.indicator != null) {
      fill.setStyle(Paint.Style.FILL);
      fill.setColor(ACCENT);
      canvas.drawRoundRect(drop.indicator, 2, 2, fill);
    }
    drawHandles(canvas);
    canvas.restore();
  }

  private void drawSelection(Canvas canvas) {
    LayoutNode node = selected == null ? null : LayoutParser.find(root, selected);
    RectF r = node == null ? null : bounds.get(node);
    if (r != null) {
      stroke.setStrokeWidth(2.5f);
      stroke.setColor(ACCENT);
      canvas.drawRoundRect(r, 2, 2, stroke);
    }
  }

  private void draw(Canvas canvas, LayoutNode node, int depth) {
    RectF r = bounds.get(node);
    if (r == null) {
      return;
    }
    if (Guidelines.isGuideline(node)) {
      drawGuideline(canvas, node, r);
      return;
    }
    boolean isSelected = selected != null && Arrays.equals(selected, node.path());
    fill.setStyle(Paint.Style.FILL);
    fill.setColor(node.isContainer() ? (0x14000000 | (textColor & 0x00FFFFFF)) : (0x22000000 | (textColor & 0x00FFFFFF)));
    canvas.drawRoundRect(r, 4, 4, fill);
    stroke.setStrokeWidth(isSelected ? 2.5f : 1);
    stroke.setColor(isSelected ? ACCENT : (0x66000000 | (textColor & 0x00FFFFFF)));
    canvas.drawRoundRect(r, 4, 4, stroke);
    text.setColor(textColor);
    String name = node.isContainer() ? node.simpleName() + (horizontal(node) ? "  ↔" : "") : label(node);
    float tx = r.left + 6;
    float ty = node.isContainer() ? r.top + 13 : r.centerY() + 4;
    canvas.save();
    canvas.clipRect(r.left + 2, r.top, r.right - 2, r.bottom);
    canvas.drawText(name, tx, ty, text);
    canvas.restore();
    if (node.isContainer() && node.children().isEmpty()) {
      text.setColor(0x99000000 | (textColor & 0x00FFFFFF));
      canvas.drawText(getContext().getString(R.string.designer_drop_here), r.left + 6, r.centerY() + 10, text);
    }
    for (LayoutNode child : node.children()) {
      draw(canvas, child, depth + 1);
    }
  }

  // ---------------------------------------------------------------- guidelines

  /**
   * A guideline has no box of its own: its bounds become a strip along the line, in its parent, so
   * that it can be seen, picked and dragged.
   */
  private void alignGuidelines(LayoutNode node) {
    RectF parent = bounds.get(node);
    for (LayoutNode child : node.children()) {
      if (parent != null && Guidelines.isGuideline(child)) {
        boolean vertical = Guidelines.vertical(child);
        float origin = vertical ? parent.left : parent.top;
        float at;
        if (child == guiding) {
          at = guideNow;
        } else {
          double position = Guidelines.position(child, (vertical ? parent.width() : parent.height()) / fit);
          at = Double.isNaN(position) ? Float.NaN : origin + (float) position * fit;
        }
        if (!Float.isNaN(at)) {
          bounds.put(
              child,
              vertical
                  ? new RectF(at - GUIDE_HIT, parent.top, at + GUIDE_HIT, parent.bottom)
                  : new RectF(parent.left, at - GUIDE_HIT, parent.right, at + GUIDE_HIT));
        }
      }
      alignGuidelines(child);
    }
  }

  private void drawGuidelines(Canvas canvas, LayoutNode node) {
    for (LayoutNode child : node.children()) {
      RectF r = Guidelines.isGuideline(child) ? bounds.get(child) : null;
      if (r != null) {
        drawGuideline(canvas, child, r);
      }
      drawGuidelines(canvas, child);
    }
  }

  /** A dashed line with the position written at its start. */
  private void drawGuideline(Canvas canvas, LayoutNode node, RectF r) {
    boolean vertical = Guidelines.vertical(node);
    boolean isSelected = selected != null && Arrays.equals(selected, node.path());
    int color = isSelected ? ACCENT : 0xFF00ACC1;
    float cx = r.centerX();
    float cy = r.centerY();
    stroke.setStyle(Paint.Style.STROKE);
    stroke.setStrokeWidth(isSelected ? 2.5f : 1.5f);
    stroke.setColor(color);
    stroke.setPathEffect(new DashPathEffect(new float[] {8, 5}, 0));
    if (vertical) {
      canvas.drawLine(cx, r.top, cx, r.bottom, stroke);
    } else {
      canvas.drawLine(r.left, cy, r.right, cy, stroke);
    }
    stroke.setPathEffect(null);
    String percent = node.attr("app:layout_constraintGuide_percent");
    String begin = node.attr("app:layout_constraintGuide_begin");
    String end = node.attr("app:layout_constraintGuide_end");
    String label = percent != null ? percentLabel(percent) : begin != null ? begin : end != null ? "\u2190 " + end : "";
    text.setColor(color);
    canvas.drawText(label, vertical ? cx + 4 : r.left + 4, vertical ? r.top + 12 : cy - 4, text);
  }

  private static String percentLabel(String percent) {
    try {
      return Math.round(Double.parseDouble(percent.trim()) * 100) + "%";
    } catch (NumberFormatException e) {
      return percent;
    }
  }

  /** Takes the gestures that start on the selected guideline, and gives its new position on release. */
  private boolean guidelineTouch(MotionEvent e) {
    float x = e.getX() / density;
    float y = e.getY() / density;
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        LayoutNode node = selectedNode();
        RectF box = node != null && Guidelines.isGuideline(node) ? bounds.get(node) : null;
        if (box == null || !box.contains(x, y)) {
          return false;
        }
        guiding = node;
        guideNow = Guidelines.vertical(node) ? box.centerX() : box.centerY();
        if (getParent() != null) {
          getParent().requestDisallowInterceptTouchEvent(true);
        }
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        invalidate();
        return true;
      case MotionEvent.ACTION_MOVE:
        if (guiding == null) {
          return false;
        }
        RectF area = guiding.parent() == null ? null : bounds.get(guiding.parent());
        if (area != null) {
          boolean vertical = Guidelines.vertical(guiding);
          float value = vertical ? x : y;
          guideNow = Math.max(vertical ? area.left : area.top, Math.min(vertical ? area.right : area.bottom, value));
        }
        invalidate();
        return true;
      case MotionEvent.ACTION_UP:
        if (guiding == null) {
          return false;
        }
        LayoutNode done = guiding;
        float at = guideNow;
        guiding = null;
        RectF parent = done.parent() == null ? null : bounds.get(done.parent());
        if (parent != null && listener != null) {
          boolean vertical = Guidelines.vertical(done);
          float origin = vertical ? parent.left : parent.top;
          float size = vertical ? parent.width() : parent.height();
          listener.onMoveGuideline(done.path(), (at - origin) / fit, size / fit);
        }
        invalidate();
        return true;
      case MotionEvent.ACTION_CANCEL:
        if (guiding == null) {
          return false;
        }
        guiding = null;
        invalidate();
        return true;
      default:
        return false;
    }
  }

  // ---------------------------------------------------------------- zoom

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

  // ---------------------------------------------------------------- resize handles

  private static final int HANDLE_NONE = 0;
  private static final int HANDLE_RIGHT = 1;
  private static final int HANDLE_BOTTOM = 2;
  private static final int HANDLE_CORNER = 3;
  private static final float HANDLE_RADIUS = 6;
  private static final float HANDLE_TOUCH = 22;
  private static final float MIN_SIZE = 16;
  /** How close a dragged edge has to be to the edge or the size of another view to snap to it. */
  private static final float SNAP_TOLERANCE = 6;
  /** Half the width of the strip along a guideline that picks it up. */
  private static final float GUIDE_HIT = 10;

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
        RectF box = node == null || node.parent() == null || Guidelines.isGuideline(node) ? null : bounds.get(node);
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
        snapX = Float.NaN;
        snapY = Float.NaN;
        if (resizeHandle != HANDLE_BOTTOM) {
          resizeNow.right = Math.max(resizeStart.left + min, resizeStart.right + x - resizeDownX);
          ResizeSnap.Result across =
              ResizeSnap.snap(
                  resizeStart.left,
                  resizeNow.width(),
                  snapEdges(resizing, true),
                  snapSizes(resizing, true),
                  SNAP_TOLERANCE);
          if (across.snapped) {
            resizeNow.right = Math.max(resizeStart.left + min, resizeStart.left + (float) across.size);
            snapX = Double.isNaN(across.edge) ? Float.NaN : (float) across.edge;
          }
        }
        if (resizeHandle != HANDLE_RIGHT) {
          resizeNow.bottom = Math.max(resizeStart.top + min, resizeStart.bottom + y - resizeDownY);
          ResizeSnap.Result down =
              ResizeSnap.snap(
                  resizeStart.top,
                  resizeNow.height(),
                  snapEdges(resizing, false),
                  snapSizes(resizing, false),
                  SNAP_TOLERANCE);
          if (down.snapped) {
            resizeNow.bottom = Math.max(resizeStart.top + min, resizeStart.top + (float) down.size);
            snapY = Double.isNaN(down.edge) ? Float.NaN : (float) down.edge;
          }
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

  /** The edges of the other views in the parent, on one axis: where they start and end, and where a guideline lies. */
  private double[] snapEdges(LayoutNode node, boolean horizontal) {
    List<Double> out = new ArrayList<>();
    RectF parent = node.parent() == null ? null : bounds.get(node.parent());
    if (parent != null) {
      out.add((double) (horizontal ? parent.right : parent.bottom));
    }
    if (node.parent() != null) {
      for (LayoutNode sibling : node.parent().children()) {
        RectF b = sibling == node ? null : bounds.get(sibling);
        if (b == null) {
          continue;
        }
        if (Guidelines.isGuideline(sibling)) {
          boolean vertical = Guidelines.vertical(sibling);
          if (vertical == horizontal) {
            out.add((double) (vertical ? b.centerX() : b.centerY()));
          }
        } else {
          out.add((double) (horizontal ? b.left : b.top));
          out.add((double) (horizontal ? b.right : b.bottom));
        }
      }
    }
    return toArray(out);
  }

  /** The widths or heights of the other views in the parent. */
  private double[] snapSizes(LayoutNode node, boolean horizontal) {
    List<Double> out = new ArrayList<>();
    if (node.parent() != null) {
      for (LayoutNode sibling : node.parent().children()) {
        RectF b = sibling == node || Guidelines.isGuideline(sibling) ? null : bounds.get(sibling);
        if (b != null) {
          out.add((double) (horizontal ? b.width() : b.height()));
        }
      }
    }
    return toArray(out);
  }

  private static double[] toArray(List<Double> values) {
    double[] out = new double[values.size()];
    for (int i = 0; i < out.length; i++) {
      out[i] = values.get(i);
    }
    return out;
  }

  private void endResize() {
    snapX = Float.NaN;
    snapY = Float.NaN;
    resizing = null;
    resizeHandle = HANDLE_NONE;
    resizeStart = null;
    resizeNow = null;
    invalidate();
  }

  /** The handles of the selected view, and while one is dragged the new outline with its size. */
  private void drawHandles(Canvas canvas) {
    LayoutNode node = selectedNode();
    if (node == null || node.parent() == null || Guidelines.isGuideline(node)) {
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
      RectF area = bounds.get(node.parent());
      if (area != null && (!Float.isNaN(snapX) || !Float.isNaN(snapY))) {
        stroke.setStrokeWidth(1);
        stroke.setColor(0xFFFF4081);
        stroke.setPathEffect(new DashPathEffect(new float[] {4, 3}, 0));
        if (!Float.isNaN(snapX)) {
          canvas.drawLine(snapX, area.top, snapX, area.bottom, stroke);
        }
        if (!Float.isNaN(snapY)) {
          canvas.drawLine(area.left, snapY, area.right, snapY, stroke);
        }
        stroke.setPathEffect(null);
      }
      text.setColor(ACCENT);
      canvas.drawText(Math.round(r.width() / fit) + " \u00d7 " + Math.round(r.height() / fit) + " dp", r.left, Math.max(12, r.top - 5), text);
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

  // ---------------------------------------------------------------- touch and drag

  @Override
  public boolean onTouchEvent(MotionEvent event) {
    if (guidelineTouch(event) || resizeTouch(event)) {
      return true;
    }
    scaler.onTouchEvent(event);
    if (scaler.isInProgress() || event.getPointerCount() > 1) {
      if (getParent() != null) {
        getParent().requestDisallowInterceptTouchEvent(true);
      }
      return true;
    }
    return gestures.onTouchEvent(event) || super.onTouchEvent(event);
  }

  /** The deepest view under the point (in pixels), ignoring {@code skip} and what is inside it. */
  @Nullable
  private LayoutNode hitTest(float px, float py, @Nullable LayoutNode skip) {
    return root == null ? null : hit(root, px / density, py / density, skip);
  }

  private LayoutNode hit(LayoutNode node, float x, float y, @Nullable LayoutNode skip) {
    RectF r = bounds.get(node);
    if (node == skip || r == null || !r.contains(x, y)) {
      return null;
    }
    for (int i = node.children().size() - 1; i >= 0; i--) {
      LayoutNode found = hit(node.children().get(i), x, y, skip);
      if (found != null) {
        return found;
      }
    }
    return node;
  }

  private void pickUp(final LayoutNode node) {
    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    final String label = node.simpleName();
    final float scale = density;
    View.DragShadowBuilder shadow =
        new View.DragShadowBuilder(this) {
          @Override
          public void onProvideShadowMetrics(Point size, Point touch) {
            size.set((int) (120 * scale), (int) (32 * scale));
            touch.set(size.x / 2, size.y / 2);
          }

          @Override
          public void onDrawShadow(Canvas canvas) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xCC3DDC84);
            canvas.drawRoundRect(0, 0, 120 * scale, 32 * scale, 8 * scale, 8 * scale, p);
            p.setColor(0xFF000000);
            p.setTextSize(13 * scale);
            canvas.drawText(label, 10 * scale, 21 * scale, p);
          }
        };
    startDragAndDrop(ClipData.newPlainText("view", label), shadow, new DragPayload(null, node.path()), 0);
  }

  /** What a drag carries: a widget from the palette, or the path of a view that is being moved. */
  static final class DragPayload {
    final WidgetCatalog.Widget widget;
    final int[] path;

    DragPayload(WidgetCatalog.Widget widget, int[] path) {
      this.widget = widget;
      this.path = path;
    }
  }

  @Override
  public boolean onDragEvent(DragEvent event) {
    Object state = event.getLocalState();
    if (!(state instanceof DragPayload)) {
      return false;
    }
    DragPayload payload = (DragPayload) state;
    switch (event.getAction()) {
      case DragEvent.ACTION_DRAG_STARTED:
        return root != null;
      case DragEvent.ACTION_DRAG_ENTERED:
      case DragEvent.ACTION_DRAG_LOCATION:
        lastPayload = payload;
        dragX = event.getX();
        dragVisibleY = event.getY() - scrolled();
        setDrop(findDrop(event.getX(), event.getY(), payload));
        updateAutoScroll();
        return true;
      case DragEvent.ACTION_DROP:
        stopAutoScroll();
        Drop target = findDrop(event.getX(), event.getY(), payload);
        setDrop(null);
        if (target == null || listener == null) {
          return false;
        }
        if (payload.widget != null) {
          listener.onDropWidget(payload.widget, target.parent.path(), target.index, target.local);
        } else {
          listener.onMoveNode(payload.path, target.parent.path(), target.index, target.local);
        }
        return true;
      case DragEvent.ACTION_DRAG_EXITED:
      case DragEvent.ACTION_DRAG_ENDED:
        stopAutoScroll();
        setDrop(null);
        return true;
      default:
        return true;
    }
  }

  @Nullable
  private ScrollView scrollParent() {
    return getParent() instanceof ScrollView ? (ScrollView) getParent() : null;
  }

  private int scrolled() {
    ScrollView scroll = scrollParent();
    return scroll == null ? 0 : scroll.getScrollY();
  }

  /** Shows where the drop would land, with a tick each time the target changes. */
  private void setDrop(@Nullable Drop next) {
    String key = next == null ? "" : Arrays.toString(next.parent.path()) + "@" + next.index;
    if (!key.equals(dropKey)) {
      dropKey = key;
      if (next != null) {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
      }
    }
    drop = next;
    invalidate();
  }

  /** Scrolls the page while the dragged view is held near its top or bottom edge. */
  private void updateAutoScroll() {
    ScrollView scroll = scrollParent();
    if (scroll == null) {
      scrollDirection = 0;
      return;
    }
    float edge = 72 * density;
    int next = dragVisibleY < edge ? -1 : dragVisibleY > scroll.getHeight() - edge ? 1 : 0;
    boolean start = next != 0 && scrollDirection == 0;
    scrollDirection = next;
    if (start) {
      postOnAnimation(scroller);
    }
  }

  private void autoScroll() {
    ScrollView scroll = scrollParent();
    if (scrollDirection == 0 || scroll == null || lastPayload == null) {
      return;
    }
    float edge = 72 * density;
    float depth = scrollDirection < 0 ? edge - dragVisibleY : dragVisibleY - (scroll.getHeight() - edge);
    float speed = 2 + 14 * Math.min(1f, Math.max(0f, depth / edge));
    scroll.scrollBy(0, Math.round(speed * density) * scrollDirection);
    setDrop(findDrop(dragX, dragVisibleY + scroll.getScrollY(), lastPayload));
    postOnAnimation(scroller);
  }

  private void stopAutoScroll() {
    scrollDirection = 0;
    removeCallbacks(scroller);
    lastPayload = null;
  }

  @Nullable
  private Drop findDrop(float px, float py, DragPayload payload) {
    if (root == null) {
      return null;
    }
    float x = px / density;
    float y = py / density;
    LayoutNode moving = payload.widget == null ? LayoutParser.find(root, payload.path) : null;
    LayoutNode node = hit(root, x, y, moving);
    if (node == null) {
      node = root;
    }
    // Near the border of a nested container the drop belongs to its parent, so that the gaps between
    // siblings can be reached.
    RectF r = bounds.get(node);
    if (node.isContainer() && node.parent() != null && r != null) {
      RectF inner = new RectF(r.left + 12, r.top + 12, r.right - 12, r.bottom - 12);
      if (!inner.contains(x, y)) {
        node = node.parent();
      }
    }
    if (!node.isContainer()) {
      node = node.parent() == null ? root : node.parent();
    }
    if (moving != null && moving.contains(node)) {
      return null;
    }
    Drop d = new Drop();
    d.parent = node;
    boolean row = horizontal(node);
    List<LayoutNode> kids = new ArrayList<>(node.children());
    int index = 0;
    for (LayoutNode child : kids) {
      RectF c = bounds.get(child);
      if (c != null && (row ? c.centerX() < x : c.centerY() < y)) {
        index++;
      }
    }
    d.index = index;
    RectF box = bounds.get(node);
    if (box == null) {
      return null;
    }
    d.local = new DropPoint((x - box.left) / fit, (y - box.top) / fit, box.width() / fit, box.height() / fit);
    for (LayoutNode child : kids) {
      RectF c = bounds.get(child);
      if (c != null && child != moving) {
        d.local.sibling(
            child.id(),
            (c.left - box.left) / fit,
            (c.top - box.top) / fit,
            (c.right - box.left) / fit,
            (c.bottom - box.top) / fit);
      }
    }
    d.guides = Constraints.guides(node, moving, d.local);
    if (kids.isEmpty()) {
      d.indicator = new RectF(box.left + PAD, box.top + PAD, box.right - PAD, box.bottom - PAD);
      d.indicator = new RectF(d.indicator.left, d.indicator.centerY() - 1.5f, d.indicator.right, d.indicator.centerY() + 1.5f);
    } else if (index < kids.size()) {
      RectF c = bounds.get(kids.get(index));
      d.indicator = row
          ? new RectF(c.left - 3, c.top, c.left, c.bottom)
          : new RectF(c.left, c.top - 3, c.right, c.top);
    } else {
      RectF c = bounds.get(kids.get(kids.size() - 1));
      d.indicator = row
          ? new RectF(c.right, c.top, c.right + 3, c.bottom)
          : new RectF(c.left, c.bottom, c.right, c.bottom + 3);
    }
    return d;
  }
}
