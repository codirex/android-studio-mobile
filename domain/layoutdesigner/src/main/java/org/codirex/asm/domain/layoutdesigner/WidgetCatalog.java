package org.codirex.asm.domain.layoutdesigner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The views the designer offers, with the attributes a new one starts with. */
public final class WidgetCatalog {

  /** One entry of the palette. */
  public static final class Widget {
    private final String group;
    private final String label;
    private final String tag;
    private final boolean container;
    private final String[] attributes;

    Widget(String group, String label, String tag, boolean container, String... attributes) {
      this.group = group;
      this.label = label;
      this.tag = tag;
      this.container = container;
      this.attributes = attributes;
    }

    /** {@code Layouts}, {@code Text}, {@code Buttons}, {@code Widgets} or {@code Containers}. */
    public String group() {
      return group;
    }

    public String label() {
      return label;
    }

    /** The tag to write, with its package when it is not a framework view. */
    public String tag() {
      return tag;
    }

    public boolean container() {
      return container;
    }

    /** Name/value pairs written in order, for example {@code android:text}, {@code Button}. */
    public List<String[]> attributes() {
      List<String[]> out = new ArrayList<>();
      for (int i = 0; i + 1 < attributes.length; i += 2) {
        out.add(new String[] {attributes[i], attributes[i + 1]});
      }
      return out;
    }
  }

  private static final String W = "android:layout_width";
  private static final String H = "android:layout_height";
  private static final String MATCH = "match_parent";
  private static final String WRAP = "wrap_content";

  private static final List<Widget> ALL =
      Collections.unmodifiableList(
          Arrays.asList(
              new Widget("Layouts", "LinearLayout", "LinearLayout", true, W, MATCH, H, WRAP, "android:orientation", "vertical"),
              new Widget("Layouts", "FrameLayout", "FrameLayout", true, W, MATCH, H, WRAP),
              new Widget("Layouts", "RelativeLayout", "RelativeLayout", true, W, MATCH, H, WRAP),
              new Widget("Layouts", "ConstraintLayout", "androidx.constraintlayout.widget.ConstraintLayout", true, W, MATCH, H, WRAP),
              new Widget("Layouts", "VerticalGuideline", "androidx.constraintlayout.widget.Guideline", false, W, WRAP, H, WRAP, "android:orientation", "vertical", "app:layout_constraintGuide_percent", "0.5"),
              new Widget("Layouts", "HorizontalGuideline", "androidx.constraintlayout.widget.Guideline", false, W, WRAP, H, WRAP, "android:orientation", "horizontal", "app:layout_constraintGuide_percent", "0.5"),
              new Widget("Layouts", "ScrollView", "ScrollView", true, W, MATCH, H, WRAP),
              new Widget("Layouts", "HorizontalScrollView", "HorizontalScrollView", true, W, MATCH, H, WRAP),
              new Widget("Text", "TextView", "TextView", false, W, WRAP, H, WRAP, "android:text", "TextView"),
              new Widget("Text", "EditText", "EditText", false, W, MATCH, H, WRAP, "android:hint", "Text", "android:inputType", "text"),
              new Widget("Buttons", "Button", "Button", false, W, WRAP, H, WRAP, "android:text", "Button"),
              new Widget("Buttons", "ImageButton", "ImageButton", false, W, WRAP, H, WRAP),
              new Widget("Buttons", "CheckBox", "CheckBox", false, W, WRAP, H, WRAP, "android:text", "CheckBox"),
              new Widget("Buttons", "RadioButton", "RadioButton", false, W, WRAP, H, WRAP, "android:text", "RadioButton"),
              new Widget("Buttons", "Switch", "Switch", false, W, WRAP, H, WRAP, "android:text", "Switch"),
              new Widget("Widgets", "ImageView", "ImageView", false, W, WRAP, H, WRAP),
              new Widget("Widgets", "ProgressBar", "ProgressBar", false, W, WRAP, H, WRAP),
              new Widget("Widgets", "SeekBar", "SeekBar", false, W, MATCH, H, WRAP),
              new Widget("Widgets", "Spinner", "Spinner", false, W, MATCH, H, WRAP),
              new Widget("Widgets", "View", "View", false, W, MATCH, H, "1dp"),
              new Widget("Containers", "RecyclerView", "androidx.recyclerview.widget.RecyclerView", false, W, MATCH, H, MATCH),
              new Widget("Containers", "CardView", "androidx.cardview.widget.CardView", true, W, MATCH, H, WRAP),
              new Widget("Material", "MaterialButton", "com.google.android.material.button.MaterialButton", false, W, WRAP, H, WRAP, "android:text", "Button"),
              new Widget("Material", "TextInputLayout", "com.google.android.material.textfield.TextInputLayout", true, W, MATCH, H, WRAP),
              new Widget("Material", "FloatingActionButton", "com.google.android.material.floatingactionbutton.FloatingActionButton", false, W, WRAP, H, WRAP)));

  private WidgetCatalog() {}

  public static List<Widget> all() {
    return ALL;
  }

  /** The widget for a tag, or null. */
  public static Widget forTag(String tag) {
    for (Widget w : ALL) {
      if (w.tag.equals(tag)) {
        return w;
      }
    }
    return null;
  }

  /** True when the tag names a view that holds children (known layouts, plus names ending in Layout/Group). */
  public static boolean isContainer(String tag) {
    Widget known = forTag(tag);
    if (known != null) {
      return known.container;
    }
    String simple = tag.substring(tag.lastIndexOf('.') + 1);
    return simple.endsWith("Layout") || simple.endsWith("Group")
        || (simple.endsWith("View") && simple.startsWith("Scroll"));
  }

  /** The element text for a new widget, relative to its own indent: one attribute per line when there are more than two. */
  public static String snippet(Widget widget, String id) {
    List<String[]> attrs = widget.attributes();
    StringBuilder out = new StringBuilder("<").append(widget.tag);
    boolean multi = attrs.size() + (id == null ? 0 : 1) > 2;
    if (id != null) {
      attr(out, multi, "android:id", "@+id/" + id);
    }
    for (String[] a : attrs) {
      attr(out, multi, a[0], a[1]);
    }
    return out.append(" />").toString();
  }

  private static void attr(StringBuilder out, boolean multi, String name, String value) {
    out.append(multi ? "\n    " : " ").append(name).append("=\"").append(escape(value)).append('"');
  }

  static String escape(String value) {
    return value.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;");
  }
}
