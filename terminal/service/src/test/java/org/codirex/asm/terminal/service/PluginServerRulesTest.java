package org.codirex.asm.terminal.service;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PluginServerRulesTest {

  @Test
  public void acceptsOnlyWellFormedKeys() {
    assertNotNull(PluginServerRules.ids("plugin:com.example.l/hello"));
    assertNull(PluginServerRules.ids("plugin:../x/hello"));
    assertNull(PluginServerRules.ids("java"));
  }

  @Test
  public void refusesShellsAndInterpreters() {
    assertTrue(PluginServerRules.isAllowedProgram("hello-ls"));
    for (String program : new String[] {"sh", "bash", "python3.13", "node", "coreutils", "a/b"}) {
      assertFalse(PluginServerRules.isAllowedProgram(program));
    }
  }

  @Test
  public void acceptsOnlyServerNames() {
    for (String program : new String[] {"clangd", "kotlin-ls", "foo-language-server", "x-lsp"}) {
      assertTrue(PluginServerRules.isAllowedProgram(program));
    }
    for (String program : new String[] {"ls", "openssl", "cargo", "apt-ls"}) {
      assertFalse(PluginServerRules.isAllowedProgram(program));
    }
  }
}
