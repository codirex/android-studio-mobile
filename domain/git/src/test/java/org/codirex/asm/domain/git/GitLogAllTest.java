package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public final class GitLogAllTest {

  @Test
  public void logAllAsksForEveryBranch() {
    assertTrue(GitCommands.logAll(50).contains("--all"));
    assertEquals("log", GitCommands.logAll(50).get(0));
  }

  @Test
  public void configValueOnlyTakesPlainKeys() {
    assertEquals("user.email", GitCommands.configValue("user.email").get(2));
    try {
      GitCommands.configValue("--global");
      fail("an option is not a key");
    } catch (IllegalArgumentException expected) {
      // Good.
    }
  }
}
