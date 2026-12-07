package org.codirex.asm.domain.setup;

import java.util.Arrays;

/**
 * Follows the output of the setup script: which step runs, which are done, whether it failed.
 * Feed it line by line; lines that are not markers are the log and are ignored here.
 */
public final class SetupProgress {

  /** The state of one step. */
  public enum State {
    WAITING,
    RUNNING,
    DONE,
    FAILED
  }

  private final State[] states;
  private boolean finished;

  public SetupProgress(int steps) {
    states = new State[steps];
    Arrays.fill(states, State.WAITING);
  }

  /** @return true if the line was a marker and changed the state */
  public boolean accept(String line) {
    if (line == null || !line.startsWith("@@ASM|")) {
      return false;
    }
    String[] parts = line.trim().split("\\|");
    if (parts.length != 3) {
      return false;
    }
    if ("all".equals(parts[1])) {
      finished = "done".equals(parts[2]);
      return finished;
    }
    int index;
    try {
      index = Integer.parseInt(parts[1]);
    } catch (NumberFormatException e) {
      return false;
    }
    if (index < 0 || index >= states.length) {
      return false;
    }
    switch (parts[2]) {
      case "start":
        states[index] = State.RUNNING;
        return true;
      case "done":
        states[index] = State.DONE;
        return true;
      case "fail":
        states[index] = State.FAILED;
        return true;
      default:
        return false;
    }
  }

  public State state(int step) {
    return states[step];
  }

  public int steps() {
    return states.length;
  }

  public int doneCount() {
    int n = 0;
    for (State s : states) {
      if (s == State.DONE) {
        n++;
      }
    }
    return n;
  }

  /** The step that runs, or -1. */
  public int running() {
    for (int i = 0; i < states.length; i++) {
      if (states[i] == State.RUNNING) {
        return i;
      }
    }
    return -1;
  }

  public boolean failed() {
    for (State s : states) {
      if (s == State.FAILED) {
        return true;
      }
    }
    return false;
  }

  public boolean finished() {
    return finished;
  }

  /** 0 to 100, by finished steps. */
  public int percent() {
    return states.length == 0 ? 0 : doneCount() * 100 / states.length;
  }
}
