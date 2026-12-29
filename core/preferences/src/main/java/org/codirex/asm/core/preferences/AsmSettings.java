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
  public static final String EDITOR_LINE_SPACING = "editor_line_spacing";
  public static final String EDITOR_LIGATURES = "editor_ligatures";
  public static final String EDITOR_PIN_LINE_NUMBERS = "editor_pin_line_numbers";
  public static final String EDITOR_BLOCK_LINES = "editor_block_lines";
  public static final String EDITOR_HIGHLIGHT_BRACKETS = "editor_highlight_brackets";
  public static final String EDITOR_STICKY_SCROLL = "editor_sticky_scroll";
  public static final String EDITOR_PINCH_ZOOM = "editor_pinch_zoom";
  public static final String EDITOR_AUTO_INDENT = "editor_auto_indent";
  public static final String EDITOR_AUTO_PAIR = "editor_auto_pair";
  public static final String EDITOR_FAST_DELETE = "editor_fast_delete";
  public static final String EDITOR_FONT = "editor_font";
  public static final String EDITOR_COLOR_SCHEME = "editor_color_scheme";
  public static final String DEFAULT_COLOR_SCHEME = "default";
  public static final String EDITOR_WHITESPACE = "editor_whitespace";
  public static final String EDITOR_RULER = "editor_ruler";
  public static final String EDITOR_MINIMAP = "editor_minimap";
  public static final String EDITOR_OVERSCROLL = "editor_overscroll";
  public static final String EDITOR_QUICK_KEYS = "editor_quick_keys";
  public static final String EDITOR_COMPLETION = "editor_completion";
  public static final String EDITOR_ENTER_ACCEPTS = "editor_enter_accepts";
  public static final String EDITOR_FORMAT_PASTE = "editor_format_paste";
  public static final String EDITOR_AUTOSAVE_DELAY = "editor_autosave_delay";
  public static final String EDITOR_REOPEN_TABS = "editor_reopen_tabs";
  public static final String FORMAT_ON_SAVE = "format_on_save";
  public static final String FORMAT_FINAL_NEWLINE = "format_final_newline";
  public static final String FORMAT_TRIM_TRAILING = "format_trim_trailing";
  public static final String FORMAT_JAVA_ENGINE = "format_java_engine";
  public static final String FORMAT_JAVA_STYLE = "format_java_style";
  public static final String FORMAT_JAVA_IMPORTS = "format_java_imports";
  public static final String FORMAT_KOTLIN_ENGINE = "format_kotlin_engine";
  public static final String FORMAT_KOTLIN_STYLE = "format_kotlin_style";
  public static final String FORMAT_KOTLIN_IMPORTS = "format_kotlin_imports";
  public static final String FORMAT_XML_INDENT = "format_xml_indent";
  public static final String FORMAT_XML_WIDTH = "format_xml_width";
  public static final String FORMAT_XML_ATTRIBUTES = "format_xml_attributes";
  public static final String FORMAT_XML_ANDROID_ORDER = "format_xml_android_order";
  public static final String FORMAT_XML_SPACE_CLOSE = "format_xml_space_close";
  public static final String FORMAT_XML_KEEP_BLANK = "format_xml_keep_blank";
  public static final String BUILD_JDK = "build_jdk";
  public static final String BUILD_GRADLE_DAEMON = "build_gradle_daemon";
  public static final String BUILD_GRADLE_PARALLEL = "build_gradle_parallel";
  public static final String BUILD_GRADLE_OFFLINE = "build_gradle_offline";
  public static final String BUILD_GRADLE_HEAP = "build_gradle_heap";
  public static final String BUILD_GRADLE_CACHE = "build_gradle_cache";
  public static final String BUILD_GRADLE_JVM_ARGS = "build_gradle_jvm_args";
  public static final String BUILD_PREFER_WRAPPER = "build_prefer_wrapper";
  public static final String NATIVE_C_STD = "native_c_std";
  public static final String NATIVE_CPP_STD = "native_cpp_std";
  public static final String NATIVE_CLANGD = "native_clangd";
  public static final String NATIVE_CLANG_TIDY = "native_clang_tidy";
  public static final String NATIVE_CLANG_FORMAT = "native_clang_format";
  public static final String NATIVE_CMAKE_TYPE = "native_cmake_type";
  public static final String NATIVE_ABIS = "native_abis";
  public static final String NATIVE_EXCEPTIONS = "native_exceptions";
  public static final String NATIVE_BACKGROUND_INDEX = "native_background_index";
  public static final String NATIVE_HEADER_INSERTION = "native_header_insertion";
  public static final String BUILD_SYNC_ON_OPEN = "build_sync_on_open";
  public static final String BUILD_SYNC_AFTER_EDIT = "build_sync_after_edit";
  public static final String BUILD_PROJECT_TOOLCHAINS = "build_project_toolchains";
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

  /** Line height as a multiple of the text size: 1.0, 1.2, 1.4 or 1.6. */
  public static float editorLineSpacing(Context context) {
    return lineSpacing(preferences(context).getString(EDITOR_LINE_SPACING, null));
  }

  /** The id of an added editor theme, or {@link #DEFAULT_COLOR_SCHEME} to follow the app theme. */
  public static String editorColorScheme(Context context) {
    return preferences(context).getString(EDITOR_COLOR_SCHEME, DEFAULT_COLOR_SCHEME);
  }

  /** {@code jetbrains} (the bundled font) or {@code system} (the device's monospace font). */
  public static String editorFont(Context context) {
    return choice(context, EDITOR_FONT, "jetbrains", "jetbrains", "system");
  }

  /** {@code none}, {@code leading} or {@code all}: which spaces and tabs the editor draws. */
  public static String editorWhitespace(Context context) {
    return choice(context, EDITOR_WHITESPACE, "none", "none", "leading", "all");
  }

  /** The column of the ruler line, or 0 for none. */
  public static int editorRulerColumn(Context context) {
    String value = choice(context, EDITOR_RULER, "off", "off", "80", "100", "120");
    return "off".equals(value) ? 0 : Integer.parseInt(value);
  }

  /** How long after the last change the open file is saved, in milliseconds. */
  public static long editorAutoSaveDelayMs(Context context) {
    return Long.parseLong(choice(context, EDITOR_AUTOSAVE_DELAY, "1000", "500", "1000", "2000", "5000"));
  }

  public static boolean flag(Context context, String key, boolean fallback) {
    return preferences(context).getBoolean(key, fallback);
  }

  /** The stored choice of a list setting if it is one of {@code allowed}, otherwise {@code fallback}. */
  public static String choice(Context context, String key, String fallback, String... allowed) {
    return pick(preferences(context).getString(key, null), fallback, allowed);
  }

  /** The Java formatter: {@code google-java-format} or {@code eclipse}. */
  public static String javaFormatter(Context context) {
    return choice(context, FORMAT_JAVA_ENGINE, "google-java-format", "google-java-format", "eclipse");
  }

  /** The Kotlin formatter: {@code ktfmt} or {@code ktlint}. */
  public static String kotlinFormatter(Context context) {
    return choice(context, FORMAT_KOTLIN_ENGINE, "ktfmt", "ktfmt", "ktlint");
  }

  /** The JDK the build runs on: 21 or 17. */
  public static int buildJdk(Context context) {
    return "17".equals(preferences(context).getString(BUILD_JDK, null)) ? 17 : 21;
  }

  /** The extra JVM arguments of Gradle (as typed; the service keeps only the safe ones). */
  public static String gradleJvmArguments(Context context) {
    return preferences(context).getString(BUILD_GRADLE_JVM_ARGS, "-Dfile.encoding=UTF-8");
  }

  /** The Gradle daemon heap in megabytes: 512, 1024, 2048 or 3072. */
  public static int gradleHeapMb(Context context) {
    return heapMb(preferences(context).getString(BUILD_GRADLE_HEAP, null));
  }

  /** Parses a line spacing; anything but the offered values is 1.0. */
  static float lineSpacing(String stored) {
    if ("1.2".equals(stored)) {
      return 1.2f;
    }
    if ("1.4".equals(stored)) {
      return 1.4f;
    }
    if ("1.6".equals(stored)) {
      return 1.6f;
    }
    return 1.0f;
  }

  static int heapMb(String stored) {
    if ("512".equals(stored)) {
      return 512;
    }
    if ("2048".equals(stored)) {
      return 2048;
    }
    if ("3072".equals(stored)) {
      return 3072;
    }
    return 1024;
  }

  static String pick(String stored, String fallback, String... allowed) {
    for (String value : allowed) {
      if (value.equals(stored)) {
        return value;
      }
    }
    return fallback;
  }

  /** Whether opening a project syncs its Gradle files for the language servers when they changed. */
  public static boolean syncOnOpen(Context context) {
    return preferences(context).getBoolean(BUILD_SYNC_ON_OPEN, true);
  }

  /** Whether editing a Gradle file offers to sync the project (the bar above the editor). */
  public static boolean syncAfterEdit(Context context) {
    return preferences(context).getBoolean(BUILD_SYNC_AFTER_EDIT, true);
  }

  /** Whether Gradle may pick any installed JDK for the toolchain a project asks for. */
  public static boolean useProjectToolchains(Context context) {
    return preferences(context).getBoolean(BUILD_PROJECT_TOOLCHAINS, true);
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
