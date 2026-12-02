package org.codirex.asm.domain.layoutdesigner;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Reads a layout file into a tree of {@link LayoutNode}s that remember their offsets. It is made for
 * editing: it skips comments, the prolog and CDATA, ignores text between elements, and gives up
 * (returns null) on markup that does not close properly, so a half-typed file never gets edited.
 */
public final class LayoutParser {

  private LayoutParser() {}

  /** The root element, or null when the text is not a well-formed layout. */
  public static LayoutNode parse(String text) {
    Deque<LayoutNode> open = new ArrayDeque<>();
    LayoutNode root = null;
    int i = 0;
    int n = text.length();
    while (i < n) {
      int lt = text.indexOf('<', i);
      if (lt < 0) {
        break;
      }
      if (text.startsWith("<!--", lt)) {
        int close = text.indexOf("-->", lt + 4);
        if (close < 0) {
          return null;
        }
        i = close + 3;
      } else if (text.startsWith("<![CDATA[", lt)) {
        int close = text.indexOf("]]>", lt + 9);
        if (close < 0) {
          return null;
        }
        i = close + 3;
      } else if (text.startsWith("<?", lt)) {
        int close = text.indexOf("?>", lt + 2);
        if (close < 0) {
          return null;
        }
        i = close + 2;
      } else if (text.startsWith("<!", lt)) {
        int close = text.indexOf('>', lt + 2);
        if (close < 0) {
          return null;
        }
        i = close + 1;
      } else if (text.startsWith("</", lt)) {
        int gt = text.indexOf('>', lt + 2);
        if (gt < 0 || open.isEmpty()) {
          return null;
        }
        String name = text.substring(lt + 2, gt).trim();
        LayoutNode node = open.pop();
        if (!node.tag().equals(name)) {
          return null;
        }
        node.closed(lt, gt + 1);
        i = gt + 1;
      } else {
        int nameEnd = lt + 1;
        while (nameEnd < n && !Character.isWhitespace(text.charAt(nameEnd))
            && text.charAt(nameEnd) != '>' && text.charAt(nameEnd) != '/') {
          nameEnd++;
        }
        if (nameEnd == lt + 1 || nameEnd >= n) {
          return null;
        }
        LayoutNode parent = open.peek();
        if (parent == null && root != null) {
          return null;
        }
        LayoutNode node = new LayoutNode(text.substring(lt + 1, nameEnd), parent, lt);
        int p = nameEnd;
        boolean selfClosing = false;
        boolean finished = false;
        while (p < n && !finished) {
          char c = text.charAt(p);
          if (Character.isWhitespace(c)) {
            p++;
          } else if (c == '>') {
            p++;
            finished = true;
          } else if (c == '/' && p + 1 < n && text.charAt(p + 1) == '>') {
            p += 2;
            selfClosing = true;
            finished = true;
          } else {
            int nameStart = p;
            while (p < n && text.charAt(p) != '=' && !Character.isWhitespace(text.charAt(p))
                && text.charAt(p) != '>' && text.charAt(p) != '/') {
              p++;
            }
            String attrName = text.substring(nameStart, p);
            while (p < n && Character.isWhitespace(text.charAt(p))) {
              p++;
            }
            if (attrName.isEmpty() || p >= n || text.charAt(p) != '=') {
              return null;
            }
            p++;
            while (p < n && Character.isWhitespace(text.charAt(p))) {
              p++;
            }
            if (p >= n || (text.charAt(p) != '"' && text.charAt(p) != '\'')) {
              return null;
            }
            char quote = text.charAt(p);
            int valueEnd = text.indexOf(quote, p + 1);
            if (valueEnd < 0) {
              return null;
            }
            node.addAttribute(
                new LayoutNode.Attr(
                    attrName, text.substring(p + 1, valueEnd), nameStart, valueEnd + 1, p + 1, valueEnd));
            p = valueEnd + 1;
          }
        }
        if (!finished) {
          return null;
        }
        node.opened(p, selfClosing);
        if (parent != null) {
          parent.addChild(node);
        } else {
          root = node;
        }
        if (!selfClosing) {
          open.push(node);
        }
        i = p;
      }
    }
    return open.isEmpty() ? root : null;
  }

  /** The node at {@code path} below {@code root}, or null. */
  public static LayoutNode find(LayoutNode root, int[] path) {
    LayoutNode node = root;
    for (int index : path) {
      if (node == null || index < 0 || index >= node.children().size()) {
        return null;
      }
      node = node.children().get(index);
    }
    return node;
  }
}
