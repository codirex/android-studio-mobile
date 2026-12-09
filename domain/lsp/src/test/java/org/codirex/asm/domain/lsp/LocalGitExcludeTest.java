package org.codirex.asm.domain.lsp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class LocalGitExcludeTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  private String exclude() throws IOException {
    return new String(
        Files.readAllBytes(new File(temp.getRoot(), ".git/info/exclude").toPath()), StandardCharsets.UTF_8);
  }

  @Test
  public void aFolderThatIsNotARepositoryIsLeftAlone() throws IOException {
    assertFalse(LocalGitExclude.ensure(temp.getRoot(), ".cache/clangd/"));
    assertFalse(new File(temp.getRoot(), ".git").exists());
  }

  @Test
  public void theLineIsAddedOnceAndKeepsWhatWasThere() throws IOException {
    temp.newFolder(".git", "info");
    Files.write(
        new File(temp.getRoot(), ".git/info/exclude").toPath(), "# mine".getBytes(StandardCharsets.UTF_8));
    assertTrue(LocalGitExclude.ensure(temp.getRoot(), ".cache/clangd/"));
    assertFalse(LocalGitExclude.ensure(temp.getRoot(), ".cache/clangd/"));
    assertEquals("# mine\n.cache/clangd/\n", exclude());
  }

  @Test
  public void theInfoFolderIsCreated() throws IOException {
    temp.newFolder(".git");
    assertTrue(LocalGitExclude.ensure(temp.getRoot(), "x/"));
    assertEquals("x/\n", exclude());
  }
}
