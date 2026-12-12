package org.codirex.asm.data.project;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.codirex.asm.core.fs.FileOperations;
import org.codirex.asm.domain.project.Project;
import org.codirex.asm.domain.project.ProjectName;
import org.codirex.asm.domain.project.ProjectType;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** A cloned or copied folder in the projects folder becomes a project. */
public final class FileProjectRepositoryAdoptTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private final FileOperations files = FileOperations.local();
  private final AtomicLong now = new AtomicLong(1000);
  private File root;
  private FileProjectRepository repository;

  @Before
  public void setUp() {
    root = new File(tmp.getRoot(), "projects");
    repository = new FileProjectRepository(files, root, now::incrementAndGet);
  }

  private File cloned(String name) throws IOException {
    File dir = new File(root, name);
    assertTrue(new File(dir, ".git/info").mkdirs());
    write(new File(dir, ".git/HEAD"), "ref: refs/heads/main\n");
    write(
        new File(dir, "app/build.gradle.kts"),
        "plugins { id(\"com.android.library\") }\nandroid { namespace = \"org.example.cloned\" }\n");
    return dir;
  }

  private static void write(File file, String text) throws IOException {
    file.getParentFile().mkdirs();
    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
  }

  @Test
  public void aClonedFolderIsListedWithWhatItsGradleFilesSay() throws Exception {
    cloned("Playit");

    List<Project> all = repository.list();

    assertEquals(1, all.size());
    assertEquals("Playit", all.get(0).name().value());
    assertEquals("org.example.cloned", all.get(0).packageName().value());
    assertEquals(ProjectType.ANDROID_LIBRARY, all.get(0).type());
    assertTrue(new File(root, "Playit/.asm/project.properties").isFile());
  }

  @Test
  public void findTakesItInToo() throws Exception {
    cloned("Playit");

    Optional<Project> found = repository.find(ProjectName.of("Playit"));

    assertTrue(found.isPresent());
    assertTrue(new File(root, "Playit/.asm/project.properties").isFile());
  }

  @Test
  public void theMetadataFolderIsKeptOutOfGit() throws Exception {
    File dir = cloned("Playit");
    write(new File(dir, ".git/info/exclude"), "# own rules\n*.log");

    repository.list();

    String exclude = files.readText(new File(dir, ".git/info/exclude"));
    assertEquals("# own rules\n*.log\n.asm/\n", exclude);
  }

  @Test
  public void listingAgainChangesNothing() throws Exception {
    File dir = cloned("Playit");
    repository.list();
    long created = repository.list().get(0).createdAt();
    String exclude = files.readText(new File(dir, ".git/info/exclude"));

    assertEquals(created, repository.list().get(0).createdAt());
    assertEquals(exclude, files.readText(new File(dir, ".git/info/exclude")));
  }

  @Test
  public void aFolderThatIsNotGitStillBecomesAProject() throws Exception {
    write(new File(root, "Copied/build.gradle"), "// nothing\n");

    assertEquals(1, repository.list().size());
    assertFalse(new File(root, "Copied/.git").exists());
  }

  @Test
  public void emptyHiddenAndLooseEntriesAreNotProjects() throws Exception {
    assertTrue(new File(root, "Empty").mkdirs());
    write(new File(root, ".hidden/file.txt"), "x");
    write(new File(root, "loose.txt"), "x");

    assertTrue(repository.list().isEmpty());
    assertFalse(new File(root, "Empty/.asm").exists());
  }
}
