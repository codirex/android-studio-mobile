package org.codirex.asm.domain.layoutdesigner;

import java.util.ArrayList;
import java.util.List;

/**
 * What the designer does to the ties of views that are already in a ConstraintLayout or a
 * RelativeLayout: centre a view on an axis, chain several views, and set how a view that is tied to
 * both sides leans towards one of them (its bias).
 */
public final class ConstraintActions {

  /** The direction an action works along. */
  public enum Axis {
    HORIZONTAL,
    VERTICAL
  }

  /** How the views of a chain share the space between its ends. */
  public enum ChainStyle {
    SPREAD,
    SPREAD_INSIDE,
    PACKED
  }

  private static final String APP_NAMESPACE = "http://schemas.android.com/apk/res-auto";

  private static final String[] H_SIDES = {"Start", "End", "Left", "Right"};
  private static final String[] V_SIDES = {"Top", "Bottom", "Baseline"};
  private static final String[] H_MARGINS = {
    "android:layout_marginStart", "android:layout_marginEnd", "android:layout_marginLeft", "android:layout_marginRight"
  };
  private static final String[] V_MARGINS = {"android:layout_marginTop", "android:layout_marginBottom"};
  private static final String[] H_RELATIVE = {
    "toStartOf", "toEndOf", "toLeftOf", "toRightOf", "alignStart", "alignEnd", "alignLeft", "alignRight",
    "alignParentStart", "alignParentEnd", "alignParentLeft", "alignParentRight", "centerHorizontal"
  };
  private static final String[] V_RELATIVE = {
    "above", "below", "alignTop", "alignBottom", "alignBaseline", "alignParentTop", "alignParentBottom",
    "centerVertical"
  };

  private ConstraintActions() {}

  private static String axisName(Axis axis) {
    return axis == Axis.HORIZONTAL ? "Horizontal" : "Vertical";
  }

  private static LayoutNode find(String text, int[] path) {
    LayoutNode root = LayoutParser.parse(text);
    return root == null ? null : LayoutParser.find(root, path);
  }

  private static String set(String text, int[] path, String name, String value) {
    String next = LayoutEditor.setAttribute(text, path, name, value);
    return next == null ? text : next;
  }

  // ------------------------------------------------------------------ clearing and centring

  /** Removes the ties of the view on one axis, with their margins, bias and chain settings. */
  public static String clearAxis(String text, int[] path, Axis axis) {
    LayoutNode node = find(text, path);
    Constraints.Kind kind = node == null ? Constraints.Kind.NONE : Constraints.kindOf(node.parent());
    if (!Constraints.tied(kind)) {
      return text;
    }
    boolean horizontal = axis == Axis.HORIZONTAL;
    List<String> names = new ArrayList<>();
    boolean centredBoth = false;
    for (LayoutNode.Attr a : node.attributes()) {
      String n = a.name();
      if (kind == Constraints.Kind.CONSTRAINT) {
        for (String side : horizontal ? H_SIDES : V_SIDES) {
          if (n.startsWith("app:layout_constraint" + side + "_")) {
            names.add(n);
          }
        }
        String prefix = "app:layout_constraint" + axisName(axis) + "_";
        if (n.equals(prefix + "bias") || n.equals(prefix + "chainStyle") || n.equals(prefix + "weight")) {
          names.add(n);
        }
      } else {
        for (String r : horizontal ? H_RELATIVE : V_RELATIVE) {
          if (n.equals("android:layout_" + r)) {
            names.add(n);
          }
        }
        if (n.equals("android:layout_centerInParent")) {
          names.add(n);
          centredBoth = "true".equals(a.value());
        }
      }
    }
    for (String m : horizontal ? H_MARGINS : V_MARGINS) {
      names.add(m);
    }
    String updated = text;
    for (String name : names) {
      updated = set(updated, path, name, null);
    }
    if (centredBoth) {
      // centerInParent centred both axes: the other one stays centred.
      updated = set(updated, path, horizontal ? "android:layout_centerVertical" : "android:layout_centerHorizontal", "true");
    }
    return updated;
  }

  /** Centres the view on one axis of its parent. */
  public static String center(String text, int[] path, Axis axis) {
    LayoutNode node = find(text, path);
    Constraints.Kind kind = node == null ? Constraints.Kind.NONE : Constraints.kindOf(node.parent());
    if (!Constraints.tied(kind)) {
      return text;
    }
    boolean horizontal = axis == Axis.HORIZONTAL;
    String updated = clearAxis(text, path, axis);
    if (kind == Constraints.Kind.RELATIVE) {
      return set(updated, path, horizontal ? "android:layout_centerHorizontal" : "android:layout_centerVertical", "true");
    }
    String start = horizontal ? "Start" : "Top";
    String end = horizontal ? "End" : "Bottom";
    updated = set(updated, path, "app:layout_constraint" + start + "_to" + start + "Of", "parent");
    updated = set(updated, path, "app:layout_constraint" + end + "_to" + end + "Of", "parent");
    return declareNamespace(updated);
  }

  // ------------------------------------------------------------------ bias

  /** Whether the view is tied to both ends of the axis, which is what a bias needs. */
  public static boolean hasBothTies(LayoutNode node, Axis axis) {
    if (node == null || Constraints.kindOf(node.parent()) != Constraints.Kind.CONSTRAINT) {
      return false;
    }
    boolean horizontal = axis == Axis.HORIZONTAL;
    return hasSide(node, horizontal ? "Start" : "Top", horizontal ? "Left" : "Top")
        && hasSide(node, horizontal ? "End" : "Bottom", horizontal ? "Right" : "Bottom");
  }

  private static boolean hasSide(LayoutNode node, String side, String alias) {
    for (LayoutNode.Attr a : node.attributes()) {
      String n = a.name();
      if (n.startsWith("app:layout_constraint" + side + "_to") || n.startsWith("app:layout_constraint" + alias + "_to")) {
        return true;
      }
    }
    return false;
  }

  /** The bias of the view on the axis: 0 is the start side, 1 the end, 0.5 when none is set. */
  public static double bias(LayoutNode node, Axis axis) {
    String value = node == null ? null : node.attr("app:layout_constraint" + axisName(axis) + "_bias");
    if (value == null) {
      return 0.5;
    }
    try {
      return Math.max(0, Math.min(1, Double.parseDouble(value.trim())));
    } catch (NumberFormatException e) {
      return 0.5;
    }
  }

  /** Sets the bias; 0.5, the default, removes the attribute. */
  public static String setBias(String text, int[] path, Axis axis, double bias) {
    LayoutNode node = find(text, path);
    if (!hasBothTies(node, axis)) {
      return text;
    }
    String name = "app:layout_constraint" + axisName(axis) + "_bias";
    double clamped = Math.max(0, Math.min(1, bias));
    if (Math.abs(clamped - 0.5) < 0.005) {
      return set(text, path, name, null);
    }
    return declareNamespace(set(text, path, name, Guidelines.percent(clamped)));
  }

  // ------------------------------------------------------------------ chains

  /**
   * Chains the views, given in order, along the axis: each is tied to the one before and the one
   * after it, and the two ends to the parent. The style goes on the first view of the chain.
   * Returns the text unchanged unless there are at least two views in the same ConstraintLayout.
   */
  public static String chain(String text, int[][] paths, Axis axis, ChainStyle style) {
    if (paths == null || paths.length < 2) {
      return text;
    }
    LayoutNode first = find(text, paths[0]);
    LayoutNode parent = first == null ? null : first.parent();
    if (parent == null || Constraints.kindOf(parent) != Constraints.Kind.CONSTRAINT) {
      return text;
    }
    for (int[] path : paths) {
      LayoutNode node = find(text, path);
      if (node == null || node.parent() == null || !java.util.Arrays.equals(node.parent().path(), parent.path())) {
        return text;
      }
    }
    String updated = text;
    String[] ids = new String[paths.length];
    for (int i = 0; i < paths.length; i++) {
      LayoutNode node = find(updated, paths[i]);
      ids[i] = node.id();
      if (ids[i] == null) {
        ids[i] = LayoutEditor.freeId(LayoutParser.parse(updated), node.simpleName());
        updated = set(updated, paths[i], "android:id", "@+id/" + ids[i]);
      }
    }
    boolean horizontal = axis == Axis.HORIZONTAL;
    String start = horizontal ? "Start" : "Top";
    String end = horizontal ? "End" : "Bottom";
    String toEnd = horizontal ? "EndOf" : "BottomOf";
    String toStart = horizontal ? "StartOf" : "TopOf";
    int last = paths.length - 1;
    for (int i = 0; i <= last; i++) {
      updated = clearAxis(updated, paths[i], axis);
      updated =
          set(
              updated,
              paths[i],
              "app:layout_constraint" + start + "_to" + (i == 0 ? toStart : toEnd),
              i == 0 ? "parent" : "@id/" + ids[i - 1]);
      updated =
          set(
              updated,
              paths[i],
              "app:layout_constraint" + end + "_to" + (i == last ? toEnd : toStart),
              i == last ? "parent" : "@id/" + ids[i + 1]);
    }
    String chainStyle = style == ChainStyle.PACKED ? "packed" : style == ChainStyle.SPREAD_INSIDE ? "spread_inside" : null;
    if (chainStyle != null) {
      updated = set(updated, paths[0], "app:layout_constraint" + axisName(axis) + "_chainStyle", chainStyle);
    }
    return declareNamespace(updated);
  }

  /** The chain style written on the view, or SPREAD. */
  public static ChainStyle chainStyle(LayoutNode node, Axis axis) {
    String value = node == null ? null : node.attr("app:layout_constraint" + axisName(axis) + "_chainStyle");
    if ("packed".equals(value)) {
      return ChainStyle.PACKED;
    }
    return "spread_inside".equals(value) ? ChainStyle.SPREAD_INSIDE : ChainStyle.SPREAD;
  }

  private static String declareNamespace(String text) {
    LayoutNode root = LayoutParser.parse(text);
    if (root == null || root.attribute("xmlns:app") != null) {
      return text;
    }
    return set(text, new int[0], "xmlns:app", APP_NAMESPACE);
  }
}
