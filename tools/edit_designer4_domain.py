import pathlib

L = "domain/layoutdesigner/src/main/java/org/codirex/asm/domain/layoutdesigner/"
T = "domain/layoutdesigner/src/test/java/org/codirex/asm/domain/layoutdesigner/"


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


edit(L + "DropPoint.java", [(
"""    public final double bottom;

    Sibling(String id, double left, double top, double right, double bottom) {
      this.id = id;
      this.left = left;
      this.top = top;
      this.right = right;
      this.bottom = bottom;
    }""",
"""    public final double bottom;
    /** A guideline: a line, not a box; the edges along the other axis are NaN. */
    final boolean guideline;

    Sibling(String id, double left, double top, double right, double bottom) {
      this(id, left, top, right, bottom, false);
    }

    Sibling(String id, double left, double top, double right, double bottom, boolean guideline) {
      this.id = id;
      this.left = left;
      this.top = top;
      this.right = right;
      this.bottom = bottom;
      this.guideline = guideline;
    }""")])

edit(L + "WidgetCatalog.java", [(
"""              new Widget("Layouts", "ScrollView",""",
"""              new Widget("Layouts", "VerticalGuideline", "androidx.constraintlayout.widget.Guideline", false, W, WRAP, H, WRAP, "android:orientation", "vertical", "app:layout_constraintGuide_percent", "0.5"),
              new Widget("Layouts", "HorizontalGuideline", "androidx.constraintlayout.widget.Guideline", false, W, WRAP, H, WRAP, "android:orientation", "horizontal", "app:layout_constraintGuide_percent", "0.5"),
              new Widget("Layouts", "ScrollView",""")])

edit(L + "Constraints.java", [
("""  /** The layouts whose children are placed by ties to each other. */
  public enum Kind {
    NONE,
    CONSTRAINT,
    RELATIVE
  }""",
"""  /**
   * The layouts the designer places a dropped view in: those whose children are tied to each other,
   * and a FrameLayout, whose children get a gravity.
   */
  public enum Kind {
    NONE,
    CONSTRAINT,
    RELATIVE,
    FRAME
  }

  /** Whether the children of this kind of layout are placed by ties. */
  public static boolean tied(Kind kind) {
    return kind == Kind.CONSTRAINT || kind == Kind.RELATIVE;
  }"""),
("""      case "RelativeLayout":
        return Kind.RELATIVE;
""",
"""      case "RelativeLayout":
        return Kind.RELATIVE;
      case "FrameLayout":
        return Kind.FRAME;
"""),
("""    for (DropPoint.Sibling s : siblings) {
      double low = horizontal ? s.left : s.top;
      double high = horizontal ? s.right : s.bottom;
""",
"""    for (DropPoint.Sibling s : siblings) {
      double low = horizontal ? s.left : s.top;
      double high = horizontal ? s.right : s.bottom;
      if (Double.isNaN(low) || Double.isNaN(high)) {
        continue;
      }
      if (s.guideline) {
        // A guideline is a line: the start or the end of the view lines up with it.
        consider(best, s.id, true, false, low, at);
        consider(best, s.id, false, false, high, at);
        continue;
      }
"""),
("""      LayoutNode node = null;
      for (LayoutNode child : parent.children()) {
        if (s.id.equals(child.id())) {
          node = child;
          break;
        }
      }
      if (node != null && (movingId == null || !references(node, movingId))) {""",
"""      LayoutNode node = null;
      for (LayoutNode child : parent.children()) {
        if (s.id.equals(child.id())) {
          node = child;
          break;
        }
      }
      if (node != null && Guidelines.isGuideline(node)) {
        // The canvas has no box for a guideline; the line is read from its attributes.
        boolean vertical = Guidelines.vertical(node);
        double at = Guidelines.position(node, vertical ? p.width : p.height);
        if (!Double.isNaN(at)) {
          out.add(
              vertical
                  ? new DropPoint.Sibling(s.id, at, Double.NaN, at, Double.NaN, true)
                  : new DropPoint.Sibling(s.id, Double.NaN, at, Double.NaN, at, true));
        }
        continue;
      }
      if (node != null && (movingId == null || !references(node, movingId))) {"""),
("""    if (kindOf(parent) == Kind.NONE || point == null) {""",
"""    if (!tied(kindOf(parent)) || point == null) {"""),
("""    boolean wasTied = kindOf(oldParent) != Kind.NONE;""",
"""    boolean wasTied = tied(kindOf(oldParent));"""),
("""    added[parentPath.length] = Math.min(index, childCount(updated, parentPath) - 1);
    return place(updated, added, point);""",
"""    added[parentPath.length] = Math.min(index, childCount(updated, parentPath) - 1);
    LayoutNode root = LayoutParser.parse(updated);
    LayoutNode node = root == null ? null : LayoutParser.find(root, added);
    if (Guidelines.isGuideline(node)) {
      return guideline(updated, added, node, point);
    }
    return place(updated, added, point);"""),
("""  /** Ties the node at the drop point inside its parent; other parents change nothing. */
  public static String place(String text, int[] path, DropPoint point) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    Kind kind = node == null ? Kind.NONE : kindOf(node.parent());
    if (kind == Kind.NONE) {
      return text;
    }
    DropPoint p = point == null ? new DropPoint(0, 0, 2, 2) : point;
""",
"""  /** A guideline dropped in a container sits where it was dropped, as a percentage of the container. */
  private static String guideline(String text, int[] path, LayoutNode node, DropPoint point) {
    DropPoint p = point == null ? new DropPoint(0, 0, 2, 2) : point;
    boolean vertical = Guidelines.vertical(node);
    String updated =
        Guidelines.set(text, path, vertical ? p.x : p.y, Math.max(1, vertical ? p.width : p.height));
    return declareNamespace(updated);
  }

  /**
   * Places the node where it was dropped inside its parent: ties in a ConstraintLayout or a
   * RelativeLayout, a gravity in a FrameLayout; other parents change nothing.
   */
  public static String place(String text, int[] path, DropPoint point) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    Kind kind = node == null ? Kind.NONE : kindOf(node.parent());
    if (kind == Kind.NONE || Guidelines.isGuideline(node)) {
      return text;
    }
    DropPoint p = point == null ? new DropPoint(0, 0, 2, 2) : point;
    if (kind == Kind.FRAME) {
      return gravity(text, path, p);
    }
"""),
("""  private static String tie(String text, int[] path, Kind kind, boolean horizontal, Choice c) {""",
"""  /**
   * A view in a FrameLayout: the third of the container it was dropped in decides its gravity, and
   * a view at the start or the top keeps its distance from that edge as a margin. The default
   * {@code top|start} is not written.
   */
  private static String gravity(String text, int[] path, DropPoint p) {
    String updated = clear(text, path);
    double width = Math.max(1, p.width);
    double height = Math.max(1, p.height);
    String h = p.x < width / 3 ? "start" : p.x > width * 2 / 3 ? "end" : "center_horizontal";
    String v = p.y < height / 3 ? "top" : p.y > height * 2 / 3 ? "bottom" : "center_vertical";
    String gravity = h.equals("center_horizontal") && v.equals("center_vertical") ? "center" : v + "|" + h;
    if (!gravity.equals("top|start")) {
      updated = set(updated, path, "android:layout_gravity", gravity);
    }
    if (h.equals("start") && Math.round(p.x) > 0) {
      updated = set(updated, path, "android:layout_marginStart", dp(p.x));
    }
    if (v.equals("top") && Math.round(p.y) > 0) {
      updated = set(updated, path, "android:layout_marginTop", dp(p.y));
    }
    return updated;
  }

  private static String tie(String text, int[] path, Kind kind, boolean horizontal, Choice c) {"""),
("""    names.addAll(Arrays.asList(MARGINS));""",
"""    names.addAll(Arrays.asList(MARGINS));
    names.add("android:layout_gravity");"""),
])

edit(T + "ConstraintsTest.java", [(
"""    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(5, 5, 100, 100));
    LayoutNode added = child(text, 1, 0);
    assertNull(added.attr("app:layout_constraintStart_toStartOf"));
    assertNull(added.attr("android:layout_marginStart"));
  }
""",
"""    String text = Constraints.add(MIXED, new int[0], 2, widget("TextView"), at(5, 5, 100, 100));
    LayoutNode added = child(text, 2);
    assertNull(added.attr("app:layout_constraintStart_toStartOf"));
    assertNull(added.attr("android:layout_marginStart"));
    assertNull(added.attr("android:layout_gravity"));
  }

  // ---------------------------------------------------------------- FrameLayout gravity

  @Test
  public void aDropInTheTopStartCornerOfAFrameKeepsTheDefaultGravity() {
    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(20, 30, 300, 300));
    LayoutNode added = child(text, 1, 0);
    assertNull(added.attr("android:layout_gravity"));
    assertEquals("20dp", added.attr("android:layout_marginStart"));
    assertEquals("30dp", added.attr("android:layout_marginTop"));
  }

  @Test
  public void aDropInTheMiddleOfAFrameCentresTheView() {
    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(150, 150, 300, 300));
    LayoutNode added = child(text, 1, 0);
    assertEquals("center", added.attr("android:layout_gravity"));
    assertNull(added.attr("android:layout_marginStart"));
    assertNull(added.attr("android:layout_marginTop"));
  }

  @Test
  public void aDropAtTheBottomEndOfAFrameGravitatesThere() {
    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(280, 290, 300, 300));
    assertEquals("bottom|end", child(text, 1, 0).attr("android:layout_gravity"));
  }

  @Test
  public void aDropAtTheTopMiddleOfAFrameCentresItHorizontally() {
    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(150, 10, 300, 300));
    LayoutNode added = child(text, 1, 0);
    assertEquals("top|center_horizontal", added.attr("android:layout_gravity"));
    assertEquals("10dp", added.attr("android:layout_marginTop"));
  }

  @Test
  public void movingAViewWithinAFrameReplacesItsGravityAndMargins() {
    String first = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(280, 290, 300, 300));
    String moved = Constraints.move(first, new int[] {1, 0}, new int[] {1}, 0, at(20, 30, 300, 300));
    LayoutNode node = child(moved, 1, 0);
    assertNull(node.attr("android:layout_gravity"));
    assertEquals("20dp", node.attr("android:layout_marginStart"));
  }

  @Test
  public void aViewMovedFromAConstraintLayoutIntoAFrameLosesItsTies() {
    String moved = Constraints.move(MIXED, new int[] {0, 0}, new int[] {1}, 0, at(150, 150, 300, 300));
    LayoutNode node = child(moved, 1, 0);
    assertNull(node.attr("app:layout_constraintEnd_toEndOf"));
    assertNull(node.attr("android:layout_marginTop"));
    assertEquals("center", node.attr("android:layout_gravity"));
  }

  // ---------------------------------------------------------------- guidelines

  private static final String GUIDED =
      "<androidx.constraintlayout.widget.ConstraintLayout\\n"
          + "    xmlns:android=\\"http://schemas.android.com/apk/res/android\\"\\n"
          + "    xmlns:app=\\"http://schemas.android.com/apk/res-auto\\"\\n"
          + "    android:layout_width=\\"match_parent\\"\\n"
          + "    android:layout_height=\\"match_parent\\">\\n"
          + "\\n"
          + "    <androidx.constraintlayout.widget.Guideline\\n"
          + "        android:id=\\"@+id/guide\\"\\n"
          + "        android:layout_width=\\"wrap_content\\"\\n"
          + "        android:layout_height=\\"wrap_content\\"\\n"
          + "        android:orientation=\\"vertical\\"\\n"
          + "        app:layout_constraintGuide_percent=\\"0.5\\" />\\n"
          + "</androidx.constraintlayout.widget.ConstraintLayout>\\n";

  @Test
  public void aDropNextToAGuidelineLinesUpWithIt() {
    // The container is 400dp wide, so the guideline is at 200dp.
    DropPoint point = at(206, 50, 400, 800).sibling("guide", 0, 0, 1, 1);
    LayoutNode added = child(Constraints.add(GUIDED, new int[0], 1, widget("TextView"), point), 1);
    assertEquals("@id/guide", added.attr("app:layout_constraintStart_toStartOf"));
    assertNull(added.attr("android:layout_marginStart"));
  }

  @Test
  public void aGuidelineIsNeverTiedToAnything() {
    String text = Constraints.add(GUIDED, new int[0], 1, widget("VerticalGuideline"), at(100, 100, 400, 800));
    LayoutNode added = child(text, 1);
    assertNull(added.attr("app:layout_constraintStart_toStartOf"));
    assertNull(added.attr("android:layout_marginStart"));
  }

  @Test
  public void aGuidelineDroppedInAContainerSitsWhereItWasDropped() {
    String text = Constraints.add(CONSTRAINT, new int[0], 1, widget("VerticalGuideline"), at(100, 50, 400, 800));
    LayoutNode added = child(text, 1);
    assertEquals("0.25", added.attr("app:layout_constraintGuide_percent"));
    assertEquals("vertical", added.attr("android:orientation"));
    assertNotNull(LayoutParser.parse(text).attribute("xmlns:app"));
  }

  @Test
  public void aHorizontalGuidelineFollowsTheDropHeight() {
    String text = Constraints.add(CONSTRAINT, new int[0], 1, widget("HorizontalGuideline"), at(10, 200, 400, 800));
    assertEquals("0.25", child(text, 1).attr("app:layout_constraintGuide_percent"));
  }

  @Test
  public void deletingAGuidelineFreesTheViewsTiedToIt() {
    String tied =
        GUIDED.replace(
            "</androidx.constraintlayout.widget.ConstraintLayout>",
            "    <Button\\n"
                + "        android:id=\\"@+id/go\\"\\n"
                + "        android:layout_width=\\"wrap_content\\"\\n"
                + "        android:layout_height=\\"wrap_content\\"\\n"
                + "        app:layout_constraintStart_toStartOf=\\"@id/guide\\" />\\n"
                + "</androidx.constraintlayout.widget.ConstraintLayout>");
    String text = Constraints.delete(tied, new int[] {0});
    assertNull(child(text, 0).attr("app:layout_constraintStart_toStartOf"));
  }
""")])
