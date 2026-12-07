package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public final class GitDiffTest {

  private static final String DIFF =
      "diff --git a/src/A.java b/src/A.java\n"
          + "index 111..222 100644\n"
          + "--- a/src/A.java\n"
          + "+++ b/src/A.java\n"
          + "@@ -1,3 +1,4 @@ class A\n"
          + " one\n"
          + "-two\n"
          + "+two!\n"
          + "+extra\n"
          + " three\n"
          + "@@ -10,2 +11,2 @@\n"
          + " ten\n"
          + "-eleven\n"
          + "+ELEVEN\n"
          + "diff --git a/new.txt b/new.txt\n"
          + "new file mode 100644\n"
          + "--- /dev/null\n"
          + "+++ b/new.txt\n"
          + "@@ -0,0 +1 @@\n"
          + "+hello\n"
          + "\\ No newline at end of file\n"
          + "diff --git a/logo.png b/logo.png\n"
          + "Binary files a/logo.png and b/logo.png differ\n";

  @Test
  public void splitsFilesAndHunks() {
    List<GitDiff.FileDiff> files = GitDiff.parse(DIFF);
    assertEquals(3, files.size());
    GitDiff.FileDiff a = files.get(0);
    assertEquals("src/A.java", a.path());
    assertEquals(2, a.hunks().size());
    assertEquals(3, a.additions());
    assertEquals(2, a.deletions());
    assertTrue(files.get(1).isNew());
    assertTrue(files.get(2).isBinary());
  }

  @Test
  public void numbersTheLines() {
    GitDiff.Hunk h = GitDiff.parse(DIFF).get(0).hunks().get(0);
    List<GitDiff.Line> lines = h.lines();
    assertEquals(GitDiff.Kind.CONTEXT, lines.get(0).kind());
    assertEquals(1, lines.get(0).oldNumber());
    assertEquals(1, lines.get(0).newNumber());
    assertEquals(GitDiff.Kind.REMOVED, lines.get(1).kind());
    assertEquals(2, lines.get(1).oldNumber());
    assertEquals(GitDiff.Kind.ADDED, lines.get(2).kind());
    assertEquals(2, lines.get(2).newNumber());
    assertEquals(GitDiff.Kind.ADDED, lines.get(3).kind());
    assertEquals(3, lines.get(3).newNumber());
    assertEquals(4, lines.get(4).newNumber());
    assertEquals(3, lines.get(4).oldNumber());
  }

  @Test
  public void keepsTheNoNewlineNote() {
    GitDiff.FileDiff n = GitDiff.parse(DIFF).get(1);
    List<GitDiff.Line> lines = n.hunks().get(0).lines();
    assertEquals(GitDiff.Kind.NOTE, lines.get(1).kind());
  }

  @Test
  public void aPatchOfOneHunkHasTheFileHeaderAndThatHunkOnly() {
    GitDiff.FileDiff a = GitDiff.parse(DIFF).get(0);
    String patch = a.patchOf(a.hunks().get(1));
    assertTrue(patch.startsWith("diff --git a/src/A.java b/src/A.java\nindex 111..222 100644\n--- a/src/A.java\n+++ b/src/A.java\n@@ -10,2 +11,2 @@\n"));
    assertTrue(patch.endsWith("+ELEVEN\n"));
    assertEquals(false, patch.contains("two!"));
  }

  @Test
  public void emptyTextHasNoFiles() {
    assertTrue(GitDiff.parse("").isEmpty());
    assertTrue(GitDiff.parse(null).isEmpty());
  }
}
