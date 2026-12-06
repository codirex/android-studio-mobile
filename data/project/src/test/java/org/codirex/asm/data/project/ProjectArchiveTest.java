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
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class ProjectArchiveTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private static void write(File file, String text) throws IOException {
    file.getParentFile().mkdirs();
    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
  }

  private static String read(File file) throws IOException {
    return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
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

  private File emptyTarget() throws IOException {
    return tmp.newFolder();
  }

  @Test
  public void roundTripKeepsFilesAndFlattensTheTopFolder() throws IOException {
    File project = new File(tmp.newFolder(), "Demo");
    write(new File(project, ".asm/project.properties"), "format=1");
    write(new File(project, "app/src/Main.java"), "class Main {}");
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ProjectArchive.zip(project, out, false);

    File target = emptyTarget();
    ProjectArchive.unzip(new ByteArrayInputStream(out.toByteArray()), target);

    assertEquals("class Main {}", read(new File(target, "app/src/Main.java")));
    assertTrue(new File(target, ".asm/project.properties").isFile());
    assertFalse("the top folder is gone", new File(target, "Demo").exists());
  }

  @Test
  public void buildOutputIsLeftOutUnlessAsked() throws IOException {
    File project = new File(tmp.newFolder(), "Demo");
    write(new File(project, "settings.gradle"), "");
    write(new File(project, "app/build/out.apk"), "apk");
    write(new File(project, ".gradle/cache"), "x");

    ByteArrayOutputStream lean = new ByteArrayOutputStream();
    ProjectArchive.zip(project, lean, false);
    File leanTarget = emptyTarget();
    ProjectArchive.unzip(new ByteArrayInputStream(lean.toByteArray()), leanTarget);
    assertFalse(new File(leanTarget, "app/build").exists());
    assertFalse(new File(leanTarget, ".gradle").exists());

    ByteArrayOutputStream full = new ByteArrayOutputStream();
    ProjectArchive.zip(project, full, true);
    File fullTarget = emptyTarget();
    ProjectArchive.unzip(new ByteArrayInputStream(full.toByteArray()), fullTarget);
    assertTrue(new File(fullTarget, "app/build/out.apk").isFile());
  }

  @Test
  public void anEntryThatLeavesTheTargetIsRefused() throws IOException {
    File target = emptyTarget();
    try {
      ProjectArchive.unzip(new ByteArrayInputStream(zipOf("../evil.txt", "x")), target);
      fail("expected a refusal");
    } catch (ProjectArchive.InvalidArchiveException expected) {
      assertFalse(new File(target.getParentFile(), "evil.txt").exists());
    }
  }

  @Test
  public void aFolderThatIsNotAProjectIsNotFlattened() throws IOException {
    File target = emptyTarget();
    ProjectArchive.unzip(new ByteArrayInputStream(zipOf("notes/a.txt", "a")), target);
    assertTrue(new File(target, "notes/a.txt").isFile());
  }

  @Test
  public void aTopFolderWithBuildFilesIsFlattenedEvenWhenItHoldsAChildWithItsOwnName() throws IOException {
    File target = emptyTarget();
    ProjectArchive.unzip(
        new ByteArrayInputStream(zipOf("app/build.gradle", "x", "app/app/Foo.java", "y")), target);
    assertTrue(new File(target, "build.gradle").isFile());
    assertTrue(new File(target, "app/Foo.java").isFile());
  }

  @Test
  public void notAZipIsInvalid() throws IOException {
    try {
      ProjectArchive.unzip(new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)), emptyTarget());
      fail("expected a refusal");
    } catch (ProjectArchive.InvalidArchiveException expected) {
      // fine
    }
  }
}
