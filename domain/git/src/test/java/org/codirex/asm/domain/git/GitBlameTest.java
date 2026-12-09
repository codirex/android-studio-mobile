package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class GitBlameTest {

  private static final String A = "1234567890abcdef1234567890abcdef12345678";
  private static final String N = "0000000000000000000000000000000000000000";

  @Test
  public void readsEachLineWithItsCommitAndAuthor() {
    String out =
        A + " 1 1 1\nauthor Ahmed\nauthor-mail <a@b>\nsummary first\nfilename a.txt\n\thello\n"
            + A + " 2 2\nauthor Ahmed\nsummary first\nfilename a.txt\n\t\tindented\n";
    List<GitBlame.Line> lines = GitBlame.parse(out);
    assertEquals(2, lines.size());
    assertEquals("12345678", lines.get(0).shortHash());
    assertEquals("Ahmed", lines.get(0).author());
    assertEquals("hello", lines.get(0).text());
    assertEquals("\tindented", lines.get(1).text());
    assertTrue(lines.get(0).committed());
  }

  @Test
  public void aLineNotCommittedYetIsMarked() {
    List<GitBlame.Line> lines =
        GitBlame.parse(N + " 1 1 1\nauthor Not Committed Yet\nfilename a.txt\n\tnew\n");
    assertEquals(1, lines.size());
    assertFalse(lines.get(0).committed());
  }

  @Test
  public void anEmptyLineIsKept() {
    List<GitBlame.Line> lines = GitBlame.parse(A + " 1 1 1\nauthor X\nfilename a\n\t\n");
    assertEquals(1, lines.size());
    assertEquals("", lines.get(0).text());
  }

  @Test
  public void nothingGivesNoLines() {
    assertTrue(GitBlame.parse(null).isEmpty());
    assertTrue(GitBlame.parse("").isEmpty());
  }
}
