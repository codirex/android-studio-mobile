package org.codirex.asm.feature.settings;

/**
 * What the settings screens ask of the app. Some settings are only a door to a screen of another
 * feature (the toolchain, the SDK, the templates); the host activity opens those, so this feature
 * never knows about other features (ADR-0003 rule 2).
 */
public interface SettingsNavigator {

  /** Show the JDK, Gradle and aapt2 screen. */
  void showToolchain();

  /** Show the Android SDK manager. */
  void showSdk();

  /** Show the environment variables of the terminal. */
  void showEnvironment();

  /** Show the git settings (author, first branch, access tokens). */
  void showGitSettings();

  /** Show the template manager. */
  void showTemplates();
}
