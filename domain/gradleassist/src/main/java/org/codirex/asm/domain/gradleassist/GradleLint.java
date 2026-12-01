package org.codirex.asm.domain.gradleassist;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Problems of a Gradle script that are certain without running Gradle: brackets and quotes that do
 * not match, and things that were removed from Gradle or the Android plugin.
 */
public final class GradleLint {

  public enum Severity {
    ERROR,
    WARNING,
    HINT
  }

  /** A problem: lines and columns count from zero. */
  public static final class Issue {
    private final int line;
    private final int column;
    private final int endColumn;
    private final Severity severity;
    private final String message;

    Issue(int line, int column, int endColumn, Severity severity, String message) {
      this.line = line;
      this.column = column;
      this.endColumn = endColumn;
      this.severity = severity;
      this.message = message;
    }

    public int line() {
      return line;
    }

    public int column() {
      return column;
    }

    public int endColumn() {
      return endColumn;
    }

    public Severity severity() {
      return severity;
    }

    public String message() {
      return message;
    }
  }

  private static final Pattern REMOVED_CONFIGURATION =
      Pattern.compile("(?m)^\\s*(compile|testCompile|androidTestCompile|provided|apk)\\b(?=\\s*[('\"])");
  private static final Pattern JCENTER = Pattern.compile("\\bjcenter\\s*\\(\\s*\\)");
  private static final Pattern OLD_SDK =
      Pattern.compile("\\b(minSdkVersion|targetSdkVersion|compileSdkVersion)\\b");

  private GradleLint() {}

  public static List<Issue> check(String text) {
    GradleScan scan = GradleScan.of(text);
    List<Issue> out = new ArrayList<>();
    for (GradleScan.Flaw flaw : scan.flaws) {
      add(scan, out, flaw.offset, flaw.length, Severity.ERROR, flaw.message);
    }
    StringBuilder code = new StringBuilder(text.length());
    for (int i = 0; i < text.length(); i++) {
      char k = scan.kind[i];
      code.append(
          k == GradleScan.CODE || k == GradleScan.QUOTE || k == GradleScan.END || text.charAt(i) == '\n'
              ? text.charAt(i)
              : ' ');
    }
    String masked = code.toString();
    Matcher m = REMOVED_CONFIGURATION.matcher(masked);
    while (m.find()) {
      String name = m.group(1);
      String use =
          name.equals("compile")
              ? "implementation (or api)"
              : name.equals("testCompile")
                  ? "testImplementation"
                  : name.equals("androidTestCompile") ? "androidTestImplementation" : "compileOnly";
      add(scan, out, m.start(1), name.length(), Severity.ERROR, "'" + name + "' was removed from Gradle; use " + use);
    }
    m = JCENTER.matcher(masked);
    while (m.find()) {
      add(scan, out, m.start(), m.end() - m.start(), Severity.WARNING, "JCenter is shut down; use mavenCentral()");
    }
    m = OLD_SDK.matcher(masked);
    while (m.find()) {
      String name = m.group(1);
      String use = name.substring(0, name.length() - "Version".length());
      add(scan, out, m.start(), name.length(), Severity.HINT, "'" + name + "' is deprecated; use '" + use + "'");
    }
    out.sort((a, b) -> a.line != b.line ? Integer.compare(a.line, b.line) : Integer.compare(a.column, b.column));
    return out;
  }

  private static void add(GradleScan scan, List<Issue> out, int offset, int length, Severity severity, String message) {
    int line = scan.lineOf(offset);
    int column = offset - scan.lineStart(offset);
    int lineEnd = scan.text.indexOf('\n', offset);
    int end = Math.min(offset + Math.max(1, length), lineEnd < 0 ? scan.text.length() : lineEnd);
    out.add(new Issue(line, column, Math.max(column + 1, end - scan.lineStart(offset)), severity, message));
  }
}
