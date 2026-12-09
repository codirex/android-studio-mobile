package org.codirex.asm.domain.git;

import java.util.ArrayList;
import java.util.List;

/** The lines of a file with the commit that last changed each, from {@code git blame --line-porcelain}. */
public final class GitBlame {

  private GitBlame() {}

  /** One line of the file. */
  public static final class Line {
    private final String hash;
    private final String author;
    private final String text;

    Line(String hash, String author, String text) {
      this.hash = hash;
      this.author = author;
      this.text = text;
    }

    public String hash() {
      return hash;
    }

    public String shortHash() {
      return hash.length() > 8 ? hash.substring(0, 8) : hash;
    }

    public String author() {
      return author;
    }

    public String text() {
      return text;
    }

    /** False for a line that is not committed yet. */
    public boolean committed() {
      for (int i = 0; i < hash.length(); i++) {
        if (hash.charAt(i) != '0') {
          return true;
        }
      }
      return false;
    }
  }

  public static List<Line> parse(String output) {
    List<Line> lines = new ArrayList<>();
    if (output == null) {
      return lines;
    }
    String hash = null;
    String author = "";
    for (String raw : output.split("\n", -1)) {
      if (raw.startsWith("\t")) {
        if (hash != null) {
          lines.add(new Line(hash, author, raw.substring(1)));
        }
        hash = null;
        author = "";
      } else if (raw.length() >= 41 && raw.charAt(40) == ' ' && isHash(raw.substring(0, 40))) {
        hash = raw.substring(0, 40);
      } else if (raw.startsWith("author ")) {
        author = raw.substring(7);
      }
    }
    return lines;
  }

  private static boolean isHash(String s) {
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f'))) {
        return false;
      }
    }
    return true;
  }
}
