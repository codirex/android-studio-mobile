package org.codirex.asm.domain.lsp;

import java.util.Objects;

/** A problem the server found in a document. Lines and characters count from zero. Immutable. */
public final class Diagnostic {

  /** The severities of the protocol. */
  public static final int ERROR = 1;

  public static final int WARNING = 2;
  public static final int INFORMATION = 3;
  public static final int HINT = 4;

  private final int startLine;
  private final int startCharacter;
  private final int endLine;
  private final int endCharacter;
  private final int severity;
  private final String message;
  private final java.util.Map<?, ?> raw;

  public Diagnostic(
      int startLine,
      int startCharacter,
      int endLine,
      int endCharacter,
      int severity,
      String message) {
    this(startLine, startCharacter, endLine, endCharacter, severity, message, null);
  }

  /** As above, keeping the diagnostic as the server sent it (a code action must echo it back). */
  public Diagnostic(
      int startLine,
      int startCharacter,
      int endLine,
      int endCharacter,
      int severity,
      String message,
      java.util.Map<?, ?> raw) {
    this.raw = raw;
    this.startLine = startLine;
    this.startCharacter = startCharacter;
    this.endLine = endLine;
    this.endCharacter = endCharacter;
    this.severity = severity;
    this.message = Objects.requireNonNull(message, "message");
  }

  public int startLine() {
    return startLine;
  }

  public int startCharacter() {
    return startCharacter;
  }

  public int endLine() {
    return endLine;
  }

  public int endCharacter() {
    return endCharacter;
  }

  /** One of the constants above; {@link #ERROR} when the server gave none. */
  public int severity() {
    return severity;
  }

  public String message() {
    return message;
  }

  /** The diagnostic as the server sent it (JSON object), or null when built here. */
  public java.util.Map<?, ?> raw() {
    return raw;
  }

  /** Whether the diagnostic touches the range (zero based, end exclusive for a selection). */
  public boolean overlaps(int fromLine, int fromCharacter, int toLine, int toCharacter) {
    boolean endsBefore =
        endLine < fromLine || (endLine == fromLine && endCharacter < fromCharacter);
    boolean startsAfter =
        startLine > toLine || (startLine == toLine && startCharacter > toCharacter);
    return !endsBefore && !startsAfter;
  }

  @Override
  public boolean equals(Object other) {
    if (!(other instanceof Diagnostic)) {
      return false;
    }
    Diagnostic that = (Diagnostic) other;
    return startLine == that.startLine
        && startCharacter == that.startCharacter
        && endLine == that.endLine
        && endCharacter == that.endCharacter
        && severity == that.severity
        && message.equals(that.message);
  }

  @Override
  public int hashCode() {
    return Objects.hash(startLine, startCharacter, endLine, endCharacter, severity, message);
  }

  @Override
  public String toString() {
    return "Diagnostic(" + startLine + ":" + startCharacter + " " + message + ")";
  }
}
