package org.codirex.asm.terminal.service;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import org.junit.Test;

public final class GitLauncherTest {

  @Test
  public void onlyTheCommandsOfTheScreensAreAllowed() {
    assertTrue(GitLauncher.isAllowed(Arrays.asList("status", "--porcelain=v1")));
    assertTrue(GitLauncher.isAllowed(Arrays.asList("clone", "--", "https://github.com/a/b.git", "b")));
    assertFalse(GitLauncher.isAllowed(Arrays.asList("daemon")));
    assertFalse(GitLauncher.isAllowed(Arrays.asList("-c", "core.sshCommand=evil", "status")));
    assertFalse(GitLauncher.isAllowed(Arrays.asList("--upload-pack=evil", "status")));
  }

  @Test
  public void emptyOrOddArgumentsAreRefused() {
    assertFalse(GitLauncher.isAllowed(null));
    assertFalse(GitLauncher.isAllowed(Arrays.<String>asList()));
    assertFalse(GitLauncher.isAllowed(Arrays.asList("status", "a\0b")));
  }
}
