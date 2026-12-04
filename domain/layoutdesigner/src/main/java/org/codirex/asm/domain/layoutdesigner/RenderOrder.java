package org.codirex.asm.domain.layoutdesigner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The order in which the layout inflater creates the views of a layout (ADR-0040): the elements in
 * document order, except those it handles itself and that make no view of their own. The preview
 * process numbers the views it creates in this order, so a number there is the same element here.
 */
public final class RenderOrder {

  private static final Set<String> NO_VIEW =
      new HashSet<>(Arrays.asList("include", "merge", "requestFocus", "tag"));

  private RenderOrder() {}

  /** The elements that become views, in the order they are created. */
  public static List<LayoutNode> nodes(LayoutNode root) {
    List<LayoutNode> list = new ArrayList<>();
    if (root != null) {
      collect(root, list);
    }
    return list;
  }

  /** Whether the root element is {@code <merge>}, whose children are added to the parent. */
  public static boolean isMerge(LayoutNode root) {
    return root != null && "merge".equals(root.tag());
  }

  private static void collect(LayoutNode node, List<LayoutNode> list) {
    if (!NO_VIEW.contains(node.tag())) {
      list.add(node);
    }
    for (LayoutNode child : node.children()) {
      collect(child, list);
    }
  }
}
