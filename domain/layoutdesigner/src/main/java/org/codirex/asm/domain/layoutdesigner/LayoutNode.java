package org.codirex.asm.domain.layoutdesigner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One element of a layout file with its place in the text. A node knows its attributes (with the
 * offsets of each one), its children and its parent, and is found again after the text changes by its
 * path: the indexes of the children from the root.
 */
public final class LayoutNode {

  /** One attribute as written: {@code android:id="@+id/title"}. */
  public static final class Attr {
    private final String name;
    private final String value;
    private final int start;
    private final int end;
    private final int valueStart;
    private final int valueEnd;

    Attr(String name, String value, int start, int end, int valueStart, int valueEnd) {
      this.name = name;
      this.value = value;
      this.start = start;
      this.end = end;
      this.valueStart = valueStart;
      this.valueEnd = valueEnd;
    }

    public String name() {
      return name;
    }

    public String value() {
      return value;
    }

    /** Offset of the first character of the name. */
    public int start() {
      return start;
    }

    /** Offset after the closing quote. */
    public int end() {
      return end;
    }

    /** Offset of the first character inside the quotes. */
    public int valueStart() {
      return valueStart;
    }

    /** Offset of the closing quote. */
    public int valueEnd() {
      return valueEnd;
    }
  }

  private final String tag;
  private final LayoutNode parent;
  private final List<Attr> attributes = new ArrayList<>();
  private final List<LayoutNode> children = new ArrayList<>();
  private int start;
  private int openEnd;
  private int end;
  private int closeStart = -1;
  private boolean selfClosing;

  LayoutNode(String tag, LayoutNode parent, int start) {
    this.tag = tag;
    this.parent = parent;
    this.start = start;
  }

  /** The tag name as written, for example {@code LinearLayout} or {@code com.google.android.material.button.MaterialButton}. */
  public String tag() {
    return tag;
  }

  /** The tag without its package: {@code Button} for {@code com.example.Button}. */
  public String simpleName() {
    int dot = tag.lastIndexOf('.');
    return dot < 0 ? tag : tag.substring(dot + 1);
  }

  public LayoutNode parent() {
    return parent;
  }

  public List<Attr> attributes() {
    return Collections.unmodifiableList(attributes);
  }

  public List<LayoutNode> children() {
    return Collections.unmodifiableList(children);
  }

  /** The value of an attribute by its full name ({@code android:text}), or null. */
  public String attr(String name) {
    for (Attr a : attributes) {
      if (a.name.equals(name)) {
        return a.value;
      }
    }
    return null;
  }

  public Attr attribute(String name) {
    for (Attr a : attributes) {
      if (a.name.equals(name)) {
        return a;
      }
    }
    return null;
  }

  /** The id without the prefix ({@code title} for {@code @+id/title}), or null. */
  public String id() {
    String value = attr("android:id");
    if (value == null) {
      return null;
    }
    int slash = value.indexOf('/');
    return slash < 0 ? value : value.substring(slash + 1);
  }

  /** Offset of the {@code <}. */
  public int start() {
    return start;
  }

  /** Offset after the {@code >} of the opening tag (or after {@code />}). */
  public int openEnd() {
    return openEnd;
  }

  /** Offset after the closing tag, or after {@code />}. */
  public int end() {
    return end;
  }

  /** Offset of the {@code </} of the closing tag, or -1 for a self-closing element. */
  public int closeStart() {
    return closeStart;
  }

  public boolean selfClosing() {
    return selfClosing;
  }

  /** The path from the root: the index of each ancestor among its siblings, ending with this node. */
  public int[] path() {
    List<Integer> reversed = new ArrayList<>();
    LayoutNode node = this;
    while (node.parent != null) {
      reversed.add(node.parent.children.indexOf(node));
      node = node.parent;
    }
    int[] out = new int[reversed.size()];
    for (int i = 0; i < out.length; i++) {
      out[i] = reversed.get(out.length - 1 - i);
    }
    return out;
  }

  /** True for the views that hold other views (it has children, or its tag names a known container). */
  public boolean isContainer() {
    return !children.isEmpty() || WidgetCatalog.isContainer(tag);
  }

  /** True when {@code other} is this node or lies below it. */
  public boolean contains(LayoutNode other) {
    for (LayoutNode n = other; n != null; n = n.parent) {
      if (n == this) {
        return true;
      }
    }
    return false;
  }

  void addAttribute(Attr attr) {
    attributes.add(attr);
  }

  void addChild(LayoutNode child) {
    children.add(child);
  }

  void opened(int openEnd, boolean selfClosing) {
    this.openEnd = openEnd;
    this.selfClosing = selfClosing;
    if (selfClosing) {
      this.end = openEnd;
    }
  }

  void closed(int closeStart, int end) {
    this.closeStart = closeStart;
    this.end = end;
  }
}
