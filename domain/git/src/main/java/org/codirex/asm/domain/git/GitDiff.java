package org.codirex.asm.domain.git;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A unified diff ({@code git diff}, {@code git show}) split into files, hunks and lines. */
public final class GitDiff {

  /** What a line of a hunk does. */
  public enum Kind {
    CONTEXT,
    ADDED,
    REMOVED,
    /** {@code \ No newline at end of file}. */
    NOTE
  }

  /** One line of a hunk, with its numbers (0 where the line is not on that side). */
  public static final class Line {
    private final Kind kind;
    private final String text;
    private final int oldNumber;
    private final int newNumber;

    Line(Kind kind, String text, int oldNumber, int newNumber) {
      this.kind = kind;
      this.text = text;
      this.oldNumber = oldNumber;
      this.newNumber = newNumber;
    }

    public Kind kind() {
      return kind;
    }

    /** The line without its leading {@code +}, {@code -} or space. */
    public String text() {
      return text;
    }

    public int oldNumber() {
      return oldNumber;
    }

    public int newNumber() {
      return newNumber;
    }
  }

  /** A run of changes with the lines around it. */
  public static final class Hunk {
    private final String header;
    private final int oldStart;
    private final int newStart;
    private final List<Line> lines = new ArrayList<>();
    private final List<String> raw = new ArrayList<>();

    Hunk(String header, int oldStart, int newStart) {
      this.header = header;
      this.oldStart = oldStart;
      this.newStart = newStart;
    }

    /** The whole {@code @@ -a,b +c,d @@ context} line. */
    public String header() {
      return header;
    }

    public int oldStart() {
      return oldStart;
    }

    public int newStart() {
      return newStart;
    }

    public List<Line> lines() {
      return Collections.unmodifiableList(lines);
    }
  }

  /** The changes of one file. */
  public static final class FileDiff {
    private String oldPath = "";
    private String newPath = "";
    private boolean binary;
    private boolean created;
    private boolean deleted;
    private final List<String> header = new ArrayList<>();
    private final List<Hunk> hunks = new ArrayList<>();

    /** The path to show: the new one, or the old one for a deleted file. */
    public String path() {
      return deleted || newPath.isEmpty() ? oldPath : newPath;
    }

    public String oldPath() {
      return oldPath;
    }

    public String newPath() {
      return newPath;
    }

    public boolean isBinary() {
      return binary;
    }

    public boolean isNew() {
      return created;
    }

    public boolean isDeleted() {
      return deleted;
    }

    public boolean isRenamed() {
      return !created && !deleted && !oldPath.equals(newPath);
    }

    public List<Hunk> hunks() {
      return Collections.unmodifiableList(hunks);
    }

    public int additions() {
      return count(Kind.ADDED);
    }

    public int deletions() {
      return count(Kind.REMOVED);
    }

    private int count(Kind kind) {
      int n = 0;
      for (Hunk h : hunks) {
        for (Line l : h.lines) {
          if (l.kind == kind) {
            n++;
          }
        }
      }
      return n;
    }

    /** A patch holding only {@code hunk}, for {@code git apply --cached} (stage) or {@code -R} (unstage). */
    public String patchOf(Hunk hunk) {
      StringBuilder out = new StringBuilder();
      for (String h : header) {
        out.append(h).append('\n');
      }
      out.append(hunk.header).append('\n');
      for (String r : hunk.raw) {
        out.append(r).append('\n');
      }
      return out.toString();
    }
  }

  private static final Pattern DIFF_LINE = Pattern.compile("^diff --git a/(.+) b/(.+)$");
  private static final Pattern HUNK = Pattern.compile("^@@ -(\\d+)(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@.*$");

  private GitDiff() {}

  /** Reads the text of a diff; an empty or null text gives no files. */
  public static List<FileDiff> parse(String text) {
    List<FileDiff> files = new ArrayList<>();
    if (text == null || text.isEmpty()) {
      return files;
    }
    String[] lines = text.split("\n", -1);
    int count = lines.length;
    if (count > 0 && lines[count - 1].isEmpty()) {
      count--;
    }
    FileDiff file = null;
    Hunk hunk = null;
    int oldNo = 0;
    int newNo = 0;
    for (int i = 0; i < count; i++) {
      String line = lines[i];
      Matcher d = DIFF_LINE.matcher(line);
      if (hunk == null || d.matches()) {
        if (d.matches()) {
          file = new FileDiff();
          file.oldPath = d.group(1);
          file.newPath = d.group(2);
          file.header.add(line);
          files.add(file);
          hunk = null;
          continue;
        }
      }
      if (file == null) {
        continue;
      }
      Matcher h = HUNK.matcher(line);
      if (h.matches()) {
        oldNo = Integer.parseInt(h.group(1));
        newNo = Integer.parseInt(h.group(2));
        hunk = new Hunk(line, oldNo, newNo);
        file.hunks.add(hunk);
        continue;
      }
      if (hunk == null) {
        file.header.add(line);
        if (line.startsWith("new file mode")) {
          file.created = true;
        } else if (line.startsWith("deleted file mode")) {
          file.deleted = true;
        } else if (line.startsWith("Binary files") || line.startsWith("GIT binary patch")) {
          file.binary = true;
        } else if (line.startsWith("rename to ")) {
          file.newPath = line.substring("rename to ".length());
        } else if (line.startsWith("rename from ")) {
          file.oldPath = line.substring("rename from ".length());
        }
        continue;
      }
      hunk.raw.add(line);
      char c = line.isEmpty() ? ' ' : line.charAt(0);
      String body = line.isEmpty() ? "" : line.substring(1);
      if (c == '+') {
        hunk.lines.add(new Line(Kind.ADDED, body, 0, newNo++));
      } else if (c == '-') {
        hunk.lines.add(new Line(Kind.REMOVED, body, oldNo++, 0));
      } else if (c == '\\') {
        hunk.lines.add(new Line(Kind.NOTE, line, 0, 0));
      } else {
        hunk.lines.add(new Line(Kind.CONTEXT, body, oldNo++, newNo++));
      }
    }
    return files;
  }
}
