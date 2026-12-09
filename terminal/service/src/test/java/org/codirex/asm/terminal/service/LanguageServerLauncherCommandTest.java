package org.codirex.asm.terminal.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.util.List;
import org.codirex.asm.terminal.bootstrap.BootstrapInstaller;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class LanguageServerLauncherCommandTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  private File bin() throws IOException {
    File files = temp.newFolder("files");
    File bin = new File(BootstrapInstaller.prefixOf(files), "bin");
    assertTrue(bin.mkdirs());
    return bin;
  }

  @Test
  public void clangdIsStartedByTheShellWithItsSwitches() throws IOException {
    File bin = bin();
    assertTrue(new File(bin, "clangd").createNewFile());
    List<String> command = new LanguageServerLauncher(temp.getRoot().toPath().resolve("files").toFile()).command("cpp", "proj");
    assertEquals(new File(bin, "sh").getPath(), command.get(0));
    assertEquals("-c", command.get(1));
    assertEquals("exec \"$@\"", command.get(2));
    assertEquals(new File(bin, "clangd").getPath(), command.get(4));
    assertTrue(command.contains("--background-index"));
    assertTrue(command.contains("-j=2"));
  }

  @Test
  public void aMissingClangdIsReportedAsNotInstalled() throws IOException {
    bin();
    try {
      new LanguageServerLauncher(new File(temp.getRoot(), "files")).command("cpp", "proj");
      fail("expected the server to be missing");
    } catch (IOException e) {
      assertTrue(e.getMessage().contains("not installed"));
    }
  }

  @Test
  public void aLanguageWithoutAServerHasNoCommand() throws IOException {
    bin();
    assertNull(new LanguageServerLauncher(new File(temp.getRoot(), "files")).command("python", "proj"));
  }
}
