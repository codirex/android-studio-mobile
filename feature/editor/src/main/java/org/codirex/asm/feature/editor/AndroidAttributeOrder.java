package org.codirex.asm.feature.editor;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts the attributes of every element of an Android XML file in the order Android Studio uses:
 * namespaces, id, style, width and height, the other layout attributes, then the other android:
 * ones, then app: and tools:. The spaces and line breaks between attributes stay where they are,
 * only the attributes move. An element with anything unusual in its tag is left alone.
 */
final class AndroidAttributeOrder {

  private AndroidAttributeOrder() {}

  /** Whether the file is one whose attribute order the setting is about. */
  static boolean appliesTo(String path) {
    if (path == null || !path.endsWith(".xml")) {
      return false;
    }
    if (path.endsWith("AndroidManifest.xml")) {
      return true;
    }
    return path.contains("/res/") && !path.contains("/res/values");
  }

  static String apply(String xml) {
    if (xml == null || xml.isEmpty()) {
      return xml;
    }
    StringBuilder out = new StringBuilder(xml.length());
    int i = 0;
    int n = xml.length();
    while (i < n) {
      char c = xml.charAt(i);
      if (c != '<') {
        out.append(c);
        i++;
        continue;
      }
      if (xml.startsWith("<!--", i)) {
        i = copyUntil(xml, i, "-->", out);
      } else if (xml.startsWith("<![CDATA[", i)) {
        i = copyUntil(xml, i, "]]>", out);
      } else if (xml.startsWith("<?", i)) {
        i = copyUntil(xml, i, "?>", out);
      } else if (i + 1 < n && isNameStart(xml.charAt(i + 1))) {
        i = tag(xml, i, out);
      } else {
        out.append(c);
        i++;
      }
    }
    return out.toString();
  }

  private static int copyUntil(String xml, int from, String end, StringBuilder out) {
    int close = xml.indexOf(end, from);
    int stop = close < 0 ? xml.length() : close + end.length();
    out.append(xml, from, stop);
    return stop;
  }

  private static boolean isNameStart(char c) {
    return Character.isLetter(c) || c == '_' || c == ':';
  }

  /** Copies one start tag, with its attributes in the new order when it can be read safely. */
  private static int tag(String xml, int start, StringBuilder out) {
    int n = xml.length();
    int i = start + 1;
    while (i < n && !Character.isWhitespace(xml.charAt(i)) && xml.charAt(i) != '>' && xml.charAt(i) != '/') {
      i++;
    }
    int nameEnd = i;
    List<String> separators = new ArrayList<>();
    List<String> attributes = new ArrayList<>();
    List<String> names = new ArrayList<>();
    String tail = null;
    while (true) {
      int spaceStart = i;
      while (i < n && Character.isWhitespace(xml.charAt(i))) {
        i++;
      }
      String space = xml.substring(spaceStart, i);
      if (i >= n) {
        return unchanged(xml, start, out);
      }
      char c = xml.charAt(i);
      if (c == '>') {
        tail = space + ">";
        i++;
        break;
      }
      if (c == '/' && i + 1 < n && xml.charAt(i + 1) == '>') {
        tail = space + "/>";
        i += 2;
        break;
      }
      if (space.isEmpty()) {
        return unchanged(xml, start, out);
      }
      int attributeStart = i;
      while (i < n
          && !Character.isWhitespace(xml.charAt(i))
          && xml.charAt(i) != '='
          && xml.charAt(i) != '>'
          && xml.charAt(i) != '/') {
        i++;
      }
      String name = xml.substring(attributeStart, i);
      if (name.isEmpty()) {
        return unchanged(xml, start, out);
      }
      while (i < n && Character.isWhitespace(xml.charAt(i))) {
        i++;
      }
      if (i >= n || xml.charAt(i) != '=') {
        return unchanged(xml, start, out);
      }
      i++;
      while (i < n && Character.isWhitespace(xml.charAt(i))) {
        i++;
      }
      if (i >= n || (xml.charAt(i) != '"' && xml.charAt(i) != '\'')) {
        return unchanged(xml, start, out);
      }
      int close = xml.indexOf(xml.charAt(i), i + 1);
      if (close < 0) {
        return unchanged(xml, start, out);
      }
      i = close + 1;
      separators.add(space);
      attributes.add(xml.substring(attributeStart, i));
      names.add(name);
    }
    List<Integer> order = new ArrayList<>();
    for (int k = 0; k < names.size(); k++) {
      order.add(k);
    }
    order.sort((a, b) -> Integer.compare(rank(names.get(a)), rank(names.get(b))));
    out.append(xml, start, nameEnd);
    for (int k = 0; k < order.size(); k++) {
      out.append(separators.get(k)).append(attributes.get(order.get(k)));
    }
    out.append(tail);
    return i;
  }

  private static int unchanged(String xml, int start, StringBuilder out) {
    out.append('<');
    return start + 1;
  }

  private static int rank(String name) {
    if ("xmlns:android".equals(name)) {
      return 0;
    }
    if ("xmlns".equals(name) || name.startsWith("xmlns:")) {
      return 1;
    }
    if ("android:id".equals(name)) {
      return 2;
    }
    if ("style".equals(name)) {
      return 3;
    }
    if ("android:layout_width".equals(name)) {
      return 4;
    }
    if ("android:layout_height".equals(name)) {
      return 5;
    }
    if (name.startsWith("android:layout_")) {
      return 6;
    }
    if (name.startsWith("android:")) {
      return 7;
    }
    if (name.startsWith("app:")) {
      return 8;
    }
    if (name.startsWith("tools:")) {
      return 9;
    }
    return 10;
  }
}
