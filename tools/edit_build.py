import pathlib


def t(s):
    return s[1:] if s.startswith("\n") else s


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:60], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


edit(
    "core/preferences/src/main/java/org/codirex/asm/core/preferences/AsmSettings.java",
    [
        (
            '  public static final String BUILD_SYNC_ON_OPEN = "build_sync_on_open";\n',
            '  public static final String BUILD_SYNC_ON_OPEN = "build_sync_on_open";\n'
            '  public static final String BUILD_SYNC_AFTER_EDIT = "build_sync_after_edit";\n'
            '  public static final String BUILD_PROJECT_TOOLCHAINS = "build_project_toolchains";\n',
        ),
        (
            "  /** Whether an exported project archive also holds build output",
            t(
                """
  /** Whether editing a Gradle file offers to sync the project (the bar above the editor). */
  public static boolean syncAfterEdit(Context context) {
    return preferences(context).getBoolean(BUILD_SYNC_AFTER_EDIT, true);
  }

  /** Whether Gradle may pick any installed JDK for the toolchain a project asks for. */
  public static boolean useProjectToolchains(Context context) {
    return preferences(context).getBoolean(BUILD_PROJECT_TOOLCHAINS, true);
  }

  /** Whether an exported project archive also holds build output"""
            ),
        ),
    ],
)

edit(
    "terminal/protocol/src/main/java/org/codirex/asm/terminal/protocol/GradleRunOptions.java",
    [
        (
            '  private static final String JVM_ARGS_PREFIX',
            '  /** Instruction: let Gradle find every installed JDK for the toolchain of a project. */\n'
            '  public static final String TOOLCHAINS_ON = "asm.toolchains=on";\n\n'
            '  private static final String JVM_ARGS_PREFIX',
        ),
        (
            "      String extraJvmArguments) {\n    List<String> options",
            "      String extraJvmArguments) {\n"
            "    return of(\n"
            "        daemon, parallel, offline, buildCache, preferWrapper, heapMb, jdk, extraJvmArguments, false);\n"
            "  }\n\n"
            "  /** As above, and with the choice to let Gradle use every installed JDK as a toolchain. */\n"
            "  public static String[] of(\n"
            "      boolean daemon,\n"
            "      boolean parallel,\n"
            "      boolean offline,\n"
            "      boolean buildCache,\n"
            "      boolean preferWrapper,\n"
            "      int heapMb,\n"
            "      int jdk,\n"
            "      String extraJvmArguments,\n"
            "      boolean projectToolchains) {\n    List<String> options",
        ),
        (
            "    if (!preferWrapper) {\n      options.add(WRAPPER_OFF);\n    }\n",
            "    if (!preferWrapper) {\n      options.add(WRAPPER_OFF);\n    }\n"
            "    if (projectToolchains) {\n      options.add(TOOLCHAINS_ON);\n    }\n",
        ),
        (
            "      case WRAPPER_OFF:\n        return true;",
            "      case WRAPPER_OFF:\n      case TOOLCHAINS_ON:\n        return true;",
        ),
        (
            "  /** Whether the options ask not to use the project's wrapper. */",
            t(
                """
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

  /** Whether the options ask not to use the project's wrapper. */"""
            ),
        ),
    ],
)

edit(
    "terminal/service/src/main/java/org/codirex/asm/terminal/service/GradleLauncher.java",
    [
        (
            "    command.addAll(extra);\n",
            "    command.addAll(extra);\n"
            "    if (GradleRunOptions.toolchainsOn(options)) {\n"
            "      String paths = installedJdkPaths();\n"
            "      if (!paths.isEmpty()) {\n"
            "        command.add(\"-Dorg.gradle.java.installations.paths=\" + paths);\n"
            "        command.add(\"-Dorg.gradle.java.installations.auto-detect=false\");\n"
            "      }\n"
            "    }\n",
        ),
        (
            "  /** The installed JDK folder of that major version, or null if it is not installed. */",
            t(
                """
  /** The folders of the installed JDKs, comma separated, for Gradle's toolchain search. */
  String installedJdkPaths() {
    File[] folders = new File(prefix, "lib/jvm").listFiles();
    if (folders == null) {
      return "";
    }
    java.util.Arrays.sort(folders);
    StringBuilder out = new StringBuilder();
    for (File folder : folders) {
      String path = folder.getPath();
      if (new File(folder, "bin/java").isFile() && path.indexOf(',') < 0 && path.indexOf(' ') < 0) {
        if (out.length() > 0) {
          out.append(',');
        }
        out.append(path);
      }
    }
    return out.toString();
  }

  /** The installed JDK folder of that major version, or null if it is not installed. */"""
            ),
        ),
    ],
)

edit(
    "feature/editor/src/main/java/org/codirex/asm/feature/editor/EditorFragment.java",
    [
        (
            "    if (GradleSync.isInput(currentPath)) {\n      binding.syncBar.setVisibility(View.VISIBLE);",
            "    if (GradleSync.isInput(currentPath) && AsmSettings.syncAfterEdit(requireContext())) {\n      binding.syncBar.setVisibility(View.VISIBLE);",
        ),
    ],
)

for f in ("feature/editor/src/main/java/org/codirex/asm/feature/editor/GradleSync.java",):
    edit(
        f,
        [
            (
                "        AsmSettings.gradleJvmArguments(context));\n  }\n\n  private static void read(",
                "        AsmSettings.gradleJvmArguments(context),\n"
                "        AsmSettings.useProjectToolchains(context));\n  }\n\n  private static void read(",
            ),
        ],
    )

edit(
    "feature/build/src/main/java/org/codirex/asm/feature/build/BuildViewModel.java",
    [
        (
            "        AsmSettings.gradleJvmArguments(context));\n  }",
            "        AsmSettings.gradleJvmArguments(context),\n"
            "        AsmSettings.useProjectToolchains(context));\n  }",
        ),
    ],
)

edit(
    "feature/settings/src/main/res/xml/prefs_build.xml",
    [
        (
            '            app:title="@string/settings_build_sync_on_open" />\n',
            '            app:title="@string/settings_build_sync_on_open" />\n'
            '        <SwitchPreferenceCompat\n'
            '            app:defaultValue="true"\n'
            '            app:iconSpaceReserved="false"\n'
            '            app:key="build_sync_after_edit"\n'
            '            app:summary="@string/settings_build_sync_after_edit_summary"\n'
            '            app:title="@string/settings_build_sync_after_edit" />\n',
        ),
        (
            '            app:title="@string/settings_build_wrapper" />\n',
            '            app:title="@string/settings_build_wrapper" />\n'
            '        <SwitchPreferenceCompat\n'
            '            app:defaultValue="true"\n'
            '            app:iconSpaceReserved="false"\n'
            '            app:key="build_project_toolchains"\n'
            '            app:summary="@string/settings_build_toolchains_summary"\n'
            '            app:title="@string/settings_build_toolchains" />\n',
        ),
    ],
)

edit(
    "feature/settings/src/main/java/org/codirex/asm/feature/settings/BuildSettingsFragment.java",
    [
        (
            "package org.codirex.asm.feature.settings;\n",
            "package org.codirex.asm.feature.settings;\n\n"
            "import android.content.Context;\n"
            "import androidx.preference.Preference;\n"
            "import java.io.File;\n"
            "import java.util.ArrayList;\n"
            "import java.util.Arrays;\n"
            "import java.util.List;\n",
        ),
        (
            '    onTap("build_sdk", () -> navigator().showSdk());\n  }\n',
            '    onTap("build_sdk", () -> navigator().showSdk());\n'
            "    Context context = requireContext();\n"
            "    File files = context.getFilesDir();\n"
            '    describe("build_toolchain", installedJdks(new File(files, "usr/lib/jvm")),\n'
            "        R.string.settings_build_toolchain_summary);\n"
            '    describe("build_sdk", installedSdk(new File(files, "sdk")), R.string.settings_build_sdk_summary);\n'
            "  }\n\n"
            "  private void describe(String key, String found, int fallback) {\n"
            "    Preference preference = findPreference(key);\n"
            "    if (preference != null) {\n"
            "      preference.setSummary(found.isEmpty() ? getString(fallback) : found);\n"
            "    }\n"
            "  }\n\n"
            "  /** The JDKs in the folder, such as {@code JDK 17, 21}; empty if there are none. */\n"
            "  static String installedJdks(File folder) {\n"
            "    List<String> versions = new ArrayList<>();\n"
            "    File[] children = folder.listFiles();\n"
            "    if (children != null) {\n"
            "      for (File child : children) {\n"
            '        String number = child.getName().replaceAll("^\\\\D*(\\\\d+).*$", "$1");\n'
            '        if (new File(child, "bin/java").isFile() && number.matches("\\\\d{1,3}")) {\n'
            "          versions.add(number);\n"
            "        }\n"
            "      }\n"
            "    }\n"
            "    versions.sort((a, b) -> Integer.compare(Integer.parseInt(a), Integer.parseInt(b)));\n"
            '    return versions.isEmpty() ? "" : "JDK " + String.join(", ", versions);\n'
            "  }\n\n"
            "  /** The newest platform and build tools of the SDK folder; empty if it has neither. */\n"
            "  static String installedSdk(File sdk) {\n"
            '    String platform = newest(new File(sdk, "platforms"));\n'
            '    String tools = newest(new File(sdk, "build-tools"));\n'
            "    List<String> parts = new ArrayList<>();\n"
            '    if (!platform.isEmpty()) {\n      parts.add(platform);\n    }\n'
            '    if (!tools.isEmpty()) {\n      parts.add("build-tools " + tools);\n    }\n'
            '    return String.join(" · ", parts);\n'
            "  }\n\n"
            "  private static String newest(File folder) {\n"
            "    String[] names = folder.list();\n"
            "    if (names == null || names.length == 0) {\n"
            '      return "";\n'
            "    }\n"
            "    Arrays.sort(names);\n"
            "    return names[names.length - 1];\n"
            "  }\n",
        ),
    ],
)

edit(
    "feature/settings/src/test/java/org/codirex/asm/feature/settings/SettingsKeysTest.java",
    [
        (
            "      AsmSettings.EDITOR_QUICK_KEYS,\n",
            "      AsmSettings.EDITOR_QUICK_KEYS,\n"
            "      AsmSettings.BUILD_SYNC_AFTER_EDIT,\n"
            "      AsmSettings.BUILD_PROJECT_TOOLCHAINS,\n",
        ),
    ],
)

edit(
    "terminal/protocol/src/test/java/org/codirex/asm/terminal/protocol/GradleRunOptionsTest.java",
    [
        (
            "  @Test\n  public void everyOptionTheUiBuildsIsAllowed() {",
            t(
                """
  @Test
  public void toolchainsAreAnInstructionNotAGradleArgument() {
    String[] options = GradleRunOptions.of(true, true, false, true, true, 1024, 21, "", true);
    assertTrue(Arrays.asList(options).contains(GradleRunOptions.TOOLCHAINS_ON));
    assertTrue(GradleRunOptions.toolchainsOn(options));
    assertFalse(GradleRunOptions.gradleArguments(options).contains(GradleRunOptions.TOOLCHAINS_ON));
    assertFalse(
        GradleRunOptions.toolchainsOn(
            GradleRunOptions.of(true, true, false, true, true, 1024, 21, "")));
  }

  @Test
  public void everyOptionTheUiBuildsIsAllowed() {"""
            ),
        ),
    ],
)

for lang, a, b, c, d in (
    ("values", "Offer a sync after editing Gradle files", "Show the sync bar when a build file changes", "Use every installed JDK as a toolchain", "Gradle can pick the JDK a project asks for (such as 17 or 21) from the installed ones"),
    ("values-ar", "اقتراح المزامنة بعد تعديل ملفات Gradle", "إظهار شريط المزامنة عند تغيّر ملف البناء", "استخدام كل JDK مثبّت كـ toolchain", "يقدر Gradle يختار JDK اللي يطلبه المشروع (مثل 17 أو 21) من المثبّتة"),
):
    p = pathlib.Path(f"feature/settings/src/main/res/{lang}/strings_build_sync.xml")
    p.write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        f'    <string name="settings_build_sync_after_edit">{a}</string>\n'
        f'    <string name="settings_build_sync_after_edit_summary">{b}</string>\n'
        f'    <string name="settings_build_toolchains">{c}</string>\n'
        f'    <string name="settings_build_toolchains_summary">{d}</string>\n'
        "</resources>\n"
    )
