package org.codirex.asm.terminal.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class HostToolLinkerTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  private File userland;
  private File sdk;

  @Before
  public void setUp() throws IOException {
    userland = temp.newFolder("usr", "bin");
    sdk = temp.newFolder("sdk");
  }

  /** A file with the start of a little-endian 64-bit ELF header of the given machine. */
  private static void elf(File file, int machine) throws IOException {
    byte[] bytes = new byte[64];
    bytes[0] = 0x7F;
    bytes[1] = 'E';
    bytes[2] = 'L';
    bytes[3] = 'F';
    bytes[4] = 2;
    bytes[5] = 1;
    bytes[18] = (byte) (machine & 0xFF);
    bytes[19] = (byte) (machine >> 8);
    file.getParentFile().mkdirs();
    Files.write(file.toPath(), bytes);
  }

  private File tool(String path) {
    return new File(sdk, path);
  }

  @Test
  public void replacesAnX86ProgramThatTheUserlandHas() throws IOException {
    elf(new File(userland, "aidl"), 183);
    File aidl = tool("build-tools/36.0.0/aidl");
    elf(aidl, 62);

    assertEquals(1, new HostToolLinker(userland).linkSdk(sdk));

    assertTrue(Files.isSymbolicLink(aidl.toPath()));
    assertEquals(new File(userland, "aidl").toPath(), Files.readSymbolicLink(aidl.toPath()));
  }

  @Test
  public void leavesAProgramTheUserlandHasNoCounterpartFor() throws IOException {
    File tool = tool("build-tools/36.0.0/dexdump");
    elf(tool, 62);

    assertEquals(0, new HostToolLinker(userland).linkSdk(sdk));

    assertFalse(Files.isSymbolicLink(tool.toPath()));
  }

  @Test
  public void leavesScriptsAndProgramsOfOtherMachines() throws IOException {
    elf(new File(userland, "d8"), 183);
    elf(new File(userland, "zipalign"), 183);
    File script = tool("build-tools/36.0.0/d8");
    script.getParentFile().mkdirs();
    Files.write(script.toPath(), "#!/bin/sh\nexit 0\n".getBytes(StandardCharsets.UTF_8));
    File arm = tool("build-tools/36.0.0/zipalign");
    elf(arm, 183);

    assertEquals(0, new HostToolLinker(userland).linkSdk(sdk));

    assertFalse(Files.isSymbolicLink(script.toPath()));
    assertFalse(Files.isSymbolicLink(arm.toPath()));
  }

  @Test
  public void coversCmakeAndTheNdk() throws IOException {
    for (String name : new String[] {"cmake", "ninja", "clang", "llvm-ar", "make"}) {
      elf(new File(userland, name), 183);
    }
    File cmake = tool("cmake/3.22.1/bin/cmake");
    File ninja = tool("cmake/3.22.1/bin/ninja");
    File clang = tool("ndk/28.2.13676358/toolchains/llvm/prebuilt/linux-x86_64/bin/clang");
    File ar = tool("ndk/28.2.13676358/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-ar");
    File make = tool("ndk/28.2.13676358/prebuilt/linux-x86_64/bin/make");
    for (File file : new File[] {cmake, ninja, clang, ar, make}) {
      elf(file, 62);
    }

    assertEquals(5, new HostToolLinker(userland).linkSdk(sdk));

    for (File file : new File[] {cmake, ninja, clang, ar, make}) {
      assertTrue(file.getPath(), Files.isSymbolicLink(file.toPath()));
    }
  }

  @Test
  public void replacesALinkToAnX86Program() throws IOException {
    elf(new File(userland, "clang"), 183);
    File real = tool("ndk/28.2.13676358/toolchains/llvm/prebuilt/linux-x86_64/bin/clang-19");
    elf(real, 62);
    File link = tool("ndk/28.2.13676358/toolchains/llvm/prebuilt/linux-x86_64/bin/clang");
    Files.createSymbolicLink(link.toPath(), real.toPath());

    assertEquals(1, new HostToolLinker(userland).linkSdk(sdk));

    assertEquals(new File(userland, "clang").toPath(), Files.readSymbolicLink(link.toPath()));
    assertTrue(real.isFile());
  }

  @Test
  public void runningAgainChangesNothing() throws IOException {
    elf(new File(userland, "aidl"), 183);
    elf(tool("build-tools/36.0.0/aidl"), 62);
    HostToolLinker linker = new HostToolLinker(userland);

    assertEquals(1, linker.linkSdk(sdk));
    assertEquals(0, linker.linkSdk(sdk));
  }

  @Test
  public void aMissingSdkIsFine() {
    assertEquals(0, new HostToolLinker(userland).linkSdk(new File(sdk, "nothing")));
  }

  @Test
  public void recognisesTheMachineInTheHeader() throws IOException {
    File x86 = temp.newFile("x86");
    File arm = temp.newFile("arm");
    File text = temp.newFile("text");
    elf(x86, 62);
    elf(arm, 183);
    Files.write(text.toPath(), "hello, this is not a program".getBytes(StandardCharsets.UTF_8));

    assertTrue(HostToolLinker.isX86_64Program(x86));
    assertFalse(HostToolLinker.isX86_64Program(arm));
    assertFalse(HostToolLinker.isX86_64Program(text));
    assertFalse(HostToolLinker.isX86_64Program(new File(temp.getRoot(), "missing")));
  }
}
