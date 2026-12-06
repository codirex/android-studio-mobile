package org.codirex.asm.data.project;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.codirex.asm.core.fs.FileOperations;
import org.codirex.asm.domain.project.PackageName;
import org.codirex.asm.domain.project.Project;
import org.codirex.asm.domain.project.ProjectException;
import org.codirex.asm.domain.project.ProjectException.Reason;
import org.codirex.asm.domain.project.ProjectName;
import org.codirex.asm.domain.project.ProjectSpec;
import org.codirex.asm.domain.project.ProjectType;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class FileProjectTransferTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private final FileOperations files = FileOperations.local();
  private File root;
  private FileProjectRepository repository;
  private FileProjectTransfer transfer;

  @Before
  public void setUp() {
    root = new File(tmp.getRoot(), "projects");
    repository = new FileProjectRepository(files, root, () -> 1234L);
    transfer = new FileProjectTransfer(files, repository, new ProjectLocator(files, root), root);
  }

  private static byte[] zipOf(String... namesAndTexts) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    ZipOutputStream zip = new ZipOutputStream(bytes);
    for (int i = 0; i < namesAndTexts.length; i += 2) {
      zip.putNextEntry(new ZipEntry(namesAndTexts[i]));
      zip.write(namesAndTexts[i + 1].getBytes(StandardCharsets.UTF_8));
      zip.closeEntry();
    }
    zip.close();
    return bytes.toByteArray();
  }

  @Test
  public void exportThenImportRestoresTheProjectUnderANewName() throws Exception {
    repository.create(
        new ProjectSpec(ProjectName.of("Demo"), PackageName.of("org.codirex.demo"), ProjectType.ANDROID_LIBRARY));
    Files.write(new File(root, "Demo/App.java").toPath(), "class App {}".getBytes(StandardCharsets.UTF_8));
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    transfer.exportProject(ProjectName.of("Demo"), out, false);

    Project imported = transfer.importProject(new ByteArrayInputStream(out.toByteArray()), "Demo.zip");

    assertEquals("Demo-2", imported.name().value());
    assertEquals("org.codirex.demo", imported.packageName().value());
    assertEquals(ProjectType.ANDROID_LIBRARY, imported.type());
    assertTrue(new File(root, "Demo-2/App.java").isFile());
    assertEquals(2, repository.list().size());
  }

  @Test
  public void aForeignArchiveGetsMetadataFromItsGradleFiles() throws Exception {
    byte[] archive =
        zipOf(
            "Shop/settings.gradle", "include ':app'",
            "Shop/app/build.gradle", "apply plugin: 'com.android.application'\nandroid { namespace 'org.shop.app' }");

    Project imported = transfer.importProject(new ByteArrayInputStream(archive), "Shop (1).zip");

    assertEquals("Shop (1)", imported.name().value());
    assertEquals("org.shop.app", imported.packageName().value());
    assertEquals(ProjectType.APPLICATION, imported.type());
    assertTrue(new File(root, "Shop (1)/app/build.gradle").isFile());
  }

  @Test
  public void aBrokenArchiveLeavesNothingBehind() throws Exception {
    try {
      transfer.importProject(new ByteArrayInputStream("nope".getBytes(StandardCharsets.UTF_8)), "x.zip");
      fail("expected INVALID_ARCHIVE");
    } catch (ProjectException e) {
      assertEquals(Reason.INVALID_ARCHIVE, e.reason());
    }
    assertTrue(repository.list().isEmpty());
    String[] left = root.list();
    assertEquals(0, left == null ? 0 : left.length);
  }

  @Test
  public void exportOfAnUnknownProjectIsNotFound() {
    try {
      transfer.exportProject(ProjectName.of("Nope"), new ByteArrayOutputStream(), false);
      fail("expected NOT_FOUND");
    } catch (ProjectException e) {
      assertEquals(Reason.NOT_FOUND, e.reason());
    }
  }

  @Test
  public void fileNamesBecomeProjectNames() {
    assertEquals("My App", FileProjectTransfer.baseName("My App.zip"));
    assertEquals("a-b", FileProjectTransfer.baseName("a/b.ZIP"));
    assertEquals("imported-project", FileProjectTransfer.baseName(".zip"));
    assertFalse(FileProjectTransfer.baseName("x".repeat(200)).length() > ProjectName.MAX_LENGTH);
  }
}
