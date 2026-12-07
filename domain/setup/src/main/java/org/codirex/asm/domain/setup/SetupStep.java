package org.codirex.asm.domain.setup;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** One step of the setup: a title for the person, a rough download size and its shell lines. */
public final class SetupStep {

  private final String id;
  private final String title;
  private final int megabytes;
  private final List<String> lines;

  SetupStep(String id, String title, int megabytes, List<String> lines) {
    this.id = Objects.requireNonNull(id, "id");
    this.title = Objects.requireNonNull(title, "title");
    this.megabytes = megabytes;
    this.lines = Collections.unmodifiableList(lines);
  }

  public String id() {
    return id;
  }

  public String title() {
    return title;
  }

  /** The download size in megabytes, rounded; a guide for the estimate, not a promise. */
  public int megabytes() {
    return megabytes;
  }

  List<String> lines() {
    return lines;
  }
}
