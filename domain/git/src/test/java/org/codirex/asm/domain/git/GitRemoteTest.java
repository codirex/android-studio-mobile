package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class GitRemoteTest {

  @Test
  public void readsAnHttpsAddress() {
    GitRemote r = GitRemote.parse("https://github.com/codirex/android-studio-mobile.git");
    assertNotNull(r);
    assertEquals("github.com", r.host());
    assertEquals("codirex", r.owner());
    assertEquals("android-studio-mobile", r.repo());
    assertTrue(r.isGitHub());
    assertFalse(r.isSsh());
  }

  @Test
  public void readsAddressesWithoutDotGitAndWithTrailingSlash() {
    assertEquals("repo", GitRemote.parse("https://gitlab.com/group/sub/repo/").repo());
    assertEquals("group/sub", GitRemote.parse("https://gitlab.com/group/sub/repo").owner());
  }

  @Test
  public void readsScpAndSshAddresses() {
    GitRemote scp = GitRemote.parse("git@github.com:codirex/asm-packages.git");
    assertTrue(scp.isSsh());
    assertEquals("asm-packages", scp.repo());
    GitRemote ssh = GitRemote.parse("ssh://git@example.org:2222/team/app.git");
    assertTrue(ssh.isSsh());
    assertEquals("example.org", ssh.host());
    assertEquals("team", ssh.owner());
  }

  @Test
  public void ownerSlashRepoMeansGitHub() {
    GitRemote r = GitRemote.parse(" codirex/asm-packages ");
    assertEquals("https://github.com/codirex/asm-packages.git", r.url());
    assertEquals("asm-packages", r.folderName());
  }

  @Test
  public void refusesAnythingElse() {
    assertNull(GitRemote.parse(null));
    assertNull(GitRemote.parse(""));
    assertNull(GitRemote.parse("--upload-pack=evil"));
    assertNull(GitRemote.parse("ext::sh -c evil"));
    assertNull(GitRemote.parse("https://github.com/only-owner"));
    assertNull(GitRemote.parse("file:///etc/passwd"));
    assertNull(GitRemote.parse("a b/c"));
  }
}
