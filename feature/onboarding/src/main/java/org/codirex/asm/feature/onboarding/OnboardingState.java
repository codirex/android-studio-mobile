package org.codirex.asm.feature.onboarding;

import java.util.List;
import org.codirex.asm.domain.setup.SetupPlan;
import org.codirex.asm.domain.setup.SetupProgress;

/** What the progress page shows. Immutable; a new one is published for every change. */
final class OnboardingState {

  /** The base system (userland) comes before the script; its percent is 0 to 100, -1 if unknown. */
  enum Userland {
    UNKNOWN,
    INSTALLING,
    READY
  }

  private final SetupPlan plan;
  private final SetupProgress progress;
  private final Userland userland;
  private final int userlandPercent;
  private final List<String> log;
  private final String error;

  OnboardingState(
      SetupPlan plan,
      SetupProgress progress,
      Userland userland,
      int userlandPercent,
      List<String> log,
      String error) {
    this.plan = plan;
    this.progress = progress;
    this.userland = userland;
    this.userlandPercent = userlandPercent;
    this.log = log;
    this.error = error;
  }

  SetupPlan plan() {
    return plan;
  }

  SetupProgress progress() {
    return progress;
  }

  Userland userland() {
    return userland;
  }

  int userlandPercent() {
    return userlandPercent;
  }

  List<String> log() {
    return log;
  }

  /** Why it stopped, or an empty string. */
  String error() {
    return error;
  }

  boolean hasFailed() {
    return !error.isEmpty() || progress.failed();
  }

  boolean isFinished() {
    return progress.finished();
  }
}
