package org.codirex.asm.terminal.service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The command of a plugin's language server, read from the installed plugin (ADR-0050). */
final class PluginServers {

  private PluginServers() {}

  /** The program in {@code prefix/bin} and its arguments. */
  static List<String> command(File filesDirectory, File prefix, String key) throws IOException {
    String[] ids = PluginServerRules.ids(key);
    if (ids == null) {
      throw new IOException("bad plugin server key");
    }
    File folder = new File(filesDirectory, "plugins/" + ids[0]);
    Properties state = new Properties();
    try (InputStream in = new FileInputStream(new File(folder, "state.properties"))) {
      state.load(in);
    }
    if (!"true".equals(state.getProperty("enabled"))
        || !Arrays.asList(state.getProperty("permissions", "").split(","))
            .contains("language-servers")) {
      throw new IOException("the plugin may not start a language server");
    }
    try {
      JSONArray servers =
          new JSONObject(read(new File(folder, "plugin.json")))
              .getJSONObject("provides")
              .getJSONArray("languageServers");
      for (int i = 0; i < servers.length(); i++) {
        JSONObject server = servers.getJSONObject(i);
        if (ids[1].equals(server.getString("id"))) {
          return commandOf(prefix, server);
        }
      }
    } catch (JSONException e) {
      throw new IOException("the plugin manifest cannot be read", e);
    }
    throw new IOException("the plugin has no such server");
  }

  private static List<String> commandOf(File prefix, JSONObject server)
      throws IOException, JSONException {
    String program = server.getString("program");
    List<String> arguments = new ArrayList<>();
    JSONArray args = server.optJSONArray("args");
    for (int i = 0; args != null && i < args.length(); i++) {
      arguments.add(args.getString(i));
    }
    if (!PluginServerRules.isAllowedProgram(program)
        || !PluginServerRules.areAllowedArguments(arguments)) {
      throw new IOException("the plugin's server is not allowed");
    }
    File file = new File(prefix, "bin/" + program);
    if (!file.isFile()) {
      throw new IOException("the language server is not installed: no " + file);
    }
    // A link must not lead to a program that would be refused by its own name.
    String target = file.getCanonicalFile().getName();
    // The target may be a script of any other name, as for a Node server.
    if (!target.equals(program) && PluginServerRules.isRefused(target)) {
      throw new IOException("the plugin's server is not allowed");
    }
    List<String> command = new ArrayList<>();
    command.add(file.getPath());
    command.addAll(arguments);
    return command;
  }

  private static String read(File file) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (InputStream in = new FileInputStream(file)) {
      byte[] buffer = new byte[8192];
      int n;
      while ((n = in.read(buffer)) > 0) {
        bytes.write(buffer, 0, n);
        if (bytes.size() > 256 * 1024) {
          throw new IOException("plugin.json is too large");
        }
      }
    }
    return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
  }
}
