package org.codirex.asm.domain.project;

import java.io.InputStream;
import java.io.OutputStream;

/**
 * Moves whole projects in and out of the IDE as zip archives (ADR-0042). The caller owns the
 * streams and closes them; the archive is read or written completely before a method returns.
 */
public interface ProjectTransfer {

  /**
   * Writes the project as a zip archive. Build output ({@code build}, {@code .gradle}, {@code
   * .cxx}) is left out unless {@code includeBuildOutput} is set, so the archive stays small.
   *
   * @throws ProjectException with reason {@code NOT_FOUND} or {@code STORAGE}
   */
  void exportProject(ProjectName name, OutputStream out, boolean includeBuildOutput)
      throws ProjectException;

  /**
   * Creates a project from a zip archive. The project is named after {@code suggestedName} (a
   * file name such as {@code MyApp.zip} is fine); a number is added if the name is taken. An
   * archive from another tool works too: the package name and the type are read from its Gradle
   * files.
   *
   * @return the new project
   * @throws ProjectException with reason {@code INVALID_ARCHIVE} if the stream is not a usable
   *     archive, or {@code STORAGE}
   */
  Project importProject(InputStream in, String suggestedName) throws ProjectException;
}
