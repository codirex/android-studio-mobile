package org.codirex.asm.domain.layoutdesigner;

/**
 * Edits a layout file as text with the smallest change: add a view, move one, delete one, set an
 * attribute. Every method takes the whole text and returns the new text, or null when the edit is not
 * possible (the layout does not parse, a path does not exist, a view would be moved into itself).
 * Views are named by their path (see {@link LayoutNode#path()}), which stays valid for the text that
 * was given and must be taken again after an edit.
 */
public final class LayoutEditor {

  private static final String STEP = "    ";

  private LayoutEditor() {}

  /** Adds a new widget as child number {@code index} of the node at {@code parentPath}. */
  public static String add(String text, int[] parentPath, int index, WidgetCatalog.Widget widget) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode parent = root == null ? null : LayoutParser.find(root, parentPath);
    if (parent == null) {
      return null;
    }
    String id = freeId(root, widget.label());
    return insert(text, parent, index, WidgetCatalog.snippet(widget, id));
  }

  /** Adds an element without an {@code android:id}, for files that are not layouts such as drawables. */
  public static String addPlain(String text, int[] parentPath, int index, WidgetCatalog.Widget widget) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode parent = root == null ? null : LayoutParser.find(root, parentPath);
    if (parent == null) {
      return null;
    }
    return insert(text, parent, index, WidgetCatalog.snippet(widget, null));
  }

  /** Moves the node at {@code path} to be child number {@code index} of the node at {@code parentPath}. */
  public static String move(String text, int[] path, int[] parentPath, int index) {
    LayoutNode root = LayoutParser.parse(text);
    if (root == null) {
      return null;
    }
    LayoutNode node = LayoutParser.find(root, path);
    LayoutNode parent = LayoutParser.find(root, parentPath);
    if (node == null || parent == null || node.parent() == null || node.contains(parent)) {
      return null;
    }
    int at = index;
    if (node.parent() == parent && parent.children().indexOf(node) < index) {
      at = index - 1;
    }
    String element = reindent(text.substring(node.start(), node.end()), indentOf(text, node.start()), "");
    String without = remove(text, node);
    LayoutNode newRoot = LayoutParser.parse(without);
    if (newRoot == null) {
      return null;
    }
    int[] newParentPath = adjustedPath(root, parentPath, node);
    LayoutNode newParent = LayoutParser.find(newRoot, newParentPath);
    if (newParent == null) {
      return null;
    }
    return insert(without, newParent, Math.min(at, newParent.children().size()), element);
  }

  /** The path the node at {@code path} has after {@link #move} put it at {@code index} of {@code parentPath}. */
  public static int[] movedPath(String text, int[] path, int[] parentPath, int index) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    LayoutNode parent = root == null ? null : LayoutParser.find(root, parentPath);
    if (node == null || parent == null || node.parent() == null || node.contains(parent)) {
      return null;
    }
    int at = index;
    if (node.parent() == parent && parent.children().indexOf(node) < index) {
      at = index - 1;
    }
    int remaining = parent.children().size() - (node.parent() == parent ? 1 : 0);
    int[] newParent = adjustedPath(root, parentPath, node);
    int[] out = java.util.Arrays.copyOf(newParent, newParent.length + 1);
    out[newParent.length] = Math.max(0, Math.min(at, remaining));
    return out;
  }

  /** Removes the node at {@code path} (not the root). */
  public static String delete(String text, int[] path) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    if (node == null || node.parent() == null) {
      return null;
    }
    return remove(text, node);
  }

  /** Sets an attribute of the node at {@code path}; a null or empty value removes it. */
  public static String setAttribute(String text, int[] path, String name, String value) {
    LayoutNode root = LayoutParser.parse(text);
    LayoutNode node = root == null ? null : LayoutParser.find(root, path);
    if (node == null) {
      return null;
    }
    LayoutNode.Attr existing = node.attribute(name);
    boolean remove = value == null || value.isEmpty();
    if (existing != null) {
      if (!remove) {
        return text.substring(0, existing.valueStart()) + WidgetCatalog.escape(value) + text.substring(existing.valueEnd());
      }
      int from = existing.start();
      int to = existing.end();
      int lineStart = text.lastIndexOf('\n', from - 1) + 1;
      boolean ownLine = text.substring(lineStart, from).trim().isEmpty();
      int lineEnd = text.indexOf('\n', to);
      if (lineEnd < 0) {
        lineEnd = text.length();
      }
      if (ownLine && text.substring(to, lineEnd).trim().isEmpty()) {
        return text.substring(0, lineStart) + text.substring(Math.min(lineEnd + 1, text.length()));
      }
      while (from > 0 && text.charAt(from - 1) == ' ') {
        from--;
      }
      return text.substring(0, from) + text.substring(to);
    }
    if (remove) {
      return text;
    }
    int insertAt = node.openEnd() - (node.selfClosing() ? 2 : 1);
    while (insertAt > node.start() && Character.isWhitespace(text.charAt(insertAt - 1))) {
      insertAt--;
    }
    boolean multi = !node.attributes().isEmpty()
        && text.substring(node.start(), node.attributes().get(0).start()).indexOf('\n') >= 0
        || node.attributes().size() > 2;
    String pair = name + "=\"" + WidgetCatalog.escape(value) + "\"";
    String separator;
    if (multi && !node.attributes().isEmpty()) {
      LayoutNode.Attr last = node.attributes().get(node.attributes().size() - 1);
      separator = "\n" + indentOf(text, last.start()) ;
      if (!text.substring(text.lastIndexOf('\n', last.start() - 1) + 1, last.start()).trim().isEmpty()) {
        separator = "\n" + indentOf(text, node.start()) + STEP + STEP;
      }
    } else {
      separator = " ";
    }
    return text.substring(0, insertAt) + separator + pair + text.substring(insertAt);
  }

  /** An id like {@code textView}, or {@code textView2} when that one is taken. */
  static String freeId(LayoutNode root, String label) {
    String base = Character.toLowerCase(label.charAt(0)) + label.substring(1);
    java.util.Set<String> used = new java.util.HashSet<>();
    collectIds(root, used);
    String id = base;
    for (int n = 2; used.contains(id); n++) {
      id = base + n;
    }
    return id;
  }

  private static void collectIds(LayoutNode node, java.util.Set<String> out) {
    String id = node.id();
    if (id != null) {
      out.add(id);
    }
    for (LayoutNode child : node.children()) {
      collectIds(child, out);
    }
  }

  /** The path of {@code parentPath} after {@code removed} is taken out of the tree. */
  private static int[] adjustedPath(LayoutNode root, int[] parentPath, LayoutNode removed) {
    int[] removedPath = removed.path();
    int[] out = parentPath.clone();
    int depth = removedPath.length - 1;
    if (out.length > depth) {
      boolean sameBranch = true;
      for (int i = 0; i < depth; i++) {
        if (out[i] != removedPath[i]) {
          sameBranch = false;
          break;
        }
      }
      if (sameBranch && out[depth] > removedPath[depth]) {
        out[depth]--;
      }
    }
    return out;
  }

  private static String insert(String text, LayoutNode parent, int index, String element) {
    int count = parent.children().size();
    int at = Math.max(0, Math.min(index, count));
    String parentIndent = indentOf(text, parent.start());
    String childIndent = childIndent(text, parent);
    String block = indentLines(element, childIndent);
    if (parent.selfClosing()) {
      int gt = parent.openEnd() - 2;
      while (gt > parent.start() && Character.isWhitespace(text.charAt(gt - 1))) {
        gt--;
      }
      return text.substring(0, gt) + ">\n" + block + "\n" + parentIndent + "</" + parent.tag() + ">"
          + text.substring(parent.end());
    }
    if (at < count) {
      LayoutNode before = parent.children().get(at);
      int lineStart = text.lastIndexOf('\n', before.start() - 1) + 1;
      if (text.substring(lineStart, before.start()).trim().isEmpty()) {
        return text.substring(0, lineStart) + block + "\n" + text.substring(lineStart);
      }
      return text.substring(0, before.start()) + element + "\n" + childIndent + text.substring(before.start());
    }
    int close = parent.closeStart();
    int lineStart = text.lastIndexOf('\n', close - 1) + 1;
    if (text.substring(lineStart, close).trim().isEmpty()) {
      int tail = lastContentEnd(text, parent);
      return text.substring(0, tail) + "\n" + block + text.substring(tail);
    }
    return text.substring(0, close) + "\n" + block + "\n" + parentIndent + text.substring(close);
  }

  /** The end of the last thing inside the element before its closing tag line (the last child or the open tag). */
  private static int lastContentEnd(String text, LayoutNode parent) {
    if (parent.children().isEmpty()) {
      return parent.openEnd();
    }
    return parent.children().get(parent.children().size() - 1).end();
  }

  private static String remove(String text, LayoutNode node) {
    int from = node.start();
    int to = node.end();
    int lineStart = text.lastIndexOf('\n', from - 1) + 1;
    int lineEnd = text.indexOf('\n', to);
    if (lineEnd < 0) {
      lineEnd = text.length();
    }
    if (text.substring(lineStart, from).trim().isEmpty() && text.substring(to, lineEnd).trim().isEmpty()) {
      from = lineStart;
      to = Math.min(lineEnd + 1, text.length());
    }
    return text.substring(0, from) + text.substring(to);
  }

  private static String childIndent(String text, LayoutNode parent) {
    for (LayoutNode child : parent.children()) {
      int lineStart = text.lastIndexOf('\n', child.start() - 1) + 1;
      if (text.substring(lineStart, child.start()).trim().isEmpty()) {
        return text.substring(lineStart, child.start());
      }
    }
    return indentOf(text, parent.start()) + STEP;
  }

  /** The white space that starts the line which holds {@code offset}. */
  private static String indentOf(String text, int offset) {
    int lineStart = text.lastIndexOf('\n', offset - 1) + 1;
    int end = lineStart;
    while (end < text.length() && (text.charAt(end) == ' ' || text.charAt(end) == '\t')) {
      end++;
    }
    return text.substring(lineStart, Math.min(end, offset));
  }

  private static String indentLines(String element, String indent) {
    String[] lines = element.split("\n", -1);
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < lines.length; i++) {
      if (i > 0) {
        out.append('\n');
      }
      out.append(indent).append(lines[i]);
    }
    return out.toString();
  }

  private static String reindent(String element, String oldIndent, String newIndent) {
    String[] lines = element.split("\n", -1);
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < lines.length; i++) {
      String line = lines[i];
      if (i > 0) {
        out.append('\n');
        if (line.startsWith(oldIndent)) {
          line = line.substring(oldIndent.length());
        }
        out.append(newIndent);
      }
      out.append(line);
    }
    return out.toString();
  }
}
