package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public final class GitRemoteListTest {

  @Test
  public void readsOneEntryPerRemote() {
    List<String[]> list =
        GitRemoteList.parse(
            "origin\thttps://github.com/a/b.git (fetch)\norigin\thttps://github.com/a/b.git (push)\n"
                + "up\tgit@github.com:c/d.git (fetch)\nup\tgit@github.com:c/d.git (push)\n");
    assertEquals(2, list.size());
    assertEquals("origin", list.get(0)[0]);
    assertEquals("https://github.com/a/b.git", list.get(0)[1]);
    assertEquals("git@github.com:c/d.git", list.get(1)[1]);
  }

  @Test
  public void aRemoteWithOnlyAPushAddressIsKept() {
    List<String[]> list = GitRemoteList.parse("x\thttps://h/r (push)\n");
    assertEquals(1, list.size());
    assertEquals("https://h/r", list.get(0)[1]);
  }

  @Test
  public void emptyOutputHasNoRemotes() {
    assertTrue(GitRemoteList.parse("").isEmpty());
    assertTrue(GitRemoteList.parse(null).isEmpty());
  }

  @Test
  public void readsTags() {
    assertEquals(Arrays.asList("v2", "v1"), GitRemoteList.parseTags("v2\n\nv1\n"));
  }
}
