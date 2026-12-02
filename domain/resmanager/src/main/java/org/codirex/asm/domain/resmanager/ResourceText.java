package org.codirex.asm.domain.resmanager;

/** Conversions between the text in a values file and the text a person types. */
final class ResourceText {

  private ResourceText() {}

  /** Resolves XML entities and, for strings, the backslash escapes of Android. */
  static String read(String type, String raw) {
    if (raw.indexOf('<') >= 0) {
      return raw;
    }
    String text = decodeXml(raw);
    return type.equals("string") ? unescape(text) : text.trim();
  }

  /** The text to put between the tags for {@code value}. Markup is kept when {@code rich}. */
  static String write(String type, String value, boolean rich) {
    if (rich) {
      return value;
    }
    String xml = value.replace("&", "&amp;").replace("<", "&lt;");
    return type.equals("string") ? escape(xml) : xml.trim();
  }

  private static String decodeXml(String raw) {
    if (raw.indexOf('&') < 0) {
      return raw;
    }
    return raw.replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&");
  }

  private static String unescape(String text) {
    if (text.indexOf('\\') < 0) {
      return text;
    }
    StringBuilder out = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c != '\\' || i + 1 >= text.length()) {
        out.append(c);
        continue;
      }
      char next = text.charAt(++i);
      switch (next) {
        case 'n':
          out.append('\n');
          break;
        case 't':
          out.append('\t');
          break;
        case 'u':
          if (isHex(text, i + 1, 4)) {
            out.append((char) Integer.parseInt(text.substring(i + 1, i + 5), 16));
            i += 4;
          } else {
            out.append("\\u");
          }
          break;
        default:
          out.append(next);
      }
    }
    return out.toString();
  }

  private static boolean isHex(String text, int from, int count) {
    if (from + count > text.length()) {
      return false;
    }
    for (int i = from; i < from + count; i++) {
      if (Character.digit(text.charAt(i), 16) < 0) {
        return false;
      }
    }
    return true;
  }

  private static String escape(String text) {
    StringBuilder out = new StringBuilder(text.length() + 8);
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      switch (c) {
        case '\\':
          out.append("\\\\");
          break;
        case '\'':
          out.append("\\'");
          break;
        case '"':
          out.append("\\\"");
          break;
        case '\n':
          out.append("\\n");
          break;
        case '\t':
          out.append("\\t");
          break;
        case '@':
        case '?':
          out.append(i == 0 ? "\\" : "").append(c);
          break;
        default:
          out.append(c);
      }
    }
    return out.toString();
  }
}
