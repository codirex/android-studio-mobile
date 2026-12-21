package org.codirex.asm.domain.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class AtomicFilesTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private static String read(File file) throws IOException {
    return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
  }

  private static int entries(File folder) {
    String[] names = folder.list();
    return names == null ? 0 : names.length;
  }

  @Test
  public void createsTheFileAndItsParentFolders() throws Exception {
    File file = new File(tmp.getRoot(), "a/b/c.txt");
    AtomicFiles.write(file, "héllo");
    assertEquals("héllo", read(file));
  }

  @Test
  public void replacesTheContentAndLeavesNoTemporaryFile() throws Exception {
    File file = tmp.newFile("x.xml");
    AtomicFiles.write(file, "one");
    AtomicFiles.write(file, "two");
    assertEquals("two", read(file));
    assertEquals(1, entries(tmp.getRoot()));
  }

  @Test
  public void aDirectoryIsRefusedAndNothingIsLeftBehind() throws Exception {
    File folder = tmp.newFolder("dir");
    try {
      AtomicFiles.write(folder, "x");
      fail("a directory cannot be written");
    } catch (IOException expected) {
      assertTrue(folder.isDirectory());
    }
    assertEquals(0, entries(folder));
    assertEquals(1, entries(tmp.getRoot()));
  }

  @Test
  public void aFailedWriteKeepsTheOldContent() throws Exception {
    File file = tmp.newFile("keep.txt");
    AtomicFiles.write(file, "old");
    // The parent of the target is a plain file, so the temporary file cannot be created.
    File impossible = new File(file, "child.txt");
    try {
      AtomicFiles.write(impossible, "new");
      fail("cannot write below a file");
    } catch (IOException expected) {
      assertEquals("old", read(file));
    }
  }

  @Test
  public void aSymbolicLinkIsFollowedAndStaysALink() throws Exception {
    File real = tmp.newFile("real.txt");
    File link = new File(tmp.getRoot(), "link.txt");
    try {
      Files.createSymbolicLink(link.toPath(), real.toPath());
    } catch (UnsupportedOperationException | IOException e) {
      return; // a file system without links
    }
    AtomicFiles.write(link, "through the link");
    assertTrue(Files.isSymbolicLink(link.toPath()));
    assertEquals("through the link", read(real));
  }

  @Test
  public void writersAtTheSameTimeNeverMixTheirContent() throws Exception {
    final File file = tmp.newFile("race.txt");
    final String a = repeat('a', 200_000);
    final String b = repeat('b', 200_000);
    final CountDownLatch go = new CountDownLatch(1);
    final List<Throwable> errors = new ArrayList<>();
    Thread[] writers = new Thread[2];
    for (int i = 0; i < writers.length; i++) {
      final String text = i == 0 ? a : b;
      writers[i] =
          new Thread(
              () -> {
                try {
                  go.await();
                  for (int n = 0; n < 30; n++) {
                    AtomicFiles.write(file, text);
                  }
                } catch (Throwable t) {
                  synchronized (errors) {
                    errors.add(t);
                  }
                }
              });
      writers[i].start();
    }
    go.countDown();
    for (int n = 0; n < 60; n++) {
      String seen = read(file);
      assertTrue("a half-written file was visible", seen.isEmpty() || seen.equals(a) || seen.equals(b));
    }
    for (Thread writer : writers) {
      writer.join();
    }
    assertEquals(errors.toString(), 0, errors.size());
    String end = read(file);
    assertTrue(end.equals(a) || end.equals(b));
    assertEquals(1, entries(tmp.getRoot()));
  }

  private static String repeat(char c, int n) {
    char[] chars = new char[n];
    java.util.Arrays.fill(chars, c);
    return new String(chars);
  }
}
