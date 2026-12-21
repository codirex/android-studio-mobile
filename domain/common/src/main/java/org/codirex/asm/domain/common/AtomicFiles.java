package org.codirex.asm.domain.common;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Writes a file so that a reader, or a crash in the middle, sees either the old content or the new
 * one, never half of it (ADR-0048). The text goes to a temporary file in the same folder, is synced
 * to disk, and replaces the target in one step.
 *
 * <p>Use this for anything the user would miss: source files, layouts, resources. A symbolic link
 * is followed, so the link itself stays.
 */
public final class AtomicFiles {

  private AtomicFiles() {}

  /** Writes {@code text} as UTF-8, creating missing parent folders. */
  public static void write(File file, String text) throws IOException {
    write(file, text.getBytes(StandardCharsets.UTF_8));
  }

  public static void write(File file, byte[] bytes) throws IOException {
    File target = file.getAbsoluteFile();
    if (target.isDirectory()) {
      throw new IOException("is a directory: " + file);
    }
    if (Files.isSymbolicLink(target.toPath())) {
      target = target.toPath().toRealPath().toFile();
    }
    File parent = target.getParentFile();
    if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
      throw new IOException("cannot create " + parent);
    }
    File temp = File.createTempFile(".asm-", ".tmp", parent);
    boolean moved = false;
    try {
      try (FileOutputStream out = new FileOutputStream(temp)) {
        out.write(bytes);
        out.getFD().sync();
      }
      replace(temp, target);
      moved = true;
    } finally {
      if (!moved && !temp.delete() && temp.exists()) {
        temp.deleteOnExit();
      }
    }
  }

  private static void replace(File from, File to) throws IOException {
    try {
      Files.move(
          from.toPath(),
          to.toPath(),
          StandardCopyOption.ATOMIC_MOVE,
          StandardCopyOption.REPLACE_EXISTING);
    } catch (AtomicMoveNotSupportedException e) {
      Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }
  }
}
