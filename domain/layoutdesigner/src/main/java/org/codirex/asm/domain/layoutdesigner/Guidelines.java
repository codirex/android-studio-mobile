package org.codirex.asm.domain.layoutdesigner;

import java.util.Locale;

/**
 * Reads and writes the position of a ConstraintLayout {@code Guideline}: a line that views are tied
 * to. The position is kept in the mode the guideline already uses (a percentage of the parent, or a
 * distance in dp from its start or its end); a new guideline starts as a percentage.
 */
public final class Guidelines {

  private static final String PERCENT = "app:layout_constraintGuide_percent";
  private static final String BEGIN = "app:layout_constraintGuide_begin";
  private static final String END = "app:layout_constraintGuide_end";

  private Guidelines() {}

  public static boolean isGuideline(LayoutNode node) {
    return node != null && node.simpleName().equals("Guideline");
  }

  /** True for a vertical line (it fixes an x position), false for a horizontal one. */
  public static boolean vertical(LayoutNode node) {
    return node != null && "vertical".equals(node.attr("android:orientation"));
  }

  /**
   * Where the line lies, in dp from the start (or top) of its parent, or NaN when the position is
   * not a plain number, for example a {@code @dimen}.
   */
  public static double position(LayoutNode node, double parentSizeDp) {
    if (node == null) {
      return Double.NaN;
    }
    String percent = node.attr(PERCENT);
    if (percent != null) {
      return number(percent) * parentSizeDp;
    }
    String begin = node.attr(BEGIN);
    if (begin != null) {
      return number(begin);
    }
    String end = node.attr(END);
    return end == null ? Double.NaN : parentSizeDp - number(end);
  }

  /** Moves the line to {@code positionDp}, keeping the mode it is written in. */
  public static String set(String text, int[] path, double positionDp, double parentSizeDp) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    if (node == null || !isGuideline(node) || parentSizeDp <= 0) {
      return text;
    }
    double clamped = Math.max(0, Math.min(parentSizeDp, positionDp));
    String name;
    String value;
    if (node.attr(BEGIN) != null) {
      name = BEGIN;
      value = Math.round(clamped) + "dp";
    } else if (node.attr(END) != null) {
      name = END;
      value = Math.round(parentSizeDp - clamped) + "dp";
    } else {
      name = PERCENT;
      value = percent(clamped / parentSizeDp);
    }
    String next = LayoutEditor.setAttribute(text, path, name, value);
    return next == null ? text : next;
  }

  /** A fraction with at most two decimals and no trailing zeros: {@code 0.5}, {@code 0.25}, {@code 1}. */
  static String percent(double fraction) {
    String s = String.format(Locale.US, "%.2f", Math.max(0, Math.min(1, fraction)));
    if (s.contains(".")) {
      s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
    }
    return s;
  }

  private static double number(String value) {
    String v = value.trim();
    for (String unit : new String[] {"dp", "dip"}) {
      if (v.endsWith(unit)) {
        v = v.substring(0, v.length() - unit.length());
        break;
      }
    }
    try {
      return Double.parseDouble(v);
    } catch (NumberFormatException e) {
      return Double.NaN;
    }
  }
}
