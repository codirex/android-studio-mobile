package org.codirex.asm.domain.git;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What one progress line of {@code git clone --progress} says: which step git is in, how far it is
 * (a percent, when git prints one) and the numbers that go with it. The clone screen shows the steps
 * as a list, so it needs the step of every line (ADR-0044).
 */
public final class CloneProgress {

  /** The steps of a clone, in the order they happen. */
  public enum Step {
    CONNECTING,
    COUNTING,
    RECEIVING,
    RESOLVING,
    CHECKING_OUT,
    /** Not printed by git: the app opens the project when the clone has ended. */
    OPENING
  }

  private static final Pattern PERCENT = Pattern.compile("(\\d+)%");
  private static final Pattern COUNTS = Pattern.compile("\\((\\d+)/(\\d+)\\)");
  private static final Pattern SIZE = Pattern.compile(",\\s*([\\d.]+ [KMGT]?i?B)(?!/s)(?=\\s*(?:\\||,|$))");
  private static final Pattern SPEED = Pattern.compile("([\\d.]+ [KMGT]?i?B/s)");

  private final Step step;
  private final int percent;
  private final String detail;

  private CloneProgress(Step step, int percent, String detail) {
    this.step = step;
    this.percent = percent;
    this.detail = detail;
  }

  public Step step() {
    return step;
  }

  /** 0 to 100, or -1 when the line has no percent. */
  public int percent() {
    return percent;
  }

  /** For example {@code 13 of 21 · 41.20 MiB · 9.80 MiB/s}; empty when there is nothing more. */
  public String detail() {
    return detail;
  }

  /** Reads a line of the progress of git; null for a line that is not progress (a warning, say). */
  public static CloneProgress parse(String line) {
    if (line == null) {
      return null;
    }
    String text = line.trim();
    if (text.startsWith("remote: ")) {
      text = text.substring("remote: ".length());
    }
    Step step;
    if (text.startsWith("Cloning into") || text.startsWith("Connecting")) {
      step = Step.CONNECTING;
    } else if (text.startsWith("Enumerating objects")
        || text.startsWith("Counting objects")
        || text.startsWith("Compressing objects")) {
      step = Step.COUNTING;
    } else if (text.startsWith("Receiving objects")) {
      step = Step.RECEIVING;
    } else if (text.startsWith("Resolving deltas")) {
      step = Step.RESOLVING;
    } else if (text.startsWith("Updating files") || text.startsWith("Checking out files")) {
      step = Step.CHECKING_OUT;
    } else {
      return null;
    }
    int percent = -1;
    Matcher p = PERCENT.matcher(text);
    if (p.find()) {
      percent = Math.min(100, Integer.parseInt(p.group(1)));
    }
    StringBuilder detail = new StringBuilder();
    Matcher c = COUNTS.matcher(text);
    if (c.find()) {
      detail.append(c.group(1)).append(" of ").append(c.group(2));
    }
    Matcher size = SIZE.matcher(text);
    if (size.find()) {
      add(detail, size.group(1));
    }
    Matcher speed = SPEED.matcher(text);
    if (speed.find()) {
      add(detail, speed.group(1));
    }
    return new CloneProgress(step, percent, detail.toString());
  }

  private static void add(StringBuilder to, String part) {
    if (to.length() > 0) {
      to.append(" · ");
    }
    to.append(part);
  }
}
