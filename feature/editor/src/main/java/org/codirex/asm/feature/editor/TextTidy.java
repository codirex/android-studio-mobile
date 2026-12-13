package org.codirex.asm.feature.editor;

/**
 * Tidies the text of a file when it is saved, as the settings ask: trailing spaces and tabs are cut
 * from every line, and a final line break is added. The text on screen is not changed.
 */
final class TextTidy {

  private TextTidy() {}

  static String apply(String text, boolean trimTrailing, boolean finalNewline) {
    if (text == null || text.isEmpty() || !(trimTrailing || finalNewline)) {
      return text;
    }
    String result = text;
    if (trimTrailing) {
      StringBuilder out = new StringBuilder(text.length());
      int lineStart = 0;
      int length = text.length();
      while (lineStart <= length) {
        int lineEnd = text.indexOf('\n', lineStart);
        boolean last = lineEnd < 0;
        int end = last ? length : lineEnd;
        int contentEnd = end;
        boolean carriage = contentEnd > lineStart && text.charAt(contentEnd - 1) == '\r';
        if (carriage) {
          contentEnd--;
        }
        while (contentEnd > lineStart
            && (text.charAt(contentEnd - 1) == ' ' || text.charAt(contentEnd - 1) == '\t')) {
          contentEnd--;
        }
        out.append(text, lineStart, contentEnd);
        if (carriage) {
          out.append('\r');
        }
        if (last) {
          break;
        }
        out.append('\n');
        lineStart = lineEnd + 1;
      }
      result = out.toString();
    }
    if (finalNewline && !result.isEmpty() && result.charAt(result.length() - 1) != '\n') {
      result = result + "\n";
    }
    return result;
  }
}
