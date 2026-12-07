package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class GitStatusTest {

  @Test
  public void readsBranchUpstreamAndDistance() {
    GitStatus s = GitStatus.parse("## main...origin/main [ahead 2, behind 1]\0 M a.txt\0A  b.txt\0?? c.txt\0");
    assertEquals("main", s.branch());
    assertEquals("origin/main", s.upstream());
    assertEquals(2, s.ahead());
    assertEquals(1, s.behind());
    assertEquals(3, s.entries().size());
    assertEquals(1, s.staged().size());
    assertEquals("b.txt", s.staged().get(0).path());
    assertEquals(2, s.unstaged().size());
    assertTrue(s.entries().get(2).isUntracked());
  }

  @Test
  public void aFileChangedInBothPlacesIsStagedAndUnstaged() {
    GitStatus s = GitStatus.parse("## main\0MM x.java\0");
    assertEquals(1, s.staged().size());
    assertEquals(1, s.unstaged().size());
  }

  @Test
  public void readsARenameWithItsOldName() {
    GitStatus s = GitStatus.parse("## main\0R  new.txt\0old.txt\0 M z.txt\0");
    assertEquals(2, s.entries().size());
    assertEquals("new.txt", s.entries().get(0).path());
    assertEquals("old.txt", s.entries().get(0).originalPath());
    assertNull(s.entries().get(1).originalPath());
  }

  @Test
  public void readsConflicts() {
    GitStatus s = GitStatus.parse("## main\0UU both.txt\0");
    assertEquals(1, s.conflicts().size());
    assertTrue(s.staged().isEmpty());
    assertTrue(s.unstaged().isEmpty());
  }

  @Test
  public void readsSpecialBranchLines() {
    assertEquals("main", GitStatus.parse("## No commits yet on main\0").branch());
    GitStatus detached = GitStatus.parse("## HEAD (no branch)\0");
    assertTrue(detached.isDetached());
    assertTrue(detached.isClean());
    assertFalse(GitStatus.parse(null).isDetached());
  }

  @Test
  public void keepsSpacesInNames() {
    GitStatus s = GitStatus.parse("## main\0 M my file.txt\0");
    assertEquals("my file.txt", s.entries().get(0).path());
  }
}
