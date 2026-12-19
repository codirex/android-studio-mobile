package org.codirex.asm.domain.layoutdesigner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What the designer writes when a view is dropped into a {@code ConstraintLayout} or a
 * {@code RelativeLayout}: the view is tied, on each axis, to the nearest edge of the parent or, when
 * the drop is close to the edge of a neighbour, to that edge; margins keep it where it was dropped.
 * A view that leaves such a layout loses its ties, and the views that pointed at a view that is
 * deleted or moved elsewhere lose the ties that pointed at it.
 */
public final class Constraints {

  /** How close to an edge of a neighbour a drop has to be to attach to it, in dp. */
  static final double SNAP = 16;

  private static final String APP_NAMESPACE = "http://schemas.android.com/apk/res-auto";

  /**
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
  }

  /** A line to draw in a container while a view is dragged: it shows the edge the drop snaps to. */
  public static final class Guide {
    /** True for a vertical line at {@code position} from the left, false for a horizontal one from the top. */
    public final boolean vertical;
    public final double position;

    Guide(boolean vertical, double position) {
      this.vertical = vertical;
      this.position = position;
    }
  }

  private static final String[] MARGINS = {
    "android:layout_marginStart",
    "android:layout_marginEnd",
    "android:layout_marginTop",
    "android:layout_marginBottom",
    "android:layout_marginLeft",
    "android:layout_marginRight"
  };

  private static final String[] RELATIVE = {
    "toStartOf", "toEndOf", "toLeftOf", "toRightOf", "above", "below", "alignStart", "alignEnd",
    "alignLeft", "alignRight", "alignTop", "alignBottom", "alignBaseline", "alignParentStart",
    "alignParentEnd", "alignParentLeft", "alignParentRight", "alignParentTop", "alignParentBottom",
    "centerInParent", "centerHorizontal", "centerVertical"
  };

  private Constraints() {}

  public static Kind kindOf(LayoutNode node) {
    if (node == null) {
      return Kind.NONE;
    }
    switch (node.simpleName()) {
      case "ConstraintLayout":
        return Kind.CONSTRAINT;
      case "RelativeLayout":
        return Kind.RELATIVE;
      case "FrameLayout":
        return Kind.FRAME;
      default:
        return Kind.NONE;
    }
  }

  /** Whether the node lays its children out with constraints. */
  public static boolean isConstraintLayout(LayoutNode node) {
    return kindOf(node) == Kind.CONSTRAINT;
  }

  // ------------------------------------------------------------------ choosing the ties

  /** The tie chosen for one axis. */
  private static final class Choice {
    /** The start or top side. */
    boolean near;
    /** The id of the neighbour, or null for the parent. */
    String sibling;
    /** Next to the neighbour, rather than aligned with its edge. */
    boolean outside;
    double margin;
    /** Where the edge that was chosen lies, from the parent's start. */
    double guide;
    /** How far the drop is from that edge. */
    double delta;
  }

  private static Choice choose(boolean horizontal, DropPoint p, List<DropPoint.Sibling> siblings) {
    double at = horizontal ? p.x : p.y;
    double size = Math.max(1, horizontal ? p.width : p.height);
    Choice best = new Choice();
    best.near = at < size / 2;
    best.margin = Math.max(0, best.near ? at : size - at);
    best.guide = best.near ? 0 : size;
    best.delta = best.margin;
    for (DropPoint.Sibling s : siblings) {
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
      // The start of the view next to the end of the neighbour, or aligned with its start; and the
      // end of the view next to the start of the neighbour, or aligned with its end.
      consider(best, s.id, true, true, high, at);
      consider(best, s.id, true, false, low, at);
      consider(best, s.id, false, true, low, at);
      consider(best, s.id, false, false, high, at);
    }
    return best;
  }

  private static void consider(Choice best, String id, boolean near, boolean outside, double edge, double at) {
    double delta = Math.abs(at - edge);
    if (delta > SNAP || delta >= best.delta) {
      return;
    }
    best.near = near;
    best.sibling = id;
    best.outside = outside;
    best.delta = delta;
    best.guide = edge;
    best.margin = outside ? Math.max(0, near ? at - edge : edge - at) : 0;
  }

  /** The neighbours a view may be tied to: not itself, and none that already depends on it. */
  private static List<DropPoint.Sibling> usable(LayoutNode parent, LayoutNode moving, DropPoint p) {
    List<DropPoint.Sibling> out = new ArrayList<>();
    String movingId = moving == null ? null : moving.id();
    for (DropPoint.Sibling s : p.siblings()) {
      if (s.id.equals(movingId)) {
        continue;
      }
      LayoutNode node = null;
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
      if (node != null && (movingId == null || !references(node, movingId))) {
        out.add(s);
      }
    }
    return out;
  }

  private static boolean references(LayoutNode node, String id) {
    for (LayoutNode.Attr a : node.attributes()) {
      if (!a.name().equals("android:id") && refersTo(a, id)) {
        return true;
      }
    }
    return false;
  }

  private static boolean refersTo(LayoutNode.Attr a, String id) {
    String value = a.value();
    if (value == null) {
      return false;
    }
    if (value.equals("@id/" + id) || value.equals("@+id/" + id)) {
      return true;
    }
    return a.name().equals("app:constraint_referenced_ids") && Arrays.asList(value.split(",")).contains(id);
  }

  /** The lines that show where the drop snaps to, for a container that places its children by ties. */
  public static List<Guide> guides(LayoutNode parent, LayoutNode moving, DropPoint point) {
    List<Guide> out = new ArrayList<>();
    if (!tied(kindOf(parent)) || point == null) {
      return out;
    }
    List<DropPoint.Sibling> siblings = usable(parent, moving, point);
    Choice h = choose(true, point, siblings);
    Choice v = choose(false, point, siblings);
    if (h.delta <= SNAP) {
      out.add(new Guide(true, h.guide));
    }
    if (v.delta <= SNAP) {
      out.add(new Guide(false, v.guide));
    }
    return out;
  }

  // ------------------------------------------------------------------ editing

  /**
   * Adds a widget like {@link LayoutEditor#add} and, inside a ConstraintLayout or a RelativeLayout,
   * ties it where it was dropped; a null point means the top-left corner.
   */
  public static String add(
      String text, int[] parentPath, int index, WidgetCatalog.Widget widget, DropPoint point) {
    String updated = LayoutEditor.add(text, parentPath, index, widget);
    if (updated == null) {
      return null;
    }
    int[] added = Arrays.copyOf(parentPath, parentPath.length + 1);
    added[parentPath.length] = Math.min(index, childCount(updated, parentPath) - 1);
    LayoutNode root = LayoutParser.parse(updated);
    LayoutNode node = root == null ? null : LayoutParser.find(root, added);
    if (Guidelines.isGuideline(node)) {
      return guideline(updated, added, node, point);
    }
    return place(updated, added, point);
  }

  /**
   * Moves a view like {@link LayoutEditor#move}, then ties it for the place it lands in, or removes
   * its ties when it leaves such a layout. When it changes parent, the views left behind lose the
   * ties that pointed at it.
   */
  public static String move(String text, int[] from, int[] parentPath, int index, DropPoint point) {
    LayoutNode before = LayoutParser.parse(text);
    LayoutNode node = before == null ? null : LayoutParser.find(before, from);
    LayoutNode oldParent = node == null ? null : node.parent();
    boolean wasTied = tied(kindOf(oldParent));
    boolean sameParent = oldParent != null && Arrays.equals(oldParent.path(), parentPath);
    String id = node == null ? null : node.id();
    int[] landed = LayoutEditor.movedPath(text, from, parentPath, index);
    String updated = LayoutEditor.move(text, from, parentPath, index);
    if (updated == null || landed == null) {
      return updated;
    }
    LayoutNode after = LayoutParser.parse(updated);
    LayoutNode moved = after == null ? null : LayoutParser.find(after, landed);
    if (moved == null) {
      return updated;
    }
    if (kindOf(moved.parent()) != Kind.NONE) {
      updated = place(updated, landed, point);
    } else if (wasTied) {
      updated = clear(updated, landed);
    }
    if (id != null && !sameParent) {
      updated = dropReferences(updated, id, true);
    }
    return updated;
  }

  /** Deletes a view like {@link LayoutEditor#delete} and removes what pointed at it. */
  public static String delete(String text, int[] path) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    String id = node == null ? null : node.id();
    String updated = LayoutEditor.delete(text, path);
    return updated == null || id == null ? updated : dropReferences(updated, id, false);
  }

  /** A guideline dropped in a container sits where it was dropped, as a percentage of the container. */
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
    List<DropPoint.Sibling> siblings = usable(node.parent(), node, p);
    String updated = clear(text, path);
    updated = tie(updated, path, kind, true, choose(true, p, siblings));
    updated = tie(updated, path, kind, false, choose(false, p, siblings));
    return kind == Kind.CONSTRAINT ? declareNamespace(updated) : updated;
  }

  /**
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

  private static String tie(String text, int[] path, Kind kind, boolean horizontal, Choice c) {
    String side = horizontal ? (c.near ? "Start" : "End") : (c.near ? "Top" : "Bottom");
    String across = horizontal ? (c.near ? "End" : "Start") : (c.near ? "Bottom" : "Top");
    String target = c.sibling == null ? "parent" : "@id/" + c.sibling;
    String updated;
    if (kind == Kind.CONSTRAINT) {
      String to = c.sibling != null && c.outside ? across : side;
      updated = set(text, path, "app:layout_constraint" + side + "_to" + to + "Of", target);
    } else if (c.sibling == null) {
      updated = set(text, path, "android:layout_alignParent" + side, "true");
    } else if (c.outside) {
      String name = horizontal ? (c.near ? "toEndOf" : "toStartOf") : (c.near ? "below" : "above");
      updated = set(text, path, "android:layout_" + name, target);
    } else {
      updated = set(text, path, "android:layout_align" + side, target);
    }
    boolean aligned = c.sibling != null && !c.outside;
    return aligned ? updated : set(updated, path, "android:layout_margin" + side, dp(c.margin));
  }

  /** Removes the ties and the margins that go with them from the node. */
  public static String clear(String text, int[] path) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    if (node == null) {
      return text;
    }
    List<String> names = new ArrayList<>();
    for (LayoutNode.Attr a : node.attributes()) {
      if (a.name().startsWith("app:layout_constraint") || isRelative(a.name())) {
        names.add(a.name());
      }
    }
    names.addAll(Arrays.asList(MARGINS));
    names.add("android:layout_gravity");
    String updated = text;
    for (String name : names) {
      String next = LayoutEditor.setAttribute(updated, path, name, null);
      updated = next == null ? updated : next;
    }
    return updated;
  }

  private static boolean isRelative(String name) {
    if (!name.startsWith("android:layout_")) {
      return false;
    }
    String rest = name.substring("android:layout_".length());
    for (String r : RELATIVE) {
      if (r.equals(rest)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Removes the attributes that point at the view with this id, so that nothing is left pointing at a
   * view that is gone or in another parent. {@code layoutOnly} keeps those that are not ties.
   */
  static String dropReferences(String text, String id, boolean layoutOnly) {
    String updated = text;
    for (int guard = 0; guard < 500; guard++) {
      LayoutNode root = LayoutParser.parse(updated);
      if (root == null) {
        return updated;
      }
      String next = dropOne(updated, root, id, layoutOnly);
      if (next == null || next.equals(updated)) {
        return updated;
      }
      updated = next;
    }
    return updated;
  }

  private static String dropOne(String text, LayoutNode node, String id, boolean layoutOnly) {
    for (LayoutNode.Attr a : node.attributes()) {
      if (a.name().equals("android:id") || !refersTo(a, id)) {
        continue;
      }
      boolean tie = a.name().startsWith("app:layout_constraint") || isRelative(a.name());
      if (layoutOnly && !tie && !a.name().equals("app:constraint_referenced_ids")) {
        continue;
      }
      if (a.name().equals("app:constraint_referenced_ids")) {
        List<String> rest = new ArrayList<>(Arrays.asList(a.value().split(",")));
        rest.remove(id);
        return LayoutEditor.setAttribute(text, node.path(), a.name(), String.join(",", rest));
      }
      return LayoutEditor.setAttribute(text, node.path(), a.name(), null);
    }
    for (LayoutNode child : node.children()) {
      String next = dropOne(text, child, id, layoutOnly);
      if (next != null) {
        return next;
      }
    }
    return null;
  }

  private static String set(String text, int[] path, String name, String value) {
    String next = LayoutEditor.setAttribute(text, path, name, value);
    return next == null ? text : next;
  }

  private static String dp(double value) {
    return Math.round(value) + "dp";
  }

  private static int childCount(String text, int[] parentPath) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode parent = root == null ? null : LayoutParser.find(root, parentPath);
    return parent == null ? 0 : parent.children().size();
  }

  /** The {@code app:} prefix has to be declared on the root for the attributes to be valid. */
  private static String declareNamespace(String text) {
    LayoutNode root = LayoutParser.parse(text);
    if (root == null || root.attribute("xmlns:app") != null) {
      return text;
    }
    String next = LayoutEditor.setAttribute(text, new int[0], "xmlns:app", APP_NAMESPACE);
    return next == null ? text : next;
  }
}
