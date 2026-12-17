package org.codirex.asm.domain.layoutdesigner;

import java.util.Arrays;

/**
 * What the designer writes when a view is dropped into a {@code ConstraintLayout}: the view is tied
 * to the edges of its parent that are nearest to the drop point, with margins that keep it where it
 * was dropped (what Android Studio does for a view that has no other view to attach to). Views
 * dropped into other layouts get no constraints, and a view that leaves a ConstraintLayout loses
 * the ones it had.
 */
public final class Constraints {

  private static final String APP_NAMESPACE = "http://schemas.android.com/apk/res-auto";

  private static final String[] MARGINS = {
    "android:layout_marginStart",
    "android:layout_marginEnd",
    "android:layout_marginTop",
    "android:layout_marginBottom",
    "android:layout_marginLeft",
    "android:layout_marginRight"
  };

  private Constraints() {}

  /** Whether the node lays its children out with constraints. */
  public static boolean isConstraintLayout(LayoutNode node) {
    return node != null && node.simpleName().equals("ConstraintLayout");
  }

  /**
   * Adds a widget like {@link LayoutEditor#add} and, inside a ConstraintLayout, ties it to the
   * parent's edges. {@code local} is {@code {x, y, parentWidth, parentHeight}} in dp, the drop point
   * measured from the top-left corner of the parent; null means the top-left corner.
   */
  public static String add(
      String text, int[] parentPath, int index, WidgetCatalog.Widget widget, double[] local) {
    String updated = LayoutEditor.add(text, parentPath, index, widget);
    if (updated == null) {
      return null;
    }
    int[] added = Arrays.copyOf(parentPath, parentPath.length + 1);
    added[parentPath.length] = Math.min(index, childCount(updated, parentPath) - 1);
    return place(updated, added, local);
  }

  /**
   * Moves a view like {@link LayoutEditor#move}, then writes the constraints for the place it lands
   * in, or removes the ones it had when it leaves a ConstraintLayout for another kind of parent.
   */
  public static String move(String text, int[] from, int[] parentPath, int index, double[] local) {
    LayoutNode before = LayoutParser.parse(text);
    LayoutNode node = before == null ? null : LayoutParser.find(before, from);
    LayoutNode oldParent = node == null ? null : node.parent();
    boolean wasConstrained = isConstraintLayout(oldParent);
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
    if (isConstraintLayout(moved.parent())) {
      return place(updated, landed, local);
    }
    return wasConstrained ? clear(updated, landed) : updated;
  }

  /** Ties the node to the parent's nearest edges at the drop point; other parents change nothing. */
  public static String place(String text, int[] path, double[] local) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    if (node == null || !isConstraintLayout(node.parent())) {
      return text;
    }
    double x = local == null ? 0 : Math.max(0, local[0]);
    double y = local == null ? 0 : Math.max(0, local[1]);
    double width = local == null ? 2 : Math.max(1, local[2]);
    double height = local == null ? 2 : Math.max(1, local[3]);
    String updated = clear(text, path);
    boolean start = x < width / 2;
    boolean top = y < height / 2;
    updated = set(updated, path, start ? "app:layout_constraintStart_toStartOf" : "app:layout_constraintEnd_toEndOf", "parent");
    updated = set(updated, path, start ? "android:layout_marginStart" : "android:layout_marginEnd", dp(start ? x : Math.max(0, width - x)));
    updated = set(updated, path, top ? "app:layout_constraintTop_toTopOf" : "app:layout_constraintBottom_toBottomOf", "parent");
    updated = set(updated, path, top ? "android:layout_marginTop" : "android:layout_marginBottom", dp(top ? y : Math.max(0, height - y)));
    return declareNamespace(updated);
  }

  /** Removes the constraints and the margins that go with them from the node. */
  public static String clear(String text, int[] path) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    if (node == null) {
      return text;
    }
    java.util.List<String> names = new java.util.ArrayList<>();
    for (LayoutNode.Attr a : node.attributes()) {
      if (a.name().startsWith("app:layout_constraint")) {
        names.add(a.name());
      }
    }
    names.addAll(java.util.Arrays.asList(MARGINS));
    String updated = text;
    for (String name : names) {
      String next = LayoutEditor.setAttribute(updated, path, name, null);
      updated = next == null ? updated : next;
    }
    return updated;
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
