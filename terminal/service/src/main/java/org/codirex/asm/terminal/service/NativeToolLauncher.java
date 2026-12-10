package org.codirex.asm.terminal.service;

import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runs a native analysis tool of the userland in a project (ADR-0045). The arguments come from the
 * editor; they are checked here again, because this is the process that runs them. Standard error
 * is joined to the output and a last line {@code @@ASM|exit|N} tells how the run ended.
 */
final class NativeToolLauncher {

  private static final String TAG = "NativeToolLauncher";
  private static final int MAX_ARGUMENTS = 300;
  private static final int MAX_ARGUMENT_LENGTH = 8192;

  /** The programs that may be run; the first argument names one. */
  private static final Set<String> TOOLS = new HashSet<>(Arrays.asList("clang-tidy"));

  private final TerminalEnvironment environment;
  private final File prefix;
  private final File projects;

  NativeToolLauncher(File filesDirectory) {
    this.environment = new TerminalEnvironment(filesDirectory);
    this.prefix = org.codirex.asm.terminal.bootstrap.BootstrapInstaller.prefixOf(filesDirectory);
    this.projects = new File(filesDirectory, "projects");
  }

  /**
   * @param directory a project directly inside the projects folder
   * @param arguments the program name, then its arguments
   */
  Process start(String directory, List<String> arguments) throws IOException {
    File work = workingDirectory(directory);
    if (!isAllowed(arguments)) {
      throw new IllegalArgumentException("tool not allowed");
    }
    File tool = new File(prefix, "bin/" + arguments.get(0));
    if (!tool.isFile()) {
      throw new IOException(arguments.get(0) + " is not installed");
    }
    List<String> command = new ArrayList<>();
    command.add(new File(prefix, "bin/bash").getPath());
    command.add("-c");
    command.add("t=\"$1\"; shift; \"$t\" \"$@\"; c=$?; printf '\\n@@ASM|exit|%s\\n' \"$c\"");
    command.add("asm-native");
    command.add(tool.getPath());
    command.addAll(arguments.subList(1, arguments.size()));
    ProcessBuilder builder = new ProcessBuilder(command);
    Map<String, String> env = builder.environment();
    env.clear();
    env.putAll(environment.variables());
    builder.directory(work);
    builder.redirectErrorStream(true);
    Log.i(TAG, arguments.get(0) + " in " + work.getName());
    Process process = builder.start();
    process.getOutputStream().close();
    return process;
  }

  /** Whether {@code arguments} start with a program of the list and are of a sane size. */
  static boolean isAllowed(List<String> arguments) {
    if (arguments == null || arguments.isEmpty() || arguments.size() > MAX_ARGUMENTS) {
      return false;
    }
    if (!TOOLS.contains(arguments.get(0))) {
      return false;
    }
    for (String a : arguments) {
      if (a == null || a.length() > MAX_ARGUMENT_LENGTH || a.indexOf('\0') >= 0) {
        return false;
      }
    }
    return true;
  }

  /** A project directly inside the projects folder. */
  private File workingDirectory(String path) throws IOException {
    if (path == null || path.isEmpty()) {
      throw new IllegalArgumentException("no folder");
    }
    File root = projects.getCanonicalFile();
    File directory = new File(path).getCanonicalFile();
    File parent = directory.getParentFile();
    if (!directory.isDirectory() || parent == null || !parent.equals(root)) {
      throw new IllegalArgumentException("not a project folder: " + path);
    }
    return directory;
  }
}
