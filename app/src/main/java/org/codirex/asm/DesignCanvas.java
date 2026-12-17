package org.codirex.asm;

import android.content.ClipData;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RectF;
import android.view.DragEvent;
import android.view.GestureDetector;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ScrollView;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.codirex.asm.domain.layoutdesigner.LayoutNode;
import org.codirex.asm.domain.layoutdesigner.LayoutParser;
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

    void onDropWidget(WidgetCatalog.Widget widget, int[] parentPath, int index);

    void onMoveNode(int[] from, int[] parentPath, int index);
  }

  /** Where a drop would land: inside {@code parent}, as child number {@code index}. */
  private static final class Drop {
    LayoutNode parent;
    int index;
    RectF indicator;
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
  private final Runnable scroller = this::autoScroll;
  /** How much the picture is shrunk to fit the canvas (1 when it fits), and where it starts. */
  private float fit = 1;
  private float picLeft = PAD;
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
    text.setTextSize(11 * density);
    gestures =
        new GestureDetector(
            context,
            new GestureDetector.SimpleOnGestureListener() {
              @Override
              public boolean onDown(MotionEvent e) {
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
      fit = picWidth > available && available > 0 ? available / picWidth : 1;
      picLeft = PAD + Math.max(0, (available - picWidth * fit) / 2);
      float h = render.getHeight() / density * fit;
      placeReal(root, new RectF(picLeft, PAD, picLeft + picWidth * fit, PAD + h));
      contentHeight = h + 2 * PAD;
    } else if (root != null) {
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
    if (drop != null && drop.indicator != null) {
      fill.setStyle(Paint.Style.FILL);
      fill.setColor(ACCENT);
      canvas.drawRoundRect(drop.indicator, 2, 2, fill);
    }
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

  // ---------------------------------------------------------------- touch and drag

  @Override
  public boolean onTouchEvent(MotionEvent event) {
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
          listener.onDropWidget(payload.widget, target.parent.path(), target.index);
        } else {
          listener.onMoveNode(payload.path, target.parent.path(), target.index);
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
