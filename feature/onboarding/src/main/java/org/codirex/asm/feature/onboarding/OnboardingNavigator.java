package org.codirex.asm.feature.onboarding;

/** What the onboarding asks of the app. The host activity implements it (ADR-0003 rule 2). */
public interface OnboardingNavigator {

  /** The onboarding is over (finished or skipped); show the start screen. */
  void onOnboardingFinished();

  /** Over, and the person wants to start a project right away. */
  void onOnboardingCreateProject();

  /** Over, and the person wants the settings. */
  void onOnboardingOpenSettings();
}
