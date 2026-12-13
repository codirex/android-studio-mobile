import pathlib


def t(text):
    return text[1:] if text.startswith("\n") else text


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:60], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


edit(
    "terminal/protocol/src/main/aidl/org/codirex/asm/terminal/protocol/ITerminalService.aidl",
    [
        (
            t("""
    ParcelFileDescriptor runGradle(String projectDirectory, String task);
"""),
            t("""
    ParcelFileDescriptor runGradle(String projectDirectory, String task);

    /**
     * As {@code runGradle}, with the options the settings of the app choose (ADR-0046): Gradle
     * arguments such as {@code --offline} and {@code -Dorg.gradle.jvmargs=-Xmx2048m}, and the
     * instructions {@code asm.jdk=21} and {@code asm.wrapper=off}. Only the options that {@code
     * GradleRunOptions.isAllowed} accepts run; any other makes IllegalArgumentException.
     */
    ParcelFileDescriptor runGradleWithOptions(
            String projectDirectory, String task, in String[] options);
"""),
        )
    ],
)

edit(
    "terminal/service/src/main/java/org/codirex/asm/terminal/service/TerminalBinder.java",
    [
        (
            t("""
  @Override
  public ParcelFileDescriptor runSetup(String script) {
"""),
            t("""
  @Override
  public ParcelFileDescriptor runGradleWithOptions(
      String projectDirectory, String task, String[] options) {
    try {
      return bridge(gradle.start(projectDirectory, task, options));
    } catch (IOException e) {
      throw new IllegalStateException(e.getMessage(), e);
    }
  }

  @Override
  public ParcelFileDescriptor runSetup(String script) {
"""),
        )
    ],
)

edit(
    "terminal/service/src/main/java/org/codirex/asm/terminal/service/GradleLauncher.java",
    [
        (
            "import java.util.Map;\n",
            "import java.util.Map;\nimport org.codirex.asm.terminal.protocol.GradleRunOptions;\n",
        ),
        (
            t("""
  List<String> command(String projectDirectory, String task) throws IOException {
    if (!isValidTask(task)) {
"""),
            t("""
  List<String> command(String projectDirectory, String task) throws IOException {
    return command(projectDirectory, task, null);
  }

  /**
   * As {@link #command(String, String)}, with the options of the settings (ADR-0046).
   *
   * @throws IllegalArgumentException for an option that is not allowed
   */
  List<String> command(String projectDirectory, String task, String[] options)
      throws IOException {
    List<String> extra = GradleRunOptions.gradleArguments(options);
    if (!isValidTask(task)) {
"""),
        ),
        (
            "    if (new File(directory, \"gradlew\").isFile()) {\n",
            "    if (new File(directory, \"gradlew\").isFile() && !GradleRunOptions.wrapperOff(options)) {\n",
        ),
        (
            "    command.add(\"--console=plain\");\n",
            "    command.add(\"--console=plain\");\n    command.addAll(extra);\n",
        ),
        (
            t("""
  Process start(String projectDirectory, String task) throws IOException {
    List<String> command = command(projectDirectory, task);
"""),
            t("""
  Process start(String projectDirectory, String task) throws IOException {
    return start(projectDirectory, task, null);
  }

  /** As {@link #start(String, String)}, with the options of the settings (ADR-0046). */
  Process start(String projectDirectory, String task, String[] options) throws IOException {
    List<String> command = command(projectDirectory, task, options);
"""),
        ),
        (
            t("""
    env.putAll(environment.variables());
    builder.directory(directory);
"""),
            t("""
    env.putAll(environment.variables());
    File jdk = jdkHome(GradleRunOptions.jdkOf(options));
    if (jdk != null) {
      env.put("JAVA_HOME", jdk.getPath());
    }
    builder.directory(directory);
"""),
        ),
        (
            t("""
  /** The folder, if it is a direct child of the projects folder of the app. */
"""),
            t("""
  /** The installed JDK folder of that major version, or null if it is not installed. */
  private File jdkHome(int version) {
    if (version <= 0) {
      return null;
    }
    File[] folders = new File(prefix, "lib/jvm").listFiles();
    if (folders == null) {
      return null;
    }
    for (File folder : folders) {
      if (TerminalEnvironment.majorVersionOf(folder.getName()) == version
          && new File(folder, "bin/java").isFile()) {
        return folder;
      }
    }
    return null;
  }

  /** The folder, if it is a direct child of the projects folder of the app. */
"""),
        ),
    ],
)

edit(
    "core/preferences/src/main/java/org/codirex/asm/core/preferences/AsmSettings.java",
    [
        (
            '  public static final String BUILD_GRADLE_HEAP = "build_gradle_heap";\n',
            t("""
  public static final String BUILD_GRADLE_HEAP = "build_gradle_heap";
  public static final String BUILD_GRADLE_CACHE = "build_gradle_cache";
  public static final String BUILD_GRADLE_JVM_ARGS = "build_gradle_jvm_args";
  public static final String BUILD_PREFER_WRAPPER = "build_prefer_wrapper";
"""),
        ),
        (
            t("""
  /** The Gradle daemon heap in megabytes: 512, 1024, 2048 or 3072. */
"""),
            t("""
  /** The extra JVM arguments of Gradle (as typed; the service keeps only the safe ones). */
  public static String gradleJvmArguments(Context context) {
    return preferences(context).getString(BUILD_GRADLE_JVM_ARGS, "-Dfile.encoding=UTF-8");
  }

  /** The Gradle daemon heap in megabytes: 512, 1024, 2048 or 3072. */
"""),
        ),
    ],
)

edit(
    "feature/build/build.gradle.kts",
    [
        (
            '    implementation(project(":core:ui"))\n',
            '    implementation(project(":core:ui"))\n    implementation(project(":core:preferences"))\n',
        )
    ],
)

edit(
    "feature/build/src/main/java/org/codirex/asm/feature/build/BuildViewModel.java",
    [
        (
            "import org.codirex.asm.domain.toolchain.GradleOutputParser;\n",
            "import org.codirex.asm.core.preferences.AsmSettings;\nimport org.codirex.asm.domain.toolchain.GradleOutputParser;\nimport org.codirex.asm.terminal.protocol.GradleRunOptions;\n",
        ),
        (
            "      ParcelFileDescriptor pfd = service.runGradle(directory, task);\n",
            "      ParcelFileDescriptor pfd =\n          service.runGradleWithOptions(directory, task, gradleOptions());\n",
        ),
        (
            t("""
  /** Starts the build once; later calls (a rotated screen) change nothing. */
"""),
            t("""
  /** The options the settings of the app choose for a Gradle run (ADR-0046). */
  private String[] gradleOptions() {
    android.content.Context context = getApplication();
    return GradleRunOptions.of(
        AsmSettings.flag(context, AsmSettings.BUILD_GRADLE_DAEMON, true),
        AsmSettings.flag(context, AsmSettings.BUILD_GRADLE_PARALLEL, true),
        AsmSettings.flag(context, AsmSettings.BUILD_GRADLE_OFFLINE, false),
        AsmSettings.flag(context, AsmSettings.BUILD_GRADLE_CACHE, true),
        AsmSettings.flag(context, AsmSettings.BUILD_PREFER_WRAPPER, true),
        AsmSettings.gradleHeapMb(context),
        AsmSettings.buildJdk(context),
        AsmSettings.gradleJvmArguments(context));
  }

  /** Starts the build once; later calls (a rotated screen) change nothing. */
"""),
        ),
    ],
)

edit(
    "feature/editor/src/main/java/org/codirex/asm/feature/editor/GradleSync.java",
    [
        (
            "import org.codirex.asm.terminal.protocol.ITerminalService;\n",
            "import org.codirex.asm.core.preferences.AsmSettings;\nimport org.codirex.asm.terminal.protocol.GradleRunOptions;\nimport org.codirex.asm.terminal.protocol.ITerminalService;\n",
        ),
        (
            "      read(service[0], project, result);\n",
            "      read(service[0], project, result, optionsFor(app));\n",
        ),
        (
            t("""
  private static void read(ITerminalService service, File project, Result result)
      throws IOException {
"""),
            t("""
  /** The options the settings of the app choose for a Gradle run (ADR-0046). */
  private static String[] optionsFor(Context context) {
    return GradleRunOptions.of(
        AsmSettings.flag(context, AsmSettings.BUILD_GRADLE_DAEMON, true),
        AsmSettings.flag(context, AsmSettings.BUILD_GRADLE_PARALLEL, true),
        AsmSettings.flag(context, AsmSettings.BUILD_GRADLE_OFFLINE, false),
        AsmSettings.flag(context, AsmSettings.BUILD_GRADLE_CACHE, true),
        AsmSettings.flag(context, AsmSettings.BUILD_PREFER_WRAPPER, true),
        AsmSettings.gradleHeapMb(context),
        AsmSettings.buildJdk(context),
        AsmSettings.gradleJvmArguments(context));
  }

  private static void read(
      ITerminalService service, File project, Result result, String[] options)
      throws IOException {
"""),
        ),
        (
            "      pfd = service.runGradle(project.getPath(), TASK);\n",
            "      pfd = service.runGradleWithOptions(project.getPath(), TASK, options);\n",
        ),
    ],
)

edit(
    "terminal/protocol/build.gradle.kts",
    [
        (
            "        aidl = true\n    }\n}\n",
            "        aidl = true\n    }\n}\n\ndependencies {\n    testImplementation(libs.junit4)\n}\n",
        )
    ],
)

edit(
    "feature/settings/src/main/res/xml/prefs_build.xml",
    [
        (
            t("""
            app:key="build_gradle_heap"
            app:title="@string/settings_build_heap"
            app:useSimpleSummaryProvider="true" />
"""),
            t("""
            app:key="build_gradle_heap"
            app:title="@string/settings_build_heap"
            app:useSimpleSummaryProvider="true" />
        <SwitchPreferenceCompat
            app:defaultValue="true"
            app:iconSpaceReserved="false"
            app:key="build_gradle_cache"
            app:summary="@string/settings_build_cache_summary"
            app:title="@string/settings_build_cache" />
        <SwitchPreferenceCompat
            app:defaultValue="true"
            app:iconSpaceReserved="false"
            app:key="build_prefer_wrapper"
            app:summary="@string/settings_build_wrapper_summary"
            app:title="@string/settings_build_wrapper" />
        <EditTextPreference
            app:defaultValue="-Dfile.encoding=UTF-8"
            app:dialogTitle="@string/settings_build_jvm_args"
            app:iconSpaceReserved="false"
            app:key="build_gradle_jvm_args"
            app:title="@string/settings_build_jvm_args"
            app:useSimpleSummaryProvider="true" />
"""),
        )
    ],
)
print("ok")
