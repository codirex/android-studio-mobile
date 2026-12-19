import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


CANVAS = "app/src/main/java/org/codirex/asm/DesignCanvas.java"
FRAGMENT = "app/src/main/java/org/codirex/asm/DesignerFragment.java"

edit(CANVAS, [
    ("import org.codirex.asm.domain.layoutdesigner.DropPoint;\n",
     "import org.codirex.asm.domain.layoutdesigner.DropPoint;\nimport org.codirex.asm.domain.layoutdesigner.Guidelines;\n"),
    ("import org.codirex.asm.domain.layoutdesigner.LayoutParser;\n",
     "import org.codirex.asm.domain.layoutdesigner.LayoutParser;\nimport org.codirex.asm.domain.layoutdesigner.ResizeSnap;\n"),
    ("    void onResizeNode(int[] path, float widthDp, float heightDp);\n  }\n",
     "    void onResizeNode(int[] path, float widthDp, float heightDp);\n\n"
     "    /** A guideline was dragged: its new position in dp from the start of its parent, and the parent's size. */\n"
     "    void onMoveGuideline(int[] path, float positionDp, float parentSizeDp);\n  }\n"),
    ("  private static final float MIN_SIZE = 16;\n",
     "  private static final float MIN_SIZE = 16;\n"
     "  /** How close a dragged edge has to be to the edge or the size of another view to snap to it. */\n"
     "  private static final float SNAP_TOLERANCE = 6;\n"
     "  /** Half the width of the strip along a guideline that picks it up. */\n"
     "  private static final float GUIDE_HIT = 10;\n"),
    ("  private float resizeDownY;\n",
     "  private float resizeDownY;\n"
     "  /** Where the edge that is being resized snapped to, on each axis, or NaN. */\n"
     "  private float snapX = Float.NaN;\n"
     "  private float snapY = Float.NaN;\n"
     "  /** The guideline that is being dragged, and where its line is. */\n"
     "  private LayoutNode guiding;\n"
     "  private float guideNow;\n"),
    # a guideline takes no room in the wireframe
    ("    for (LayoutNode child : node.children()) {\n      float available = row ? Math.max(40, x + w - PAD - cursorX) : inner;\n",
     "    for (LayoutNode child : node.children()) {\n"
     "      if (Guidelines.isGuideline(child)) {\n"
     "        place(child, cursorX, cursorY, 0, 0);\n"
     "        continue;\n"
     "      }\n"
     "      float available = row ? Math.max(40, x + w - PAD - cursorX) : inner;\n"),
    ("  protected void onDraw(Canvas canvas) {\n    if (root == null) {\n      return;\n    }\n",
     "  protected void onDraw(Canvas canvas) {\n    if (root == null) {\n      return;\n    }\n    alignGuidelines(root);\n"),
    ("      canvas.drawRoundRect(screen, 12, 12, stroke);\n      drawSelection(canvas);\n",
     "      canvas.drawRoundRect(screen, 12, 12, stroke);\n      drawGuidelines(canvas, root);\n      drawSelection(canvas);\n"),
    ("    boolean isSelected = selected != null && Arrays.equals(selected, node.path());\n    fill.setStyle(Paint.Style.FILL);\n    fill.setColor(node.isContainer()",
     "    if (Guidelines.isGuideline(node)) {\n      drawGuideline(canvas, node, r);\n      return;\n    }\n"
     "    boolean isSelected = selected != null && Arrays.equals(selected, node.path());\n    fill.setStyle(Paint.Style.FILL);\n    fill.setColor(node.isContainer()"),
    ("  // ---------------------------------------------------------------- zoom\n",
     """  // ---------------------------------------------------------------- guidelines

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
    String label = percent != null ? percentLabel(percent) : begin != null ? begin : end != null ? "\\u2190 " + end : "";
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
"""),
    # resize: no handles for a guideline, and snapping
    ("        RectF box = node == null || node.parent() == null ? null : bounds.get(node);\n        int handle",
     "        RectF box = node == null || node.parent() == null || Guidelines.isGuideline(node) ? null : bounds.get(node);\n        int handle"),
    ("        if (resizeHandle != HANDLE_BOTTOM) {\n          resizeNow.right = Math.max(resizeStart.left + min, resizeStart.right + x - resizeDownX);\n        }\n        if (resizeHandle != HANDLE_RIGHT) {\n          resizeNow.bottom = Math.max(resizeStart.top + min, resizeStart.bottom + y - resizeDownY);\n        }\n",
     """        snapX = Float.NaN;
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
"""),
    ("  private void endResize() {\n    resizing = null;\n",
     """  /** The edges of the other views in the parent, on one axis: where they start and end, and where a guideline lies. */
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
"""),
    ("    LayoutNode node = selectedNode();\n    if (node == null || node.parent() == null) {\n      return;\n    }\n    RectF r = resizing == node",
     "    LayoutNode node = selectedNode();\n    if (node == null || node.parent() == null || Guidelines.isGuideline(node)) {\n      return;\n    }\n    RectF r = resizing == node"),
    ("      stroke.setPathEffect(null);\n      text.setColor(ACCENT);\n      canvas.drawText(Math.round(r.width() / fit)",
     """      stroke.setPathEffect(null);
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
      canvas.drawText(Math.round(r.width() / fit)"""),
    ("    if (resizeTouch(event)) {\n      return true;\n    }\n",
     "    if (guidelineTouch(event) || resizeTouch(event)) {\n      return true;\n    }\n"),
])

edit(FRAGMENT, [
    ("import org.codirex.asm.domain.layoutdesigner.Constraints;\n",
     "import org.codirex.asm.domain.layoutdesigner.ConstraintActions;\nimport org.codirex.asm.domain.layoutdesigner.Constraints;\n"),
    ("import org.codirex.asm.domain.layoutdesigner.DropPoint;\n",
     "import org.codirex.asm.domain.layoutdesigner.DropPoint;\nimport org.codirex.asm.domain.layoutdesigner.Guidelines;\n"),
    ("  @Override\n  public void onResizeNode(int[] path, float widthDp, float heightDp) {",
     "  @Override\n  public void onMoveGuideline(int[] path, float positionDp, float parentSizeDp) {\n"
     "    apply(Guidelines.set(text, path, positionDp, parentSizeDp), path);\n  }\n\n"
     "  @Override\n  public void onResizeNode(int[] path, float widthDp, float heightDp) {"),
    ("    propsTitle.setText(node.simpleName() + (node.id() == null ? \"\" : \"  #\" + node.id()));\n    String lastSection = null;\n",
     "    propsTitle.setText(node.simpleName() + (node.id() == null ? \"\" : \"  #\" + node.id()));\n    addActions(node);\n    String lastSection = null;\n"),
    ("  private static int sectionOrder(String name) {\n",
     """  // ---------------------------------------------------------------- constraint actions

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
"""),
])

edit("app/src/main/res/values/strings_designer.xml", [
    ("</resources>",
     """    <string name="designer_action_center">CENTRE</string>
    <string name="designer_action_chain">CHAIN</string>
    <string name="designer_axis_horizontal">Horizontal</string>
    <string name="designer_axis_vertical">Vertical</string>
    <string name="designer_bias_horizontal">Horizontal bias  %1$s</string>
    <string name="designer_bias_vertical">Vertical bias  %1$s</string>
    <string name="designer_chain_title">Views in the chain</string>
    <string name="designer_chain_next">Next</string>
    <string name="designer_chain_style">Chain style</string>
    <string name="designer_chain_spread">Spread</string>
    <string name="designer_chain_spread_inside">Spread inside</string>
    <string name="designer_chain_packed">Packed</string>
    <string name="designer_chain_needs_two">Pick at least two views for a chain</string>
</resources>"""),
])
edit("app/src/main/res/values-ar/strings_designer.xml", [
    ("</resources>",
     """    <string name="designer_action_center">توسيط</string>
    <string name="designer_action_chain">سلسلة</string>
    <string name="designer_axis_horizontal">أفقي</string>
    <string name="designer_axis_vertical">عمودي</string>
    <string name="designer_bias_horizontal">الانحياز الأفقي  %1$s</string>
    <string name="designer_bias_vertical">الانحياز العمودي  %1$s</string>
    <string name="designer_chain_title">العناصر في السلسلة</string>
    <string name="designer_chain_next">التالي</string>
    <string name="designer_chain_style">نمط السلسلة</string>
    <string name="designer_chain_spread">موزّعة</string>
    <string name="designer_chain_spread_inside">موزّعة بين الطرفين</string>
    <string name="designer_chain_packed">متراصّة</string>
    <string name="designer_chain_needs_two">اختر عنصرين على الأقل لعمل سلسلة</string>
</resources>"""),
])
