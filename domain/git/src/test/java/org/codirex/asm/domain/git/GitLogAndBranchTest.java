package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public final class GitLogAndBranchTest {

  @Test
  public void readsCommits() {
    String f = "\u001f";
    String text =
        "aaaa1111" + f + "aaaa" + f + "Ahmed" + f + "a@x.org" + f + "1700000000" + f + "bbbb2222 cccc3333" + f + "Merge x" + f + "HEAD -> main, tag: v1\u001e"
            + "\n" + "bbbb2222" + f + "bbbb" + f + "Sam" + f + "s@x.org" + f + "1690000000" + f + "" + f + "First" + f + "\u001e";
    List<GitCommit> commits = GitCommit.parse(text);
    assertEquals(2, commits.size());
    assertTrue(commits.get(0).isMerge());
    assertEquals("Ahmed", commits.get(0).author());
    assertEquals(1700000000L, commits.get(0).time());
    assertEquals("HEAD -> main, tag: v1", commits.get(0).refs());
    assertFalse(commits.get(1).isMerge());
    assertTrue(commits.get(1).parents().isEmpty());
    assertEquals("First", commits.get(1).subject());
  }

  @Test
  public void readsBranches() {
    String text =
        "*\trefs/heads/main\tmain\torigin/main\t[ahead 1]\tabc1234\tFix it\n"
            + " \trefs/heads/dev\tdev\t\t\tdef5678\tWork\n"
            + " \trefs/remotes/origin/HEAD\torigin\t\t\tabc1234\tFix it\n"
            + " \trefs/remotes/origin/main\torigin/main\t\t\tabc1234\tFix it\n";
    List<GitBranch> branches = GitBranch.parse(text);
    assertEquals(3, branches.size());
    assertTrue(branches.get(0).isCurrent());
    assertEquals("[ahead 1]", branches.get(0).track());
    assertFalse(branches.get(1).isRemote());
    assertTrue(branches.get(2).isRemote());
    assertEquals("origin/main", branches.get(2).name());
  }
}
