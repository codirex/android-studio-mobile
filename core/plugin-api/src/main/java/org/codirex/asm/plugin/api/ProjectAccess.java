package org.codirex.asm.plugin.api;

import java.io.File;

/**
 * The open project. {@link #root()} needs {@code project.read}; a plugin that changes files there
 * needs {@code project.write} and writes through {@link #write}, so the editor and the file tree
 * can follow.
 */
public interface ProjectAccess {

  /** The project's folder, or null if no project is open. */
  File root();

  /** Writes a text file inside the project (a path that leaves it is refused). */
  void write(String relativePath, String text) throws java.io.IOException;
}
