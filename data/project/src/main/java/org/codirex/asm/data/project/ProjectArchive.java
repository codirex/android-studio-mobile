package org.codirex.asm.data.project;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Reads and writes project archives with plain {@code java.util.zip}. Extraction never writes
 * outside the target folder (a name with {@code ..} is refused) and stops at fixed limits, so a
 * hostile archive cannot fill the storage.
 */
final class ProjectArchive {

  /** Thrown when the stream is not an archive we are willing to unpack. */
  static final class InvalidArchiveException extends IOException {
    private static final long serialVersionUID = 1L;

    InvalidArchiveException(String message) {
      super(message);
    }
  }

  static final long MAX_BYTES = 4L * 1024 * 1024 * 1024;
  static final int MAX_ENTRIES = 200_000;

  /** Folders that hold build output; left out of an export by default. */
  private static final Set<String> BUILD_OUTPUT = new HashSet<>(Arrays.asList("build", ".gradle", ".cxx"));

  private static final String[] PROJECT_MARKERS = {
    ".asm/project.properties",
    "settings.gradle",
    "settings.gradle.kts",
    "build.gradle",
    "build.gradle.kts",
    "gradlew",
    "pom.xml"
  };

  private ProjectArchive() {}

  /** Writes {@code directory} as an archive with one top-level folder named after it. */
  static void zip(File directory, OutputStream out, boolean includeBuildOutput) throws IOException {
    ZipOutputStream zip = new ZipOutputStream(out);
    String top = directory.getName() + "/";
    zip.putNextEntry(new ZipEntry(top));
    zip.closeEntry();
    add(zip, directory, top, includeBuildOutput);
    // finish, not close: the caller owns the stream.
    zip.finish();
    zip.flush();
  }

  private static void add(ZipOutputStream zip, File directory, String prefix, boolean includeBuild)
      throws IOException {
    File[] children = directory.listFiles();
    if (children == null) {
      throw new IOException("cannot list " + directory);
    }
    Arrays.sort(children);
    byte[] buffer = new byte[64 * 1024];
    for (File child : children) {
      // Links could lead outside the project, or loop.
      if (isSymbolicLink(child)) {
        continue;
      }
      if (child.isDirectory()) {
        if (!includeBuild && BUILD_OUTPUT.contains(child.getName())) {
          continue;
        }
        zip.putNextEntry(new ZipEntry(prefix + child.getName() + "/"));
        zip.closeEntry();
        add(zip, child, prefix + child.getName() + "/", includeBuild);
      } else if (child.isFile()) {
        ZipEntry entry = new ZipEntry(prefix + child.getName());
        entry.setTime(child.lastModified());
        zip.putNextEntry(entry);
        try (InputStream in = new FileInputStream(child)) {
          int read;
          while ((read = in.read(buffer)) > 0) {
            zip.write(buffer, 0, read);
          }
        }
        zip.closeEntry();
      }
    }
  }

  /**
   * Unpacks the archive into {@code target}, which must exist and be empty. If everything sits in
   * one top-level folder that looks like a project, that folder's content is moved up.
   *
   * @throws InvalidArchiveException if the stream is empty, not a zip, unsafe or too big
   */
  static void unzip(InputStream in, File target) throws IOException {
    String root = target.getCanonicalPath() + File.separator;
    long total = 0;
    int entries = 0;
    byte[] buffer = new byte[64 * 1024];
    ZipInputStream zip = new ZipInputStream(in);
    ZipEntry entry;
    try {
      while ((entry = zip.getNextEntry()) != null) {
        String name = entry.getName().replace('\\', '/');
        if (name.startsWith("__MACOSX/") || name.endsWith(".DS_Store")) {
          continue;
        }
        if (++entries > MAX_ENTRIES) {
          throw new InvalidArchiveException("too many entries");
        }
        File file = new File(target, name);
        String canonical = file.getCanonicalPath();
        if (!canonical.startsWith(root)) {
          throw new InvalidArchiveException("unsafe entry: " + name);
        }
        if (entry.isDirectory()) {
          if (!file.isDirectory() && !file.mkdirs()) {
            throw new IOException("cannot create " + file);
          }
          continue;
        }
        File parent = file.getParentFile();
        if (!parent.isDirectory() && !parent.mkdirs()) {
          throw new IOException("cannot create " + parent);
        }
        try (OutputStream out = new FileOutputStream(file)) {
          int read;
          while ((read = zip.read(buffer)) > 0) {
            total += read;
            if (total > MAX_BYTES) {
              throw new InvalidArchiveException("archive is too big");
            }
            out.write(buffer, 0, read);
          }
        }
        if (file.getName().equals("gradlew")) {
          file.setExecutable(true);
        }
      }
    } catch (java.util.zip.ZipException broken) {
      throw new InvalidArchiveException("not a zip archive: " + broken.getMessage());
    }
    if (entries == 0) {
      throw new InvalidArchiveException("the archive is empty");
    }
    flatten(target);
  }

  /** Whether {@code directory} holds the marks of a project: metadata, or a build file. */
  static boolean looksLikeProject(File directory) {
    for (String marker : PROJECT_MARKERS) {
      if (new File(directory, marker).exists()) {
        return true;
      }
    }
    return false;
  }

  private static void flatten(File target) throws IOException {
    File[] top = target.listFiles();
    if (top == null || top.length != 1 || !top[0].isDirectory()) {
      return;
    }
    if (looksLikeProject(target) || !looksLikeProject(top[0])) {
      return;
    }
    // The folder may hold a child with its own name, so it moves aside first.
    File aside = new File(target, ".import-" + System.nanoTime());
    move(top[0], aside);
    File[] children = aside.listFiles();
    if (children != null) {
      for (File child : children) {
        move(child, new File(target, child.getName()));
      }
    }
    if (!aside.delete()) {
      throw new IOException("cannot remove " + aside);
    }
  }

  private static void move(File from, File to) throws IOException {
    if (!from.renameTo(to)) {
      throw new IOException("cannot move " + from + " to " + to);
    }
  }

  /** True if {@code file} itself is a symbolic link (java.nio is not available on every API level we run on). */
  private static boolean isSymbolicLink(File file) throws IOException {
    File parent = file.getAbsoluteFile().getParentFile();
    File candidate = parent == null ? file : new File(parent.getCanonicalFile(), file.getName());
    return !candidate.getCanonicalFile().equals(candidate.getAbsoluteFile());
  }
}
