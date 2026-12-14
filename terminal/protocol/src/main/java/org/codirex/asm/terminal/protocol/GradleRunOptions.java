package org.codirex.asm.terminal.protocol;

import java.util.ArrayList;
import java.util.List;

/**
 * The options of one Gradle run that come from the settings of the app (ADR-0046): the UI builds
 * them with {@link #of}, and the service accepts only what {@link #isAllowed} says, so a setting
 * can never become an arbitrary command line.
 *
 * <p>An option is either a Gradle argument ({@code --offline}, {@code --no-daemon}, {@code
 * -Dorg.gradle.jvmargs=...}) or one of two instructions to the launcher ({@code asm.jdk=21},
 * {@code asm.wrapper=off}).
 */
public final class GradleRunOptions {

  /** Instruction: run Gradle on this JDK (when it is installed). */
  public static final String JDK_PREFIX = "asm.jdk=";

  /** Instruction: use the installed Gradle even if the project has a wrapper. */
  public static final String WRAPPER_OFF = "asm.wrapper=off";

  /** Instruction: let Gradle find every installed JDK for the toolchain of a project. */
  public static final String TOOLCHAINS_ON = "asm.toolchains=on";

  private static final String JVM_ARGS_PREFIX = "-Dorg.gradle.jvmargs=";
  private static final int MAX_JVM_ARGS = 300;
  private static final int MIN_HEAP_MB = 256;
  private static final int MAX_HEAP_MB = 8192;

  private GradleRunOptions() {}

  /** The options for the given settings; the order is stable. */
  public static String[] of(
      boolean daemon,
      boolean parallel,
      boolean offline,
      boolean buildCache,
      boolean preferWrapper,
      int heapMb,
      int jdk,
      String extraJvmArguments) {
    return of(
        daemon, parallel, offline, buildCache, preferWrapper, heapMb, jdk, extraJvmArguments, false);
  }

  /** As above, and with the choice to let Gradle use every installed JDK as a toolchain. */
  public static String[] of(
      boolean daemon,
      boolean parallel,
      boolean offline,
      boolean buildCache,
      boolean preferWrapper,
      int heapMb,
      int jdk,
      String extraJvmArguments,
      boolean projectToolchains) {
    List<String> options = new ArrayList<>();
    options.add(daemon ? "--daemon" : "--no-daemon");
    options.add(parallel ? "--parallel" : "--no-parallel");
    if (offline) {
      options.add("--offline");
    }
    options.add(buildCache ? "--build-cache" : "--no-build-cache");
    int heap = Math.max(MIN_HEAP_MB, Math.min(MAX_HEAP_MB, heapMb));
    StringBuilder jvm = new StringBuilder(JVM_ARGS_PREFIX).append("-Xmx").append(heap).append('m');
    String extra = safeJvmArguments(extraJvmArguments);
    if (!extra.isEmpty()) {
      jvm.append(' ').append(extra);
    }
    options.add(jvm.toString());
    if (jdk > 0) {
      options.add(JDK_PREFIX + jdk);
    }
    if (!preferWrapper) {
      options.add(WRAPPER_OFF);
    }
    if (projectToolchains) {
      options.add(TOOLCHAINS_ON);
    }
    return options.toArray(new String[0]);
  }

  /**
   * The text with only JVM arguments left: words that start with a dash and use letters, digits
   * and {@code = : . , _ / + -}. Anything else is dropped, so no quote or shell character gets
   * through. Empty for null.
   */
  public static String safeJvmArguments(String text) {
    if (text == null) {
      return "";
    }
    StringBuilder out = new StringBuilder();
    for (String word : text.trim().split("\\s+")) {
      if (word.length() < 2 || word.charAt(0) != '-' || !allSafe(word)) {
        continue;
      }
      if (out.length() + word.length() + 1 > MAX_JVM_ARGS) {
        break;
      }
      if (out.length() > 0) {
        out.append(' ');
      }
      out.append(word);
    }
    return out.toString();
  }

  /** Whether the service may act on this option. */
  public static boolean isAllowed(String option) {
    if (option == null) {
      return false;
    }
    switch (option) {
      case "--daemon":
      case "--no-daemon":
      case "--parallel":
      case "--no-parallel":
      case "--offline":
      case "--build-cache":
      case "--no-build-cache":
      case WRAPPER_OFF:
      case TOOLCHAINS_ON:
        return true;
      default:
        break;
    }
    if (option.startsWith(JDK_PREFIX)) {
      return jdkOf(new String[] {option}) > 0;
    }
    if (option.startsWith(JVM_ARGS_PREFIX)) {
      String value = option.substring(JVM_ARGS_PREFIX.length());
      return !value.isEmpty() && value.length() <= MAX_JVM_ARGS && allSafe(value);
    }
    return false;
  }

  /** The JDK an option asks for, or -1. */
  public static int jdkOf(String[] options) {
    if (options == null) {
      return -1;
    }
    for (String option : options) {
      if (option != null && option.startsWith(JDK_PREFIX)) {
        String digits = option.substring(JDK_PREFIX.length());
        if (digits.length() >= 1 && digits.length() <= 3) {
          try {
            int value = Integer.parseInt(digits);
            return value > 0 ? value : -1;
          } catch (NumberFormatException e) {
            return -1;
          }
        }
      }
    }
    return -1;
  }

  /** Whether the options ask to let Gradle use every installed JDK as a toolchain. */
  public static boolean toolchainsOn(String[] options) {
    if (options != null) {
      for (String option : options) {
        if (TOOLCHAINS_ON.equals(option)) {
          return true;
        }
      }
    }
    return false;
  }

  /** Whether the options ask not to use the project's wrapper. */
  public static boolean wrapperOff(String[] options) {
    if (options != null) {
      for (String option : options) {
        if (WRAPPER_OFF.equals(option)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * The Gradle arguments among the options, in order.
   *
   * @throws IllegalArgumentException for an option that is not allowed
   */
  public static List<String> gradleArguments(String[] options) {
    List<String> arguments = new ArrayList<>();
    if (options == null) {
      return arguments;
    }
    for (String option : options) {
      if (!isAllowed(option)) {
        throw new IllegalArgumentException("not a Gradle option: " + option);
      }
      if (!option.startsWith("asm.")) {
        arguments.add(option);
      }
    }
    return arguments;
  }

  private static boolean allSafe(String text) {
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      boolean ok =
          (c >= 'a' && c <= 'z')
              || (c >= 'A' && c <= 'Z')
              || (c >= '0' && c <= '9')
              || c == ' '
              || c == '='
              || c == ':'
              || c == '.'
              || c == ','
              || c == '_'
              || c == '/'
              || c == '+'
              || c == '-';
      if (!ok) {
        return false;
      }
    }
    return true;
  }
}
