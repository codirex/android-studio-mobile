package org.codirex.asm.domain.setup;

import java.util.Objects;

/**
 * What the person chose in the first-run setup (ADR-0043). Immutable; the defaults are the
 * recommended choice of every option.
 */
public final class SetupOptions {

  public static final int JDK_17 = 17;
  public static final int JDK_21 = 21;

  private final int jdk;
  private final String gradleVersion;
  private final int sdkPlatform;
  private final String buildTools;
  private final boolean native_;
  private final boolean languageServers;
  private final boolean formatters;

  private SetupOptions(
      int jdk,
      String gradleVersion,
      int sdkPlatform,
      String buildTools,
      boolean native_,
      boolean languageServers,
      boolean formatters) {
    if (jdk != JDK_17 && jdk != JDK_21) {
      throw new IllegalArgumentException("jdk must be 17 or 21: " + jdk);
    }
    if (!isSafeVersion(gradleVersion) || !isSafeVersion(buildTools)) {
      throw new IllegalArgumentException("not a version: " + gradleVersion + " / " + buildTools);
    }
    if (sdkPlatform < 21 || sdkPlatform > 99) {
      throw new IllegalArgumentException("sdkPlatform out of range: " + sdkPlatform);
    }
    this.jdk = jdk;
    this.gradleVersion = gradleVersion;
    this.sdkPlatform = sdkPlatform;
    this.buildTools = buildTools;
    this.native_ = native_;
    this.languageServers = languageServers;
    this.formatters = formatters;
  }

  /** The recommended choices: JDK 21, the Gradle of the project template, platform 37. */
  public static SetupOptions recommended() {
    return new SetupOptions(JDK_21, "9.3.1", 37, "36.0.0", true, true, true);
  }

  public SetupOptions withJdk(int value) {
    return new SetupOptions(value, gradleVersion, sdkPlatform, buildTools, native_, languageServers, formatters);
  }

  public SetupOptions withGradle(String value) {
    return new SetupOptions(jdk, value, sdkPlatform, buildTools, native_, languageServers, formatters);
  }

  public SetupOptions withSdk(int platform, String tools) {
    return new SetupOptions(jdk, gradleVersion, platform, tools, native_, languageServers, formatters);
  }

  public SetupOptions withNative(boolean value) {
    return new SetupOptions(jdk, gradleVersion, sdkPlatform, buildTools, value, languageServers, formatters);
  }

  public SetupOptions withLanguageServers(boolean value) {
    return new SetupOptions(jdk, gradleVersion, sdkPlatform, buildTools, native_, value, formatters);
  }

  public SetupOptions withFormatters(boolean value) {
    return new SetupOptions(jdk, gradleVersion, sdkPlatform, buildTools, native_, languageServers, value);
  }

  public int jdk() {
    return jdk;
  }

  public String gradleVersion() {
    return gradleVersion;
  }

  public int sdkPlatform() {
    return sdkPlatform;
  }

  public String buildTools() {
    return buildTools;
  }

  /** C and C++ tools (compiler, CMake, clangd). */
  public boolean nativeTools() {
    return native_;
  }

  public boolean languageServers() {
    return languageServers;
  }

  public boolean formatters() {
    return formatters;
  }

  /** Digits and dots only (and a dash for a release candidate), so a version never injects shell. */
  static boolean isSafeVersion(String value) {
    if (Objects.requireNonNull(value, "version").isEmpty() || value.length() > 20) {
      return false;
    }
    for (int i = 0; i < value.length(); i++) {
      char c = value.charAt(i);
      boolean ok = (c >= '0' && c <= '9') || c == '.' || (c == '-' && i > 0) || (c >= 'a' && c <= 'z' && i > 0);
      if (!ok) {
        return false;
      }
    }
    return value.charAt(0) != '.';
  }
}
