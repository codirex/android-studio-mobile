package org.codirex.asm.core.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.preference.PreferenceManager;

/**
 * The settings the person can change on the settings screens (ADR-0042), with their keys and
 * defaults in one place. The screens live in {@code feature:settings} and store into the default
 * preferences file; every module that obeys a setting reads it here, so no module needs to know
 * another. The keys are repeated in the screens' XML files, and a test there keeps both in step.
 */
public final class AsmSettings {

  public static final String THEME = "appearance_theme";
  public static final String LANGUAGE = "appearance_language";
  public static final String EDITOR_TEXT_SIZE = "editor_text_size";
  public static final String EDITOR_TAB_WIDTH = "editor_tab_width";
  public static final String EDITOR_WORD_WRAP = "editor_word_wrap";
  public static final String EDITOR_LINE_NUMBERS = "editor_line_numbers";
  public static final String BUILD_SYNC_ON_OPEN = "build_sync_on_open";
  public static final String PROJECTS_EXPORT_BUILD = "projects_export_build";
  /** Set once the first-run setup was finished or skipped (ADR-0043); not shown on any screen. */
  public static final String ONBOARDING_DONE = "onboarding_done";

  public static final String THEME_SYSTEM = "system";
  public static final String THEME_LIGHT = "light";
  public static final String THEME_DARK = "dark";
  public static final String LANGUAGE_SYSTEM = "system";

  public static final int DEFAULT_TAB_WIDTH = 4;
  public static final int MIN_TEXT_SIZE = 10;
  public static final int MAX_TEXT_SIZE = 28;

  private AsmSettings() {}

  /** The file the settings screens store into. */
  public static SharedPreferences preferences(Context context) {
    return PreferenceManager.getDefaultSharedPreferences(context);
  }

  /** {@link #THEME_SYSTEM}, {@link #THEME_LIGHT} or {@link #THEME_DARK}. */
  public static String theme(Context context) {
    String value = preferences(context).getString(THEME, THEME_SYSTEM);
    return THEME_LIGHT.equals(value) || THEME_DARK.equals(value) ? value : THEME_SYSTEM;
  }

  /** A language tag such as {@code en} or {@code ar}, or {@link #LANGUAGE_SYSTEM} to follow the device. */
  public static String language(Context context) {
    String value = preferences(context).getString(LANGUAGE, LANGUAGE_SYSTEM);
    return value == null || value.isEmpty() ? LANGUAGE_SYSTEM : value;
  }

  /** The editor's text size in sp, or 0 if the person never chose one (the editor keeps its own). */
  public static int editorTextSize(Context context) {
    return textSize(preferences(context).getInt(EDITOR_TEXT_SIZE, 0));
  }

  public static int editorTabWidth(Context context) {
    return tabWidth(preferences(context).getString(EDITOR_TAB_WIDTH, null));
  }

  public static boolean editorWordWrap(Context context) {
    return preferences(context).getBoolean(EDITOR_WORD_WRAP, false);
  }

  public static boolean editorLineNumbers(Context context) {
    return preferences(context).getBoolean(EDITOR_LINE_NUMBERS, true);
  }

  /** Whether opening a project syncs its Gradle files for the language servers when they changed. */
  public static boolean syncOnOpen(Context context) {
    return preferences(context).getBoolean(BUILD_SYNC_ON_OPEN, true);
  }

  /** Whether an exported project archive also holds build output ({@code build}, {@code .gradle}). */
  public static boolean exportIncludesBuildOutput(Context context) {
    return preferences(context).getBoolean(PROJECTS_EXPORT_BUILD, false);
  }

  public static boolean onboardingDone(Context context) {
    return preferences(context).getBoolean(ONBOARDING_DONE, false);
  }

  public static void setOnboardingDone(Context context, boolean done) {
    preferences(context).edit().putBoolean(ONBOARDING_DONE, done).apply();
  }

  /** 0 for "never chosen" or nonsense, otherwise the size kept inside the allowed range. */
  static int textSize(int stored) {
    if (stored <= 0) {
      return 0;
    }
    return Math.max(MIN_TEXT_SIZE, Math.min(MAX_TEXT_SIZE, stored));
  }

  /** Reads a tab width from its stored text; only 2, 4 and 8 are offered, so anything else is the default. */
  static int tabWidth(String stored) {
    if ("2".equals(stored)) {
      return 2;
    }
    if ("8".equals(stored)) {
      return 8;
    }
    return DEFAULT_TAB_WIDTH;
  }
}
