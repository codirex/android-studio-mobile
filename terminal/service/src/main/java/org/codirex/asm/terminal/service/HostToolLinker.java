package org.codirex.asm.terminal.service;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * Makes the programs that Google ships for the SDK run on the device (ADR-0030). The build-tools,
 * CMake and the NDK come as x86-64 Linux programs; the kernel refuses them, and the shell then
 * reads their bytes as a script ("Syntax error: ')' unexpected"). The userland has programs of the
 * same names built for the device, so every x86-64 program of those folders that the userland also
 * has is replaced by a link to the userland's one. Anything else is left as it is: scripts, jars,
 * data, and programs the userland has no counterpart for.
 */
final class HostToolLinker {

  /** The machine number of x86-64 in the header of an ELF file. */
  private static final int ELF_MACHINE_X86_64 = 62;

  private final File userlandBin;

  /** @param userlandBin the {@code bin} folder of the userland, where the replacements are */
  HostToolLinker(File userlandBin) {
    this.userlandBin = userlandBin;
  }

  /**
   * Replaces the x86-64 programs in the tool folders of the SDK at {@code sdkRoot}: build-tools,
   * CMake, platform-tools and the NDK (its LLVM tools and its own prebuilt tools). It also makes
   * the NDK's compiler reachable for its CMake toolchain (see {@link #linkHostTagContents}).
   *
   * @return how many programs were replaced
   */
  int linkSdk(File sdkRoot) {
    int replaced = 0;
    for (File tools : children(new File(sdkRoot, "build-tools"))) {
      replaced += link(tools);
    }
    for (File cmake : children(new File(sdkRoot, "cmake"))) {
      replaced += link(new File(cmake, "bin"));
    }
    replaced += link(new File(sdkRoot, "platform-tools"));
    for (File ndk : children(new File(sdkRoot, "ndk"))) {
      for (File host : children(new File(ndk, "toolchains/llvm/prebuilt"))) {
        replaced += link(new File(host, "bin"));
      }
      for (File host : children(new File(ndk, "prebuilt"))) {
        replaced += link(new File(host, "bin"));
      }
      linkHostTagContents(new File(ndk, "toolchains/llvm/prebuilt"));
    }
    return replaced;
  }

  /**
   * The NDK's CMake toolchain looks for its compiler in {@code toolchains/llvm/prebuilt/<host
   * tag>}, and it takes the tag from the name of the host system. CMake on Android names its host
   * {@code Android}, which the toolchain does not know, so the tag is empty and the compiler is
   * looked for in {@code prebuilt/bin}. For that path to exist, everything in the {@code
   * linux-x86_64} folder is also reachable directly in {@code prebuilt}, through links. Names that
   * are already there are left alone, so running this again changes nothing.
   *
   * @return how many links were made
   */
  int linkHostTagContents(File prebuilt) {
    File tagged = new File(prebuilt, "linux-x86_64");
    File[] entries = tagged.listFiles();
    if (entries == null) {
      return 0;
    }
    int made = 0;
    for (File entry : entries) {
      Path link = new File(prebuilt, entry.getName()).toPath();
      if (Files.exists(link, LinkOption.NOFOLLOW_LINKS)) {
        continue;
      }
      try {
        Files.createSymbolicLink(link, new File("linux-x86_64", entry.getName()).toPath());
        made++;
      } catch (IOException | RuntimeException e) {
        // The build then fails with CMake's own message; nothing else is harmed.
      }
    }
    return made;
  }

  /** Replaces the x86-64 programs directly inside {@code directory}; returns how many. */
  int link(File directory) {
    File[] files = directory.listFiles();
    if (files == null) {
      return 0;
    }
    int replaced = 0;
    for (File file : files) {
      File replacement = new File(userlandBin, file.getName());
      if (!replacement.isFile() || !isX86_64Program(file)) {
        continue;
      }
      Path path = file.toPath();
      try {
        Files.delete(path);
        Files.createSymbolicLink(path, replacement.toPath());
        replaced++;
      } catch (IOException | RuntimeException e) {
        // The build then fails with the program's own message; nothing else is harmed.
      }
    }
    return replaced;
  }

  /** True for a regular file (or a link to one) whose ELF header says x86-64. */
  static boolean isX86_64Program(File file) {
    if (!file.isFile()) {
      return false;
    }
    byte[] header = new byte[20];
    try (InputStream in = new FileInputStream(file)) {
      int read = 0;
      while (read < header.length) {
        int count = in.read(header, read, header.length - read);
        if (count < 0) {
          return false;
        }
        read += count;
      }
    } catch (IOException e) {
      return false;
    }
    boolean elf = header[0] == 0x7F && header[1] == 'E' && header[2] == 'L' && header[3] == 'F';
    // e_machine is two bytes at offset 18, in the byte order of the file (header[5]: 1 = little).
    int machine =
        header[5] == 2
            ? ((header[18] & 0xFF) << 8) | (header[19] & 0xFF)
            : ((header[19] & 0xFF) << 8) | (header[18] & 0xFF);
    return elf && machine == ELF_MACHINE_X86_64;
  }

  private static File[] children(File directory) {
    File[] files = directory.listFiles();
    return files == null ? new File[0] : files;
  }
}
