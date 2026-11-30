package org.codirex.asm.domain.lsp;

import java.util.ArrayList;
import java.util.List;

/** Applies the edits of a server to a text that is not in an editor (a file on disk). */
public final class TextEdits {

  private TextEdits() {}

  /**
   * The text after the edits, which refer to the positions of the original text (zero based line
   * and character). They may come in any order; edits that overlap are the server's mistake and are
   * applied as far as they fit.
   */
  public static String apply(String text, List<TextEdit> edits) {
    List<Integer> lineStarts = new ArrayList<>();
    lineStarts.add(0);
    for (int i = 0; i < text.length(); i++) {
      if (text.charAt(i) == '\n') {
        lineStarts.add(i + 1);
      }
    }
    List<TextEdit> ordered = new ArrayList<>(edits);
    ordered.sort(
        (a, b) ->
            a.startLine() != b.startLine()
                ? Integer.compare(b.startLine(), a.startLine())
                : Integer.compare(b.startCharacter(), a.startCharacter()));
    StringBuilder out = new StringBuilder(text);
    int limit = text.length();
    for (TextEdit edit : ordered) {
      int start = offset(text, lineStarts, edit.startLine(), edit.startCharacter());
      int end = offset(text, lineStarts, edit.endLine(), edit.endCharacter());
      if (end < start || end > limit) {
        continue;
      }
      out.replace(start, end, edit.newText());
      limit = start;
    }
    return out.toString();
  }

  private static int offset(String text, List<Integer> lineStarts, int line, int character) {
    if (line >= lineStarts.size()) {
      return text.length();
    }
    int start = lineStarts.get(line);
    int lineEnd = line + 1 < lineStarts.size() ? lineStarts.get(line + 1) - 1 : text.length();
    return Math.min(start + character, lineEnd);
  }
}
