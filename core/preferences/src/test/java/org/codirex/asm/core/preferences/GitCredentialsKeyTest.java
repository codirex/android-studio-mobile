package org.codirex.asm.core.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public final class GitCredentialsKeyTest {

  @Test
  public void aHostNameBecomesALowerCaseKey() {
    assertEquals("token.github.com", GitCredentials.key(" GitHub.com "));
  }

  @Test
  public void somethingThatIsNoHostHasNoKey() {
    assertNull(GitCredentials.key(null));
    assertNull(GitCredentials.key(""));
    assertNull(GitCredentials.key("a b"));
    assertNull(GitCredentials.key("host/path"));
  }
}
