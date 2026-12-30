package org.codirex.asm.domain.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class PluginLanguageServerTest {

  private static PluginManifest manifest(String permission, String program) throws PluginException {
    return PluginManifest.parse(
        "{\"id\":\"com.example.l\",\"name\":\"L\",\"version\":\"1.0.0\",\"permissions\":[\""
            + permission
            + "\"],\"provides\":{\"languageServers\":[{\"id\":\"hello\",\"scope\":\"source.hello\","
            + "\"program\":\""
            + program
            + "\",\"args\":[\"--stdio\"]}]}}");
  }

  @Test
  public void readsTheCommandLine() throws PluginException {
    assertEquals(
        "hello-ls --stdio",
        manifest("language-servers", "hello-ls").languageServers().get(0).commandLine());
  }

  @Test
  public void needsItsOwnPermission() {
    assertThrows(PluginException.class, () -> manifest("languages", "hello-ls"));
  }

  @Test
  public void refusesShellsInterpretersCommandRunnersAndPaths() {
    for (String program :
        new String[] {
          "sh", "bash", "python3.13", "node", "coreutils", "git", "make", "apt-get", "dpkg-deb",
          "vim", "tar", "run-parts", "setsid", "termux-open", "../x", "/bin/ls", "Bash", ""
        }) {
      assertThrows(PluginException.class, () -> manifest("language-servers", program));
    }
  }

  @Test
  public void acceptsUsualServerNames() throws PluginException {
    for (String program : new String[] {"clangd", "gopls", "rust-analyzer", "kotlin-ls", "lemminx"}) {
      manifest("language-servers", program);
    }
  }
}
