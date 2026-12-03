package org.codirex.asm.domain.layoutdesigner;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Palette entries for the views the project and its libraries offer (ADR-0040): their class names
 * come from the library index of the Gradle sync, and each becomes a widget that writes the full
 * class name as the tag. Views the built-in palette already has are left out.
 */
public final class CustomWidgets {

  /** The group of views that come from a library. */
  public static final String LIBRARIES = "Libraries";

  /** The group of the project's own views. */
  public static final String PROJECT = "Project";

  private static final String[] LIBRARY_PREFIXES = {
    "androidx.", "com.google.", "com.android.", "android.support.", "kotlin", "org.jetbrains."
  };

  private CustomWidgets() {}

  /** One widget for a fully qualified view class. */
  public static WidgetCatalog.Widget of(String className) {
    String simple = className.substring(className.lastIndexOf('.') + 1);
    boolean container = WidgetCatalog.isContainer(className);
    String group = isLibrary(className) ? LIBRARIES : PROJECT;
    if (container) {
      return new WidgetCatalog.Widget(
          group, simple, className, true, "android:layout_width", "match_parent", "android:layout_height", "wrap_content");
    }
    return new WidgetCatalog.Widget(
        group, simple, className, false, "android:layout_width", "wrap_content", "android:layout_height", "wrap_content");
  }

  /** The widgets for class names, sorted by group and name, without the built-in ones. */
  public static List<WidgetCatalog.Widget> of(Collection<String> classNames) {
    List<WidgetCatalog.Widget> out = new ArrayList<>();
    for (String name : classNames) {
      if (name == null || name.indexOf('.') < 0 || WidgetCatalog.forTag(name) != null) {
        continue;
      }
      out.add(of(name));
    }
    Collections.sort(
        out,
        new Comparator<WidgetCatalog.Widget>() {
          @Override
          public int compare(WidgetCatalog.Widget a, WidgetCatalog.Widget b) {
            int g = a.group().compareTo(b.group());
            return g != 0 ? g : a.label().compareToIgnoreCase(b.label());
          }
        });
    return out;
  }

  static boolean isLibrary(String className) {
    for (String prefix : LIBRARY_PREFIXES) {
      if (className.startsWith(prefix)) {
        return true;
      }
    }
    return false;
  }
}
