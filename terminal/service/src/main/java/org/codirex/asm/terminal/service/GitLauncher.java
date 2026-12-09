package org.codirex.asm.terminal.service;

import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Runs the {@code git} of the userland for the git screens (ADR-0044). The arguments come from
 * {@code GitCommands} in the UI process; they are checked here again, because this is the process
 * that runs them. Standard error is joined to the output, and a last line {@code @@ASM|exit|N}
 * tells how the run ended. A token for a private repository is handed over through an askpass
 * program and the environment of this one run, never as part of an address or an argument.
 */
final class GitLauncher {

  private static final String TAG = "GitLauncher";
  private static final int MAX_ARGUMENTS = 600;
  private static final int MAX_ARGUMENT_LENGTH = 8192;
  private static final int MAX_INPUT = 4 * 1024 * 1024;

  /** The commands the screens use; anything else is refused. */
  private static final Set<String> COMMANDS =
      new HashSet<>(
          Arrays.asList(
              "status", "log", "diff", "show", "add", "restore", "clean", "apply", "commit",
              "for-each-ref", "switch", "branch", "merge", "rebase", "cherry-pick", "revert",
              "stash", "tag", "remote", "fetch", "pull", "push", "clone", "ls-remote", "init",
              "config", "rev-parse", "blame", "submodule", "reset", "ls-files"));

  private final TerminalEnvironment environment;
  private final File prefix;
  private final File projects;

  GitLauncher(File filesDirectory) {
    this.environment = new TerminalEnvironment(filesDirectory);
    this.prefix = org.codirex.asm.terminal.bootstrap.BootstrapInstaller.prefixOf(filesDirectory);
    this.projects = new File(filesDirectory, "projects");
  }

  /**
   * @param directory the projects folder or a project directly inside it
   * @param arguments everything after {@code git}
   * @param token an access token for the run, or null/empty
   * @param input text for standard input (a patch), or null
   */
  Process start(String directory, List<String> arguments, String token, String input)
      throws IOException {
    File work = workingDirectory(directory);
    if (!isAllowed(arguments)) {
      throw new IllegalArgumentException("git command not allowed");
    }
    if (input != null && input.length() > MAX_INPUT) {
      throw new IllegalArgumentException("input too large");
    }
    File git = new File(prefix, "bin/git");
    if (!git.isFile()) {
      throw new IOException("git is not installed");
    }
    List<String> command = new ArrayList<>();
    command.add(new File(prefix, "bin/bash").getPath());
    command.add("-c");
    command.add("g=\"$1\"; shift; \"$g\" \"$@\"; c=$?; printf '\\n@@ASM|exit|%s\\n' \"$c\"");
    command.add("asm-git");
    command.add(git.getPath());
    command.add("-c");
    command.add("core.quotepath=false");
    command.add("-c");
    command.add("color.ui=never");
    command.addAll(arguments);
    ProcessBuilder builder = new ProcessBuilder(command);
    Map<String, String> env = builder.environment();
    env.clear();
    env.putAll(environment.variables());
    env.put("GIT_TERMINAL_PROMPT", "0");
    env.put("GIT_OPTIONAL_LOCKS", "0");
    // Nothing can answer an editor: commits made by continuing an operation keep their message.
    env.put("GIT_EDITOR", "true");
    env.put("GIT_MERGE_AUTOEDIT", "no");
    env.put("GIT_SSH_COMMAND", "ssh -o StrictHostKeyChecking=accept-new -o BatchMode=yes");
    if (token != null && !token.isEmpty()) {
      env.put("GIT_ASKPASS", askpass().getPath());
      env.put("ASM_GIT_TOKEN", token);
    }
    builder.directory(work);
    builder.redirectErrorStream(true);
    Log.i(TAG, "git " + arguments.get(0) + " in " + work.getName());
    Process process = builder.start();
    OutputStream stdin = process.getOutputStream();
    if (input == null) {
      stdin.close();
    } else {
      Thread writer =
          new Thread(
              () -> {
                try {
                  stdin.write(input.getBytes(StandardCharsets.UTF_8));
                  stdin.close();
                } catch (IOException ignored) {
                  // The run ended before it read everything.
                }
              },
              "git-input");
      writer.setDaemon(true);
      writer.start();
    }
    return process;
  }

  /** Whether {@code arguments} start with a command of the list and are of a sane size. */
  static boolean isAllowed(List<String> arguments) {
    if (arguments == null || arguments.isEmpty() || arguments.size() > MAX_ARGUMENTS) {
      return false;
    }
    if (!COMMANDS.contains(arguments.get(0))) {
      return false;
    }
    for (String a : arguments) {
      if (a == null || a.length() > MAX_ARGUMENT_LENGTH || a.indexOf('\0') >= 0) {
        return false;
      }
    }
    return true;
  }

  /** The projects folder, or a folder directly inside it. */
  private File workingDirectory(String path) throws IOException {
    if (path == null || path.isEmpty()) {
      throw new IllegalArgumentException("no folder");
    }
    File root = projects.getCanonicalFile();
    if (!root.isDirectory() && !root.mkdirs()) {
      throw new IOException("cannot create " + root);
    }
    File directory = new File(path).getCanonicalFile();
    File parent = directory.getParentFile();
    boolean inside = directory.equals(root) || (parent != null && parent.equals(root));
    if (!directory.isDirectory() || !inside) {
      throw new IllegalArgumentException("not a project folder: " + path);
    }
    return directory;
  }

  /** The program git runs for a password: the token, and a fixed user name. */
  private File askpass() throws IOException {
    File tmp = new File(prefix, "tmp");
    if (!tmp.isDirectory() && !tmp.mkdirs()) {
      throw new IOException("cannot create " + tmp);
    }
    File file = new File(tmp, "asm-askpass.sh");
    String script =
        "#!" + new File(prefix, "bin/sh").getPath() + "\n"
            + "case \"$1\" in\n"
            + "  *sername*) echo x-access-token ;;\n"
            + "  *) echo \"$ASM_GIT_TOKEN\" ;;\n"
            + "esac\n";
    Files.write(file.toPath(), script.getBytes(StandardCharsets.UTF_8));
    if (!file.setExecutable(true, true)) {
      throw new IOException("cannot make " + file + " executable");
    }
    return file;
  }
}
