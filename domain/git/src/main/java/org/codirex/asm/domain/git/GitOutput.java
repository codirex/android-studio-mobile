package org.codirex.asm.domain.git;

/** What a git run said: the text, and the exit code the terminal service appends as a last line. */
public final class GitOutput {

  /** The marker line the service writes after the program ends: {@code @@ASM|exit|<code>}. */
  public static final String EXIT_MARKER = "@@ASM|exit|";

  private final String text;
  private final int exitCode;

  private GitOutput(String text, int exitCode) {
    this.text = text;
    this.exitCode = exitCode;
  }

  /** Splits the raw output; without a marker (the run was cut off) the exit code is -1. */
  public static GitOutput of(String raw) {
    if (raw == null) {
      return new GitOutput("", -1);
    }
    int at = raw.lastIndexOf("\n" + EXIT_MARKER);
    if (at < 0) {
      return new GitOutput(raw, -1);
    }
    String tail = raw.substring(at + 1 + EXIT_MARKER.length()).trim();
    int code;
    try {
      code = Integer.parseInt(tail);
    } catch (NumberFormatException e) {
      code = -1;
    }
    return new GitOutput(raw.substring(0, at), code);
  }

  public String text() {
    return text;
  }

  public int exitCode() {
    return exitCode;
  }

  public boolean ok() {
    return exitCode == 0;
  }
}
