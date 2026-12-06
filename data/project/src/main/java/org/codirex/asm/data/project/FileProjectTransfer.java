package org.codirex.asm.data.project;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Optional;
import javax.inject.Inject;
import javax.inject.Singleton;
import org.codirex.asm.core.fs.FileOperations;
import org.codirex.asm.domain.project.PackageName;
import org.codirex.asm.domain.project.Project;
import org.codirex.asm.domain.project.ProjectException;
import org.codirex.asm.domain.project.ProjectException.Reason;
import org.codirex.asm.domain.project.ProjectName;
import org.codirex.asm.domain.project.ProjectSpec;
import org.codirex.asm.domain.project.ProjectTransfer;
import org.codirex.asm.domain.project.ProjectType;

/** Exports and imports projects as zip archives under the projects root (ADR-0042). */
@Singleton
final class FileProjectTransfer implements ProjectTransfer {

  private static final String FALLBACK_NAME = "imported-project";

  private final FileOperations files;
  private final FileProjectRepository repository;
  private final ProjectLocator locator;
  private final File root;

  @Inject
  FileProjectTransfer(
      FileOperations files,
      FileProjectRepository repository,
      ProjectLocator locator,
      @ProjectsRoot File root) {
    this.files = files;
    this.repository = repository;
    this.locator = locator;
    this.root = root;
  }

  @Override
  public void exportProject(ProjectName name, OutputStream out, boolean includeBuildOutput)
      throws ProjectException {
    File directory = locator.projectDirectory(name);
    try {
      ProjectArchive.zip(directory, out, includeBuildOutput);
    } catch (IOException e) {
      throw new ProjectException(Reason.STORAGE, "cannot export " + name, e);
    }
  }

  @Override
  public Project importProject(InputStream in, String suggestedName) throws ProjectException {
    File directory;
    try {
      files.createDirectories(root);
      directory = claim(baseName(suggestedName));
    } catch (IOException e) {
      throw new ProjectException(Reason.STORAGE, "cannot create the project folder", e);
    }
    try {
      ProjectArchive.unzip(in, directory);
      File metadata = new File(directory, FileProjectRepository.METADATA_PATH);
      if (!metadata.isFile()) {
        ProjectSpec spec =
            new ProjectSpec(
                ProjectName.of(directory.getName()),
                PackageName.of(ProjectInference.packageName(directory)),
                ProjectInference.type(directory));
        files.writeText(metadata, FileProjectRepository.serialize(new Project(spec, System.currentTimeMillis())));
      }
      Optional<Project> project = repository.find(ProjectName.of(directory.getName()));
      if (!project.isPresent()) {
        throw new ProjectException(Reason.INVALID_METADATA, "the imported project cannot be read");
      }
      return project.get();
    } catch (ProjectArchive.InvalidArchiveException e) {
      discard(directory);
      throw new ProjectException(Reason.INVALID_ARCHIVE, e.getMessage(), e);
    } catch (IOException e) {
      discard(directory);
      throw new ProjectException(Reason.STORAGE, "cannot import the archive", e);
    } catch (ProjectException e) {
      discard(directory);
      throw e;
    }
  }

  /** Creates the folder for a new project; {@code mkdir} is atomic, so two imports never share one. */
  private File claim(String base) throws IOException {
    for (int n = 1; n < 1000; n++) {
      String name = n == 1 ? base : base + "-" + n;
      if (name.length() > ProjectName.MAX_LENGTH) {
        name = name.substring(0, ProjectName.MAX_LENGTH - 4) + "-" + n;
      }
      File candidate = new File(root, name);
      if (candidate.mkdir()) {
        return candidate;
      }
    }
    throw new IOException("no free project name for " + base);
  }

  private void discard(File directory) {
    try {
      files.delete(directory);
    } catch (IOException ignored) {
      // Nothing more can be done; the original failure is reported.
    }
  }

  /** A valid project name made from a file name such as {@code My App.zip}. */
  static String baseName(String suggested) {
    String name = suggested == null ? "" : suggested.trim();
    if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".zip")) {
      name = name.substring(0, name.length() - 4);
    }
    StringBuilder clean = new StringBuilder();
    for (int i = 0; i < name.length(); i++) {
      char c = name.charAt(i);
      boolean bad = c < 0x20 || c == 0x7F || "/\\:*?\"<>|".indexOf(c) >= 0;
      clean.append(bad ? '-' : c);
    }
    String result = clean.toString().trim();
    while (result.endsWith(".")) {
      result = result.substring(0, result.length() - 1).trim();
    }
    if (result.length() > ProjectName.MAX_LENGTH - 4) {
      result = result.substring(0, ProjectName.MAX_LENGTH - 4).trim();
    }
    return ProjectName.validate(result).isValid() ? result : FALLBACK_NAME;
  }
}
