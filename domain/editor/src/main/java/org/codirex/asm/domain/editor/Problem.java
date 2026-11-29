package org.codirex.asm.domain.editor;

import java.util.Objects;

/** One problem of the project: where it is, how bad it is, who found it. Immutable. */
public final class Problem {

  /** How bad a problem is; errors sort first. */
  public enum Severity {
    ERROR,
    WARNING,
    INFO
  }

  private final Severity severity;
  private final String source;
  private final String path;
  private final int line;
  private final int column;
  private final String message;

  /**
   * @param source who found it, for the person to read ({@code Java}, {@code Gradle})
   * @param path the file, relative to the project; empty when the problem has no file
   * @param line 1-based; 0 when unknown
   * @param column 1-based; 0 when unknown
   */
  public Problem(
      Severity severity, String source, String path, int line, int column, String message) {
    this.severity = Objects.requireNonNull(severity, "severity");
    this.source = Objects.requireNonNull(source, "source");
    this.path = Objects.requireNonNull(path, "path");
    this.line = line;
    this.column = column;
    this.message = Objects.requireNonNull(message, "message");
  }

  public Severity severity() {
    return severity;
  }

  public String source() {
    return source;
  }

  public String path() {
    return path;
  }

  public int line() {
    return line;
  }

  public int column() {
    return column;
  }

  public String message() {
    return message;
  }

  @Override
  public boolean equals(Object other) {
    if (!(other instanceof Problem)) {
      return false;
    }
    Problem that = (Problem) other;
    return severity == that.severity
        && line == that.line
        && column == that.column
        && source.equals(that.source)
        && path.equals(that.path)
        && message.equals(that.message);
  }

  @Override
  public int hashCode() {
    return Objects.hash(severity, source, path, line, column, message);
  }

  @Override
  public String toString() {
    return severity + " " + path + ":" + line + " " + message;
  }
}
