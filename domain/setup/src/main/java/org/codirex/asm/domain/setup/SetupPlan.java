package org.codirex.asm.domain.setup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * The ordered steps for a set of options and the one shell script that runs them (ADR-0043). The
 * script prints a marker line per step ({@code @@ASM|<index>|start|done|fail}); {@link
 * SetupProgress} reads them. A step that fails stops the script; running it again skips what is
 * installed already, because every step checks first.
 */
public final class SetupPlan {

  /** The Android command-line tools the SDK step unpacks (a platform independent zip of jars). */
  static final String CMDLINE_TOOLS =
      "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip";

  private final List<SetupStep> steps;

  private SetupPlan(List<SetupStep> steps) {
    this.steps = Collections.unmodifiableList(steps);
  }

  public static SetupPlan of(SetupOptions options) {
    Objects.requireNonNull(options, "options");
    List<SetupStep> steps = new ArrayList<>();
    steps.add(step("userland", "Userland tools: git, curl, unzip", 18,
        "pkg update -y", "pkg install -y git curl unzip openssh"));
    steps.add(step("aapt2", "aapt2 and aidl", 6, "pkg install -y aapt aapt2 aidl"));
    steps.add(step("jdk", "OpenJDK " + options.jdk(), options.jdk() == 21 ? 136 : 118,
        "pkg install -y openjdk-" + options.jdk()));
    String gradle = options.gradleVersion();
    steps.add(step("gradle", "Gradle " + gradle, 132,
        "G=\"$PREFIX/opt/gradle-" + gradle + "\"",
        "if [ ! -x \"$G/bin/gradle\" ]; then",
        "  mkdir -p \"$PREFIX/opt\" \"$TMPDIR\"",
        "  curl -fL --retry 3 -o \"$TMPDIR/gradle.zip\" https://services.gradle.org/distributions/gradle-" + gradle + "-bin.zip",
        "  unzip -q -o \"$TMPDIR/gradle.zip\" -d \"$PREFIX/opt\" && rm -f \"$TMPDIR/gradle.zip\"",
        "fi",
        "ln -sf \"$G/bin/gradle\" \"$PREFIX/bin/gradle\""));
    String root = "\"$ANDROID_HOME\"";
    steps.add(step("sdk", "Android SDK " + options.sdkPlatform() + " and build tools " + options.buildTools(), 214,
        "mkdir -p " + root + "/cmdline-tools \"$TMPDIR\"",
        "if [ ! -x " + root + "/cmdline-tools/latest/bin/sdkmanager ]; then",
        "  curl -fL --retry 3 -o \"$TMPDIR/cmdline.zip\" " + CMDLINE_TOOLS,
        "  unzip -q -o \"$TMPDIR/cmdline.zip\" -d \"$TMPDIR/cmdline\"",
        "  rm -rf " + root + "/cmdline-tools/latest && mv \"$TMPDIR/cmdline/cmdline-tools\" " + root + "/cmdline-tools/latest",
        "  rm -rf \"$TMPDIR/cmdline\" \"$TMPDIR/cmdline.zip\"",
        "fi",
        "yes | " + root + "/cmdline-tools/latest/bin/sdkmanager --sdk_root=" + root + " --licenses > /dev/null",
        root + "/cmdline-tools/latest/bin/sdkmanager --sdk_root=" + root
            + " \"platforms;android-" + options.sdkPlatform() + "\" \"build-tools;" + options.buildTools() + "\""));
    if (options.nativeTools()) {
      steps.add(step("native", "C and C++: clang, CMake, Ninja", 180,
          "pkg install -y clang cmake ninja make"));
    }
    if (options.languageServers()) {
      steps.add(step("servers", "Language servers", 96, "pkg install -y jdtls lemminx kotlin-ls"));
    }
    if (options.formatters()) {
      steps.add(step("formatters", "Formatters", 24, "pkg install -y clang"));
    }
    return new SetupPlan(steps);
  }

  private static SetupStep step(String id, String title, int megabytes, String... lines) {
    return new SetupStep(id, title, megabytes, Arrays.asList(lines));
  }

  public List<SetupStep> steps() {
    return steps;
  }

  public int megabytes() {
    int total = 0;
    for (SetupStep step : steps) {
      total += step.megabytes();
    }
    return total;
  }

  /** The script. It trusts nothing outside the options: versions were checked to be plain. */
  public String script() {
    StringBuilder out = new StringBuilder();
    out.append("#!/data/data/org.codirex.asm/files/usr/bin/bash\n");
    out.append("set -u\n");
    for (int i = 0; i < steps.size(); i++) {
      SetupStep step = steps.get(i);
      out.append("echo '@@ASM|").append(i).append("|start'\n");
      out.append("(\n  set -e\n");
      for (String line : step.lines()) {
        out.append("  ").append(line).append('\n');
      }
      out.append(")\n");
      out.append("if [ $? -ne 0 ]; then echo '@@ASM|").append(i).append("|fail'; exit 1; fi\n");
      out.append("echo '@@ASM|").append(i).append("|done'\n");
    }
    out.append("echo '@@ASM|all|done'\n");
    return out.toString();
  }
}
