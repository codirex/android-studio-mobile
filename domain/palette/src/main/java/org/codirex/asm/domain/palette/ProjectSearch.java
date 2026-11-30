package org.codirex.asm.domain.palette;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Searches the text of the files of a project ("find in files"). It reads the same files as
 * {@link FileIndex} lists, skips binary files and big ones, and reports the first match of each
 * line. Plain text by default; a regular expression on request. The caller can cancel it, so a
 * newer query does not wait for an older one.
 */
public final class ProjectSearch {

  private static final long MAX_FILE_BYTES = 1_000_000;
  private static final int MAX_FILES = 20_000;
  private static final int MAX_SHOWN = 200;
  private static final int LEAD = 60;

  private ProjectSearch() {}

  /** One matching line. Immutable. */
  public static final class Hit {
    private final String path;
    private final int line;
    private final int column;
    private final String text;
    private final int matchStart;
    private final int matchEnd;

    Hit(String path, int line, int column, String text, int matchStart, int matchEnd) {
      this.path = path;
      this.line = line;
      this.column = column;
      this.text = text;
      this.matchStart = matchStart;
      this.matchEnd = matchEnd;
    }

    /** The file, relative to the project, with {@code /}. */
    public String path() {
      return path;
    }

    /** 1-based. */
    public int line() {
      return line;
    }

    /** 1-based column of the match in the original line. */
    public int column() {
      return column;
    }

    /** The line, without its leading blanks and cut around the match when it is long. */
    public String text() {
      return text;
    }

    /** Where the match starts in {@link #text()}. */
    public int matchStart() {
      return matchStart;
    }

    /** Where the match ends (exclusive) in {@link #text()}. */
    public int matchEnd() {
      return matchEnd;
    }
  }

  /**
   * The matching lines under {@code root}, in file order, at most {@code maxHits}.
   *
   * @throws java.util.regex.PatternSyntaxException when {@code regex} is set and the query is not
   *     a valid expression
   */
  public static List<Hit> search(
      File root,
      String query,
      boolean matchCase,
      boolean regex,
      int maxHits,
      BooleanSupplier cancelled) {
    List<Hit> hits = new ArrayList<>();
    if (query.isEmpty()) {
      return hits;
    }
    int flags = matchCase ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    Pattern pattern = Pattern.compile(regex ? query : Pattern.quote(query), flags);
    for (String path : FileIndex.list(root, MAX_FILES)) {
      if (hits.size() >= maxHits || cancelled.getAsBoolean()) {
        break;
      }
      File file = new File(root, path);
      if (file.length() > MAX_FILE_BYTES) {
        continue;
      }
      try {
        scan(file, path, pattern, hits, maxHits, cancelled);
      } catch (IOException e) {
        // An unreadable file has nothing to show; the next one may.
      }
    }
    return hits;
  }

  private static void scan(
      File file,
      String path,
      Pattern pattern,
      List<Hit> hits,
      int maxHits,
      BooleanSupplier cancelled)
      throws IOException {
    try (InputStream in = new FileInputStream(file)) {
      byte[] head = new byte[4096];
      int read = in.read(head);
      for (int i = 0; i < read; i++) {
        if (head[i] == 0) {
          return; // binary
        }
      }
    }
    try (BufferedReader reader =
        new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
      String line;
      int number = 0;
      while ((line = reader.readLine()) != null) {
        number++;
        Matcher m = pattern.matcher(line);
        if (m.find() && m.end() > m.start()) {
          hits.add(hit(path, number, line, m.start(), m.end()));
          if (hits.size() >= maxHits) {
            return;
          }
        }
        if ((number & 1023) == 0 && cancelled.getAsBoolean()) {
          return;
        }
      }
    }
  }

  private static Hit hit(String path, int number, String line, int start, int end) {
    int lead = 0;
    while (lead < line.length() && lead < start && Character.isWhitespace(line.charAt(lead))) {
      lead++;
    }
    String shown = line.substring(lead);
    int from = start - lead;
    int to = end - lead;
    String prefix = "";
    if (from > LEAD) {
      shown = shown.substring(from - LEAD);
      to -= from - LEAD;
      from = LEAD;
      prefix = "…";
    }
    if (shown.length() > MAX_SHOWN) {
      shown = shown.substring(0, MAX_SHOWN);
    }
    from += prefix.length();
    to = Math.min(to + prefix.length(), prefix.length() + shown.length());
    return new Hit(path, number, start + 1, prefix + shown, from, to);
  }
}
