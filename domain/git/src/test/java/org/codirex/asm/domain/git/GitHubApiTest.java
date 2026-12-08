package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class GitHubApiTest {

  @Test
  public void acceptsOrdinaryNames() {
    assertTrue(GitHubApi.isValidRepoName("my-app_1.0"));
    assertFalse(GitHubApi.isValidRepoName(""));
    assertFalse(GitHubApi.isValidRepoName("a b"));
    assertFalse(GitHubApi.isValidRepoName(".."));
    assertFalse(GitHubApi.isValidRepoName("a/b"));
    assertFalse(GitHubApi.isValidRepoName(null));
  }

  @Test
  public void buildsTheBody() {
    assertEquals("{\"name\":\"x\",\"private\":true,\"auto_init\":false}", GitHubApi.createRepoBody("x", true));
  }

  @Test(expected = IllegalArgumentException.class)
  public void refusesABadNameInTheBody() {
    GitHubApi.createRepoBody("a\"b", false);
  }

  @Test
  public void readsTheCloneUrl() {
    assertEquals(
        "https://github.com/o/r.git",
        GitHubApi.parseCloneUrl("{\"id\":1, \"clone_url\": \"https://github.com/o/r.git\", \"x\":2}"));
    assertNull(GitHubApi.parseCloneUrl("{}"));
    assertNull(GitHubApi.parseCloneUrl(null));
  }

  @Test
  public void readsTheErrorMessage() {
    assertEquals("Bad credentials", GitHubApi.parseMessage("{\"message\":\"Bad credentials\",\"status\":\"401\"}"));
    assertNull(GitHubApi.parseMessage("{}"));
  }
}
