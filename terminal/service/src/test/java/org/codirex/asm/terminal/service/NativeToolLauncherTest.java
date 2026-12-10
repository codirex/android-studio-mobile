package org.codirex.asm.terminal.service;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class NativeToolLauncherTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  @Test
  public void onlyTheAnalysisToolsAreAllowed() {
    assertTrue(NativeToolLauncher.isAllowed(Arrays.asList("clang-tidy", "--quiet", "a.cpp")));
    assertFalse(NativeToolLauncher.isAllowed(Arrays.asList("sh", "-c", "evil")));
    assertFalse(NativeToolLauncher.isAllowed(Arrays.asList("/system/bin/sh")));
  }

  @Test
  public void emptyOrOddArgumentsAreRefused() {
    assertFalse(NativeToolLauncher.isAllowed(null));
    assertFalse(NativeToolLauncher.isAllowed(Arrays.<String>asList()));
    assertFalse(NativeToolLauncher.isAllowed(Arrays.asList("clang-tidy", "a\0b")));
  }

  @Test
  public void aFolderOutsideTheProjectsIsRefused() throws IOException {
    File files = temp.newFolder("files");
    NativeToolLauncher launcher = new NativeToolLauncher(files);
    try {
      launcher.start(temp.newFolder("elsewhere").getPath(), Arrays.asList("clang-tidy"));
      fail("expected the folder to be refused");
    } catch (IllegalArgumentException expected) {
      assertTrue(expected.getMessage().contains("not a project folder"));
    }
  }

  @Test
  public void aMissingToolIsReportedAsNotInstalled() throws IOException {
    File files = temp.newFolder("files");
    File project = new File(files, "projects/demo");
    assertTrue(project.mkdirs());
    try {
      new NativeToolLauncher(files).start(project.getPath(), Arrays.asList("clang-tidy"));
      fail("expected the tool to be missing");
    } catch (IOException expected) {
      assertTrue(expected.getMessage().contains("not installed"));
    }
  }
}
