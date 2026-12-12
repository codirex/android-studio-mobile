package org.codirex.asm.terminal.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class HostToolLinkerNdkLayoutTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  private File userland;
  private File sdk;
  private File prebuilt;

  @Before
  public void setUp() throws IOException {
    userland = temp.newFolder("usr", "bin");
    sdk = temp.newFolder("sdk");
    prebuilt = new File(sdk, "ndk/28.2.13676358/toolchains/llvm/prebuilt");
    File tagged = new File(prebuilt, "linux-x86_64");
    new File(tagged, "bin").mkdirs();
    new File(tagged, "sysroot").mkdirs();
    Files.write(new File(tagged, "bin/clang").toPath(), new byte[] {1});
    Files.write(new File(tagged, "AndroidVersion.txt").toPath(), new byte[] {2});
  }

  @Test
  public void everythingOfTheHostFolderIsAlsoDirectlyInPrebuilt() throws IOException {
    new HostToolLinker(userland).linkSdk(sdk);

    assertTrue(new File(prebuilt, "bin/clang").isFile());
    assertTrue(new File(prebuilt, "sysroot").isDirectory());
    assertTrue(new File(prebuilt, "AndroidVersion.txt").isFile());
    assertTrue(Files.isSymbolicLink(new File(prebuilt, "bin").toPath()));
    assertEquals(
        new File("linux-x86_64", "bin").toPath(),
        Files.readSymbolicLink(new File(prebuilt, "bin").toPath()));
  }

  @Test
  public void runningItAgainChangesNothing() {
    HostToolLinker linker = new HostToolLinker(userland);
    assertEquals(3, linker.linkHostTagContents(prebuilt));
    assertEquals(0, linker.linkHostTagContents(prebuilt));
    linker.linkSdk(sdk);
    assertTrue(new File(prebuilt, "bin/clang").isFile());
  }

  @Test
  public void anExistingNameIsLeftAlone() throws IOException {
    File own = new File(prebuilt, "bin");
    own.mkdirs();

    assertEquals(2, new HostToolLinker(userland).linkHostTagContents(prebuilt));

    assertTrue(own.isDirectory());
    assertTrue(!Files.isSymbolicLink(own.toPath()));
  }

  @Test
  public void aMissingNdkIsFine() {
    assertEquals(0, new HostToolLinker(userland).linkHostTagContents(new File(sdk, "nothing")));
  }
}
