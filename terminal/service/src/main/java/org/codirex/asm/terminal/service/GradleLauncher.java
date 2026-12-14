package org.codirex.asm.terminal.service;

import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.codirex.asm.terminal.protocol.GradleRunOptions;

/**
 * Starts a Gradle build of a project of the app (ADR-0032). The UI names a task, never a program:
 * the program is the project's own wrapper (run through {@code sh}, so it needs no execute bit) or
 * the {@code gradle} of the userland.
 */
final class GradleLauncher {

  private static final String TAG = "GradleLauncher";

  private final TerminalEnvironment environment;
  private final File prefix;
  private final File projects;

  GradleLauncher(File filesDirectory) {
    this.environment = new TerminalEnvironment(filesDirectory);
    this.prefix = org.codirex.asm.terminal.bootstrap.BootstrapInstaller.prefixOf(filesDirectory);
    this.projects = new File(filesDirectory, "projects");
  }

  /**
   * The command for a task in a project folder.
   *
   * @throws IllegalArgumentException for a task name that is not allowed or a folder that is not a
   *     project folder of the app
   * @throws IOException if there is no way to run Gradle
   */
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
      throw new IllegalArgumentException("not a task name: " + task);
    }
    File directory = projectFolder(projectDirectory);
    List<String> command = new ArrayList<>();
    command.add(new File(prefix, "bin/sh").getPath());
    if (new File(directory, "gradlew").isFile() && !GradleRunOptions.wrapperOff(options)) {
      command.add("./gradlew");
    } else {
      File gradle = new File(prefix, "bin/gradle");
      if (!gradle.isFile()) {
        throw new IOException("gradle is not installed: no " + gradle);
      }
      command.add(gradle.getPath());
    }
    command.add("--console=plain");
    command.addAll(extra);
    if (GradleRunOptions.toolchainsOn(options)) {
      String paths = installedJdkPaths();
      if (!paths.isEmpty()) {
        command.add("-Dorg.gradle.java.installations.paths=" + paths);
        command.add("-Dorg.gradle.java.installations.auto-detect=false");
      }
    }
    // Only the device's own ABI is built: the NDK's compiler is replaced by the userland's, which
    // has the runtime libraries of this device only.
    String abi = deviceAbi();
    if (abi != null) {
      command.add("-Pandroid.injected.build.abi=" + abi);
    }
    command.add(task);
    return command;
  }

  /** The preferred ABI of this device, or null if it is not known. */
  static String deviceAbi() {
    String[] abis = android.os.Build.SUPPORTED_ABIS;
    if (abis == null || abis.length == 0 || abis[0] == null) {
      return null;
    }
    String abi = abis[0];
    for (int i = 0; i < abi.length(); i++) {
      char c = abi.charAt(i);
      if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_')) {
        return null;
      }
    }
    return abi;
  }

  /** Starts the build with the environment of the terminal; standard error joins the output. */
  Process start(String projectDirectory, String task) throws IOException {
    return start(projectDirectory, task, null);
  }

  /** As {@link #start(String, String)}, with the options of the settings (ADR-0046). */
  Process start(String projectDirectory, String task, String[] options) throws IOException {
    List<String> command = command(projectDirectory, task, options);
    File directory = projectFolder(projectDirectory);
    ProcessBuilder builder = new ProcessBuilder(command);
    Map<String, String> env = builder.environment();
    env.clear();
    env.putAll(environment.variables());
    File jdk = jdkHome(GradleRunOptions.jdkOf(options));
    if (jdk != null) {
      env.put("JAVA_HOME", jdk.getPath());
    }
    builder.directory(directory);
    builder.redirectErrorStream(true);
    Log.i(TAG, "running " + command + " in " + directory);
    return builder.start();
  }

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
  private File projectFolder(String path) throws IOException {
    if (path == null || path.isEmpty()) {
      throw new IllegalArgumentException("no project folder");
    }
    File directory = new File(path).getCanonicalFile();
    File parent = directory.getParentFile();
    if (!directory.isDirectory()
        || parent == null
        || !parent.equals(projects.getCanonicalFile())) {
      throw new IllegalArgumentException("not a project folder: " + path);
    }
    return directory;
  }

  /** Letters, digits and {@code _ : . -}, not starting with a dash (as {@code GradleTask}). */
  static boolean isValidTask(String name) {
    if (name == null || name.isEmpty() || name.length() > 200 || name.charAt(0) == '-') {
      return false;
    }
    for (int i = 0; i < name.length(); i++) {
      char c = name.charAt(i);
      boolean ok =
          (c >= 'a' && c <= 'z')
              || (c >= 'A' && c <= 'Z')
              || (c >= '0' && c <= '9')
              || c == '_'
              || c == ':'
              || c == '.'
              || c == '-';
      if (!ok) {
        return false;
      }
    }
    return true;
  }
}
