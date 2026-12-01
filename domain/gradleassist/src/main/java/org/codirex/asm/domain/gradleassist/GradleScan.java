package org.codirex.asm.domain.gradleassist;

import java.util.ArrayList;
import java.util.List;

/**
 * One pass over a Gradle script (Groovy or Kotlin): which characters are comments, strings or
 * code, which blocks are open where, and the brackets that do not match. Built once per text.
 */
final class GradleScan {

  static final char CODE = 'n';
  static final char COMMENT = 'c';
  /** An opening quote (all of a triple quote). */
  static final char QUOTE = 'q';
  /** The content of a string. */
  static final char STRING = 's';
  /** A closing quote. */
  static final char END = 'Q';

  /** A problem of the structure: an offset and a message. */
  static final class Flaw {
    final int offset;
    final int length;
    final String message;

    Flaw(int offset, int length, String message) {
      this.offset = offset;
      this.length = length;
      this.message = message;
    }
  }

  final String text;
  final char[] kind;
  final List<Flaw> flaws = new ArrayList<>();
  private final int[] depth; // the index into blocks of the innermost open block, per offset
  private final List<String> blockNames = new ArrayList<>();
  private final List<Integer> blockParents = new ArrayList<>();

  private GradleScan(String text) {
    this.text = text;
    this.kind = new char[text.length()];
    this.depth = new int[text.length() + 1];
  }

  static GradleScan of(String text) {
    GradleScan scan = new GradleScan(text);
    scan.classify();
    scan.structure();
    return scan;
  }

  private void classify() {
    int n = text.length();
    int i = 0;
    while (i < n) {
      char c = text.charAt(i);
      if (c == '/' && i + 1 < n && text.charAt(i + 1) == '/') {
        while (i < n && text.charAt(i) != '\n') {
          kind[i++] = COMMENT;
        }
      } else if (c == '/' && i + 1 < n && text.charAt(i + 1) == '*') {
        int end = text.indexOf("*/", i + 2);
        int stop = end < 0 ? n : end + 2;
        while (i < stop) {
          kind[i++] = COMMENT;
        }
      } else if (c == '"' || c == '\'') {
        boolean triple = text.startsWith("" + c + c + c, i);
        int open = triple ? 3 : 1;
        int start = i;
        for (int k = 0; k < open; k++) {
          kind[i++] = QUOTE;
        }
        boolean closed = false;
        while (i < n) {
          char d = text.charAt(i);
          if (d == '\\' && i + 1 < n) {
            kind[i++] = STRING;
            kind[i++] = STRING;
            continue;
          }
          if (triple ? text.startsWith("" + c + c + c, i) : d == c) {
            for (int k = 0; k < open; k++) {
              kind[i++] = END;
            }
            closed = true;
            break;
          }
          if (!triple && d == '\n') {
            break;
          }
          kind[i++] = STRING;
        }
        if (!closed) {
          flaws.add(new Flaw(start, Math.max(1, i - start), "Unterminated string"));
        }
      } else {
        kind[i++] = CODE;
      }
    }
  }

  private void structure() {
    List<int[]> open = new ArrayList<>(); // {char, offset, blockIndex}
    int current = -1;
    for (int i = 0; i < text.length(); i++) {
      depth[i] = current;
      if (kind[i] != CODE) {
        continue;
      }
      char c = text.charAt(i);
      if (c == '{') {
        blockNames.add(nameBefore(i));
        blockParents.add(current);
        current = blockNames.size() - 1;
        open.add(new int[] {c, i, current});
      } else if (c == '(' || c == '[') {
        open.add(new int[] {c, i, -2});
      } else if (c == '}' || c == ')' || c == ']') {
        char want = c == '}' ? '{' : c == ')' ? '(' : '[';
        if (open.isEmpty() || open.get(open.size() - 1)[0] != want) {
          flaws.add(new Flaw(i, 1, "Unmatched '" + c + "'"));
          continue;
        }
        int[] top = open.remove(open.size() - 1);
        if (c == '}') {
          current = blockParents.get(top[2]);
        }
      }
    }
    depth[text.length()] = current;
    for (int[] left : open) {
      flaws.add(new Flaw(left[1], 1, "Unclosed '" + (char) left[0] + "'"));
    }
  }

  /** The names of the blocks open at an offset, outermost first. */
  List<String> blocksAt(int offset) {
    List<String> names = new ArrayList<>();
    int block = depth[Math.max(0, Math.min(offset, text.length()))];
    while (block >= 0) {
      names.add(0, blockNames.get(block));
      block = blockParents.get(block);
    }
    return names;
  }

  /** Whether the caret at {@code offset} is inside a string. */
  boolean inString(int offset) {
    return offset > 0 && offset <= text.length() && (kind[offset - 1] == STRING || kind[offset - 1] == QUOTE);
  }

  boolean inComment(int offset) {
    return offset > 0
        && offset <= text.length()
        && kind[offset - 1] == COMMENT
        && (offset == text.length() || text.charAt(offset - 1) != '\n');
  }

  /** The offset of the first character of the string content that holds the caret. */
  int stringStart(int offset) {
    int i = offset;
    while (i > 0 && kind[i - 1] == STRING) {
      i--;
    }
    return i;
  }

  /** The code of a line before a column with comments and strings blanked. */
  String maskedLine(int lineStart, int end) {
    StringBuilder sb = new StringBuilder();
    for (int i = lineStart; i < end; i++) {
      char k = kind[i];
      sb.append(k == CODE ? text.charAt(i) : k == QUOTE || k == END ? text.charAt(i) : ' ');
    }
    return sb.toString();
  }

  private boolean isWord(char c) {
    return Character.isLetterOrDigit(c) || c == '_' || c == '$';
  }

  /** The name of the block that a '{' at {@code brace} opens (its word, or the name argument). */
  private String nameBefore(int brace) {
    int j = brace - 1;
    while (j >= 0 && Character.isWhitespace(text.charAt(j))) {
      j--;
    }
    if (j < 0) {
      return "";
    }
    String argument = null;
    if (text.charAt(j) == ')' && kind[j] == CODE) {
      int close = j;
      int level = 0;
      int k = j;
      while (k >= 0) {
        if (kind[k] == CODE) {
          char c = text.charAt(k);
          if (c == ')') {
            level++;
          } else if (c == '(') {
            level--;
            if (level == 0) {
              break;
            }
          }
        }
        k--;
      }
      if (k < 0) {
        return "";
      }
      argument = firstString(k + 1, close);
      j = k - 1;
      while (j >= 0 && Character.isWhitespace(text.charAt(j))) {
        j--;
      }
    }
    int end = j + 1;
    while (j >= 0 && isWord(text.charAt(j)) && kind[j] == CODE) {
      j--;
    }
    String word = text.substring(j + 1, end);
    if (argument != null
        && (word.equals("getByName")
            || word.equals("create")
            || word.equals("register")
            || word.equals("named")
            || word.equals("maybeCreate")
            || word.equals("findByName"))) {
      return argument;
    }
    return word;
  }

  private String firstString(int from, int to) {
    int i = from;
    while (i < to && kind[i] != QUOTE) {
      i++;
    }
    while (i < to && kind[i] == QUOTE) {
      i++;
    }
    int start = i;
    while (i < to && kind[i] == STRING) {
      i++;
    }
    return start < i ? text.substring(start, i) : null;
  }

  /** Line (zero based) of an offset. */
  int lineOf(int offset) {
    int line = 0;
    for (int i = 0; i < offset && i < text.length(); i++) {
      if (text.charAt(i) == '\n') {
        line++;
      }
    }
    return line;
  }

  int lineStart(int offset) {
    return text.lastIndexOf('\n', Math.max(0, offset) - 1) + 1;
  }
}
