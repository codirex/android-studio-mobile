package org.codirex.asm.domain.layoutdesigner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * What the drawable editor knows about drawable XML (ADR-0041): the starting files, the elements a
 * parent accepts, the attributes worth offering and the colors. The file is edited with
 * {@link LayoutEditor}, as a layout is, so its formatting survives.
 */
public final class DrawableCatalog {

  /** The kinds of drawable a new file can start as. */
  public static final String[] KINDS = {"shape", "selector", "layer-list", "ripple", "vector"};

  private static final String SHAPE = "shape";
  private static final String SELECTOR = "selector";
  private static final String LAYERS = "layer-list";
  private static final String RIPPLE = "ripple";
  private static final String VECTOR = "vector";
  private static final String GRAY = "#FFCCCCCC";

  private DrawableCatalog() {}

  /** The text of a new drawable of {@code kind} (one of {@link #KINDS}), or null. */
  public static String template(String kind) {
    String ns = "xmlns:android=\"http://schemas.android.com/apk/res/android\"";
    switch (kind) {
      case SHAPE:
        return "<shape " + ns + "\n    android:shape=\"rectangle\">\n"
            + "    <solid android:color=\"#FF6200EE\" />\n"
            + "    <corners android:radius=\"12dp\" />\n"
            + "</shape>\n";
      case SELECTOR:
        return "<selector " + ns + ">\n"
            + "    <item android:state_pressed=\"true\" android:drawable=\"#FFB0BEC5\" />\n"
            + "    <item android:drawable=\"#FFECEFF1\" />\n"
            + "</selector>\n";
      case LAYERS:
        return "<layer-list " + ns + ">\n"
            + "    <item android:drawable=\"#FFECEFF1\" />\n"
            + "    <item android:drawable=\"#FF6200EE\" android:inset=\"8dp\" />\n"
            + "</layer-list>\n";
      case RIPPLE:
        return "<ripple " + ns + "\n    android:color=\"#33000000\">\n"
            + "    <item android:drawable=\"#FFFFFFFF\" />\n"
            + "</ripple>\n";
      case VECTOR:
        return "<vector " + ns + "\n    android:width=\"24dp\"\n    android:height=\"24dp\"\n"
            + "    android:viewportWidth=\"24\"\n    android:viewportHeight=\"24\">\n"
            + "    <path\n        android:fillColor=\"#FF6200EE\"\n        android:pathData=\"M12,2L2,22h20z\" />\n"
            + "</vector>\n";
      default:
        return null;
    }
  }

  /** The tag of the root element, or null when the text does not parse. */
  public static String kind(String text) {
    LayoutNode root = LayoutParser.parse(text);
    return root == null ? null : root.tag();
  }

  /** Whether the preview can show the state variants of this kind (it reacts to states). */
  public static boolean isStateful(String kind) {
    return SELECTOR.equals(kind) || RIPPLE.equals(kind);
  }

  /** The elements that can be added inside an element with this tag. */
  public static List<WidgetCatalog.Widget> childrenFor(String parentTag) {
    if (parentTag == null) {
      return Collections.emptyList();
    }
    List<WidgetCatalog.Widget> out = new ArrayList<>();
    switch (parentTag) {
      case SHAPE:
        out.add(w(SHAPE, "Solid", "solid", false, "android:color", "#FF6200EE"));
        out.add(w(SHAPE, "Corners", "corners", false, "android:radius", "8dp"));
        out.add(w(SHAPE, "Stroke", "stroke", false, "android:width", "1dp", "android:color", "#FF000000"));
        out.add(
            w(SHAPE, "Gradient", "gradient", false, "android:startColor", "#FF6200EE", "android:endColor",
                "#FF03DAC5", "android:angle", "90"));
        out.add(w(SHAPE, "Padding", "padding", false, "android:left", "8dp", "android:top", "8dp",
            "android:right", "8dp", "android:bottom", "8dp"));
        out.add(w(SHAPE, "Size", "size", false, "android:width", "48dp", "android:height", "48dp"));
        break;
      case SELECTOR:
        out.add(w(SELECTOR, "Item", "item", true, "android:drawable", GRAY));
        out.add(w(SELECTOR, "Pressed item", "item", true, "android:state_pressed", "true", "android:drawable", GRAY));
        out.add(w(SELECTOR, "Focused item", "item", true, "android:state_focused", "true", "android:drawable", GRAY));
        out.add(w(SELECTOR, "Selected item", "item", true, "android:state_selected", "true", "android:drawable", GRAY));
        out.add(w(SELECTOR, "Checked item", "item", true, "android:state_checked", "true", "android:drawable", GRAY));
        out.add(w(SELECTOR, "Disabled item", "item", true, "android:state_enabled", "false", "android:drawable", GRAY));
        break;
      case LAYERS:
        out.add(w(LAYERS, "Item", "item", true, "android:drawable", GRAY));
        break;
      case RIPPLE:
        out.add(w(RIPPLE, "Content item", "item", true, "android:drawable", GRAY));
        out.add(w(RIPPLE, "Mask item", "item", true, "android:id", "@android:id/mask", "android:drawable", "#FF000000"));
        break;
      case VECTOR:
      case "group":
        out.add(w(VECTOR, "Path", "path", false, "android:fillColor", "#FF000000", "android:pathData",
            "M12,2L2,22h20z"));
        out.add(w(VECTOR, "Group", "group", true));
        out.add(w(VECTOR, "Clip path", "clip-path", false, "android:pathData", "M0,0h24v24h-24z"));
        break;
      case "item":
        out.add(w("Item", "Shape", SHAPE, true, "android:shape", "rectangle"));
        out.add(w("Item", "Inset", "inset", true, "android:insetLeft", "8dp", "android:insetTop", "8dp",
            "android:insetRight", "8dp", "android:insetBottom", "8dp"));
        out.add(w("Item", "Rotate", "rotate", true, "android:fromDegrees", "0", "android:toDegrees", "45"));
        break;
      default:
        break;
    }
    return out;
  }

  private static WidgetCatalog.Widget w(String group, String label, String tag, boolean container, String... attributes) {
    return new WidgetCatalog.Widget(group, label, tag, container, attributes);
  }

  /** Attribute names offered for an element, besides the ones it already has. */
  public static List<String> attributesFor(String tag) {
    if (tag == null) {
      return Collections.emptyList();
    }
    switch (tag) {
      case SHAPE:
        return Arrays.asList("android:shape", "android:innerRadius", "android:thickness", "android:useLevel",
            "android:tint", "android:alpha");
      case "solid":
        return Arrays.asList("android:color");
      case "corners":
        return Arrays.asList("android:radius", "android:topLeftRadius", "android:topRightRadius",
            "android:bottomLeftRadius", "android:bottomRightRadius");
      case "stroke":
        return Arrays.asList("android:width", "android:color", "android:dashWidth", "android:dashGap");
      case "gradient":
        return Arrays.asList("android:type", "android:startColor", "android:centerColor", "android:endColor",
            "android:angle", "android:gradientRadius", "android:centerX", "android:centerY");
      case "padding":
        return Arrays.asList("android:left", "android:top", "android:right", "android:bottom");
      case "size":
        return Arrays.asList("android:width", "android:height");
      case "item":
        return Arrays.asList("android:drawable", "android:state_pressed", "android:state_focused",
            "android:state_selected", "android:state_checked", "android:state_enabled",
            "android:state_activated", "android:id", "android:top", "android:bottom", "android:left",
            "android:right", "android:inset", "android:width", "android:height", "android:gravity");
      case SELECTOR:
      case LAYERS:
        return Arrays.asList("android:autoMirrored", "android:constantSize");
      case RIPPLE:
        return Arrays.asList("android:color", "android:radius");
      case VECTOR:
        return Arrays.asList("android:width", "android:height", "android:viewportWidth", "android:viewportHeight",
            "android:tint", "android:alpha", "android:autoMirrored");
      case "path":
        return Arrays.asList("android:name", "android:pathData", "android:fillColor", "android:fillAlpha",
            "android:strokeColor", "android:strokeWidth", "android:strokeAlpha", "android:strokeLineCap",
            "android:strokeLineJoin", "android:fillType");
      case "group":
        return Arrays.asList("android:name", "android:rotation", "android:pivotX", "android:pivotY",
            "android:scaleX", "android:scaleY", "android:translateX", "android:translateY");
      case "inset":
        return Arrays.asList("android:drawable", "android:insetLeft", "android:insetTop", "android:insetRight",
            "android:insetBottom");
      case "rotate":
        return Arrays.asList("android:drawable", "android:fromDegrees", "android:toDegrees", "android:pivotX",
            "android:pivotY");
      default:
        return Collections.emptyList();
    }
  }

  /** The fixed values an attribute takes, or null when it is free text. */
  public static String[] choices(String element, String name) {
    switch (name) {
      case "android:shape":
        return new String[] {"rectangle", "oval", "line", "ring"};
      case "android:type":
        return new String[] {"linear", "radial", "sweep"};
      case "android:strokeLineCap":
        return new String[] {"butt", "round", "square"};
      case "android:strokeLineJoin":
        return new String[] {"miter", "round", "bevel"};
      case "android:fillType":
        return new String[] {"nonZero", "evenOdd"};
      case "android:angle":
        return new String[] {"0", "45", "90", "135", "180", "225", "270", "315"};
      default:
        if (name.startsWith("android:state_") || "android:autoMirrored".equals(name)
            || "android:useLevel".equals(name) || "android:constantSize".equals(name)) {
          return new String[] {"true", "false"};
        }
        return null;
    }
  }

  /** Whether the value of this attribute is a color, so the editor offers a color picker. */
  public static boolean isColor(String name) {
    String lower = name.toLowerCase(Locale.ROOT);
    return lower.endsWith("color") || lower.endsWith("tint") || lower.equals("android:drawable");
  }

  /** The color of {@code #RGB}, {@code #ARGB}, {@code #RRGGBB} or {@code #AARRGGBB}, or null. */
  public static Integer parseColor(String value) {
    if (value == null || value.length() < 4 || value.charAt(0) != '#') {
      return null;
    }
    String hex = value.substring(1);
    for (int i = 0; i < hex.length(); i++) {
      if (Character.digit(hex.charAt(i), 16) < 0) {
        return null;
      }
    }
    switch (hex.length()) {
      case 3:
        return 0xFF000000 | (dup(hex.charAt(0)) << 16) | (dup(hex.charAt(1)) << 8) | dup(hex.charAt(2));
      case 4:
        return (dup(hex.charAt(0)) << 24) | (dup(hex.charAt(1)) << 16) | (dup(hex.charAt(2)) << 8)
            | dup(hex.charAt(3));
      case 6:
        return 0xFF000000 | (int) Long.parseLong(hex, 16);
      case 8:
        return (int) Long.parseLong(hex, 16);
      default:
        return null;
    }
  }

  private static int dup(char c) {
    int d = Character.digit(c, 16);
    return d * 17;
  }

  /** {@code #RRGGBB} for an opaque color, {@code #AARRGGBB} otherwise, in capitals. */
  public static String formatColor(int color) {
    if ((color >>> 24) == 0xFF) {
      return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }
    return String.format(Locale.ROOT, "#%08X", color);
  }
}
