package org.codirex.asm.terminal.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Attempts to get something else started through a plugin's server (ADR-0050). */
public class PluginServersTest {

  private static final String KEY = "plugin:com.example.l/hello";

  @Rule public final TemporaryFolder temporary = new TemporaryFolder();

  private File files;
  private File prefix;
  private File plugin;

  @Before
  public void installed() throws IOException {
    files = temporary.newFolder("files");
    prefix = new File(files, "usr");
    plugin = new File(files, "plugins/com.example.l");
    new File(prefix, "bin").mkdirs();
    plugin.mkdirs();
    state("true", "languages,language-servers");
    manifest("hello-ls");
  }

  private void write(File file, String text) throws IOException {
    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
  }

  private void state(String enabled, String permissions) throws IOException {
    write(
        new File(plugin, "state.properties"),
        "enabled=" + enabled + "\npermissions=" + permissions + "\n");
  }

  private void manifest(String program) throws IOException {
    write(
        new File(plugin, "plugin.json"),
        "{\"provides\":{\"languageServers\":[{\"id\":\"hello\",\"program\":\""
            + program
            + "\",\"args\":[\"--stdio\"]}]}}");
  }

  private File program(String name) throws IOException {
    File file = new File(prefix, "bin/" + name);
    write(file, "x");
    return file;
  }

  private void refused(String key) {
    assertThrows(IOException.class, () -> PluginServers.command(files, prefix, key));
  }

  @Test
  public void startsTheInstalledProgram() throws IOException {
    File file = program("hello-ls");
    assertEquals(
        Arrays.asList(file.getPath(), "--stdio"), PluginServers.command(files, prefix, KEY));
  }

  @Test
  public void refusesADisabledPlugin() throws IOException {
    program("hello-ls");
    state("false", "language-servers");
    refused(KEY);
  }

  @Test
  public void refusesWithoutThePermission() throws IOException {
    program("hello-ls");
    state("true", "languages");
    refused(KEY);
  }

  @Test
  public void refusesAManifestChangedToAShell() throws IOException {
    program("bash");
    manifest("bash");
    refused(KEY);
  }

  @Test
  public void refusesPathsAndUnknownNames() throws IOException {
    program("hello-ls");
    refused("plugin:../x/hello");
    refused("plugin:com.example.l/../hello");
    refused("plugin:com.example.l/other");
    refused("plugin:com.example.missing/hello");
    manifest("../bin/hello-ls");
    refused(KEY);
  }

  @Test
  public void refusesAMissingProgram() {
    refused(KEY);
  }

  @Test
  public void refusesALinkToAShellOrGit() throws IOException {
    for (String target : new String[] {"bash", "git"}) {
      File real = program(target);
      File link = new File(prefix, "bin/hello-ls");
      Files.deleteIfExists(link.toPath());
      Files.createSymbolicLink(link.toPath(), real.toPath());
      refused(KEY);
    }
  }

  /** Known limit: only names are checked, so a renamed copy of a shell passes. */
  @Test
  public void cannotSeeARenamedCopy() throws IOException {
    write(new File(prefix, "bin/hello-ls"), "#!/bin/sh\n");
    PluginServers.command(files, prefix, KEY);
  }
}
