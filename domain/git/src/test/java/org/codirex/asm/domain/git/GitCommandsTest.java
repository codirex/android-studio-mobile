package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import org.junit.Test;

public final class GitCommandsTest {

  @Test
  public void namesCannotBecomeOptions() {
    assertFalse(GitCommands.isSafeRef("--upload-pack=x"));
    assertFalse(GitCommands.isSafeRef("-d"));
    assertFalse(GitCommands.isSafeRef("a..b"));
    assertFalse(GitCommands.isSafeRef("a b"));
    assertFalse(GitCommands.isSafeRef("x.lock"));
    assertTrue(GitCommands.isSafeRef("feature/login-2"));
    assertTrue(GitCommands.isSafeRef("origin/main"));
    assertTrue(GitCommands.isSafeRef("v1.0.0"));
  }

  @Test
  public void pathsComeAfterTheSeparator() {
    assertEquals(Arrays.asList("add", "-A", "--", "-rf", "a b.txt"), GitCommands.stage(Arrays.asList("-rf", "a b.txt")));
    assertEquals(Arrays.asList("restore", "--staged", "--", "x"), GitCommands.unstage(Arrays.asList("x")));
  }

  @Test
  public void aCloneChecksTheAddressAndTheFolder() {
    assertEquals(
        Arrays.asList("clone", "--progress", "--branch", "dev", "--depth", "1", "--recurse-submodules", "--", "https://github.com/a/b.git", "b"),
        GitCommands.clone("https://github.com/a/b.git", "b", "dev", 1, true));
    try {
      GitCommands.clone("ext::sh -c evil", "b", null, 0, false);
      fail();
    } catch (IllegalArgumentException expected) {
      // As wanted.
    }
    try {
      GitCommands.clone("a/b", "../escape", null, 0, false);
      fail();
    } catch (IllegalArgumentException expected) {
      // As wanted.
    }
  }

  @Test
  public void aForcedPushIsAlwaysWithLease() {
    assertEquals(
        Arrays.asList("push", "--progress", "-u", "--force-with-lease", "origin", "main"),
        GitCommands.push("origin", "main", true, true));
  }

  @Test
  public void anEmptyCommitMessageIsRefusedUnlessAmending() {
    try {
      GitCommands.commit("  ", false, false);
      fail();
    } catch (IllegalArgumentException expected) {
      // As wanted.
    }
    assertEquals(Arrays.asList("commit", "--no-edit", "--amend"), GitCommands.commit("", true, false));
    assertEquals(Arrays.asList("commit", "-m", "Fix", "--signoff"), GitCommands.commit("Fix", false, true));
  }

  @Test
  public void aConfigurationKeyIsChecked() {
    assertEquals(Arrays.asList("config", "--global", "user.name", "Ahmed"), GitCommands.setGlobal("user.name", "Ahmed"));
    try {
      GitCommands.setGlobal("core.sshCommand=evil --x", "v");
      fail();
    } catch (IllegalArgumentException expected) {
      // As wanted.
    }
  }

  @Test
  public void logLimitStaysInRange() {
    assertEquals("1000", GitCommands.log(99999, null, null).get(2));
    assertEquals("1", GitCommands.log(0, null, null).get(2));
  }

  @Test
  public void anUntrackedFileIsComparedWithNothing() {
    assertEquals(
        Arrays.asList("diff", "--no-color", "--no-ext-diff", "--no-index", "--", "/dev/null", "a.txt"),
        GitCommands.diffUntracked("a.txt"));
  }

  @Test
  public void tagsAreListedAndDeletedByName() {
    assertEquals(Arrays.asList("tag", "--list", "--sort=-creatordate"), GitCommands.tags());
    assertEquals(Arrays.asList("tag", "-d", "v1"), GitCommands.deleteTag("v1"));
  }

  @Test
  public void operationsCanBeContinuedAndAborted() {
    assertEquals(Arrays.asList("commit", "--no-edit"), GitCommands.continueOperation("merge"));
    assertEquals(Arrays.asList("rebase", "--continue"), GitCommands.continueOperation("rebase"));
    assertEquals(Arrays.asList("revert", "--abort"), GitCommands.abort("revert"));
  }

  @Test(expected = IllegalArgumentException.class)
  public void anUnknownOperationCannotBeContinued() {
    GitCommands.continueOperation("bisect");
  }

  @Test
  public void aConflictIsResolvedBySide() {
    assertEquals(Arrays.asList("restore", "--ours", "--", "a.txt"), GitCommands.resolveSide("a.txt", true));
    assertEquals(Arrays.asList("restore", "--theirs", "--", "a.txt"), GitCommands.resolveSide("a.txt", false));
  }

  @Test
  public void resetTakesAKnownMode() {
    assertEquals(Arrays.asList("reset", "--hard", "abc123"), GitCommands.reset("hard", "abc123"));
  }

  @Test(expected = IllegalArgumentException.class)
  public void resetRefusesAnUnknownMode() {
    GitCommands.reset("merge", "abc123");
  }

  @Test
  public void blameReadsOneFile() {
    assertEquals(
        Arrays.asList("blame", "--line-porcelain", "--", "a/b.txt"), GitCommands.blame("a/b.txt"));
  }

  @Test
  public void originUrlAsksForTheOrigin() {
    assertEquals(Arrays.asList("remote", "get-url", "origin"), GitCommands.originUrl());
  }
}
