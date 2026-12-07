package org.codirex.asm.terminal.service;

import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Runs the first-run setup script (ADR-0043) with the environment of the terminal. The script text
 * comes from the UI process of the same app; it is written below the prefix's tmp folder and run by
 * the userland's bash, with standard error joined to the output.
 */
final class SetupLauncher {

  private static final String TAG = "SetupLauncher";
  /** A script is a few kilobytes; anything bigger is a mistake. */
  private static final int MAX_SCRIPT = 64 * 1024;

  private final TerminalEnvironment environment;
  private final File prefix;

  SetupLauncher(File filesDirectory) {
    this.environment = new TerminalEnvironment(filesDirectory);
    this.prefix = org.codirex.asm.terminal.bootstrap.BootstrapInstaller.prefixOf(filesDirectory);
  }

  Process start(String script) throws IOException {
    if (script == null || script.isEmpty() || script.length() > MAX_SCRIPT) {
      throw new IllegalArgumentException("not a setup script");
    }
    File tmp = new File(prefix, "tmp");
    if (!tmp.isDirectory() && !tmp.mkdirs()) {
      throw new IOException("cannot create " + tmp);
    }
    File file = new File(tmp, "asm-setup.sh");
    Files.write(file.toPath(), script.getBytes(StandardCharsets.UTF_8));
    List<String> command = new ArrayList<>();
    command.add(new File(prefix, "bin/bash").getPath());
    command.add(file.getPath());
    ProcessBuilder builder = new ProcessBuilder(command);
    Map<String, String> env = builder.environment();
    env.clear();
    env.putAll(environment.variables());
    builder.directory(environment.home());
    builder.redirectErrorStream(true);
    Log.i(TAG, "running the setup script");
    return builder.start();
  }
}
