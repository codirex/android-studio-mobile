package org.codirex.asm.data.project;

import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.function.LongSupplier;
import javax.inject.Inject;
import javax.inject.Singleton;
import org.codirex.asm.core.fs.FileEntry;
import org.codirex.asm.core.fs.FileOperations;
import org.codirex.asm.domain.project.PackageName;
import org.codirex.asm.domain.project.Project;
import org.codirex.asm.domain.project.ProjectException;
import org.codirex.asm.domain.project.ProjectException.Reason;
import org.codirex.asm.domain.project.ProjectName;
import org.codirex.asm.domain.project.ProjectRepository;
import org.codirex.asm.domain.project.ProjectSpec;
import org.codirex.asm.domain.project.ProjectType;

/**
 * Keeps each project in its own folder under one root, named after the project. A folder is a
 * project only if it holds {@code .asm/project.properties}, which stores the format version, the
 * package name, the type and the creation time. The project name is the folder name, so the two
 * can never disagree.
 *
 * <p>Operations are serialized with a lock: one process owns the projects directory.
 */
@Singleton
final class FileProjectRepository implements ProjectRepository {

  static final String METADATA_PATH = ".asm/project.properties";
  private static final String FORMAT = "1";

  private static final Comparator<Project> NEWEST_FIRST =
      (a, b) -> {
        int byTime = Long.compare(b.createdAt(), a.createdAt());
        return byTime != 0 ? byTime : a.name().value().compareTo(b.name().value());
      };

  private final FileOperations files;
  private final File root;
  private final LongSupplier clock;

  @Inject
  FileProjectRepository(FileOperations files, @ProjectsRoot File root) {
    this(files, root, System::currentTimeMillis);
  }

  FileProjectRepository(FileOperations files, File root, LongSupplier clock) {
    this.files = files;
    this.root = root;
    this.clock = clock;
  }

  @Override
  public synchronized List<Project> list() throws ProjectException {
    if (!root.isDirectory()) {
      return Collections.emptyList();
    }
    List<FileEntry> entries;
    try {
      entries = files.list(root);
    } catch (IOException e) {
      throw storage("cannot list projects", e);
    }
    List<Project> projects = new ArrayList<>();
    for (FileEntry entry : entries) {
      if (!entry.isDirectory()) {
        continue;
      }
      try {
        Project project = read(entry.file());
        if (project != null) {
          projects.add(project);
        }
      } catch (ProjectException | IOException broken) {
        // One broken folder must not hide the other projects.
      }
    }
    Collections.sort(projects, NEWEST_FIRST);
    return projects;
  }

  @Override
  public synchronized Optional<Project> find(ProjectName name) throws ProjectException {
    File dir = directoryOf(name);
    if (!dir.isDirectory()) {
      return Optional.empty();
    }
    try {
      return Optional.ofNullable(read(dir));
    } catch (IOException e) {
      throw storage("cannot read project " + name, e);
    }
  }

  @Override
  public synchronized Project create(ProjectSpec spec) throws ProjectException {
    File dir = directoryOf(spec.name());
    if (dir.exists()) {
      throw new ProjectException(Reason.ALREADY_EXISTS, "already exists: " + spec.name());
    }
    Project project = new Project(spec, clock.getAsLong());
    try {
      files.createDirectories(root);
      files.createDirectories(dir);
      files.writeText(new File(dir, METADATA_PATH), serialize(project));
    } catch (IOException e) {
      try {
        files.delete(dir);
      } catch (IOException ignored) {
        // Nothing more can be done; report the original failure.
      }
      throw storage("cannot create project " + spec.name(), e);
    }
    return project;
  }

  @Override
  public synchronized void delete(ProjectName name) throws ProjectException {
    File dir = directoryOf(name);
    // Only folders that are projects may be deleted, never an arbitrary folder.
    if (!new File(dir, METADATA_PATH).isFile()) {
      throw new ProjectException(Reason.NOT_FOUND, "no such project: " + name);
    }
    try {
      files.delete(dir);
    } catch (IOException e) {
      throw storage("cannot delete project " + name, e);
    }
  }

  private File directoryOf(ProjectName name) throws ProjectException {
    try {
      return files.resolve(root, name.value());
    } catch (IOException e) {
      throw storage("cannot locate project " + name, e);
    }
  }

  static String serialize(Project project) throws IOException {
    Properties properties = new Properties();
    properties.setProperty("format", FORMAT);
    properties.setProperty("package", project.packageName().value());
    properties.setProperty("type", project.type().id());
    properties.setProperty("created", Long.toString(project.createdAt()));
    StringWriter out = new StringWriter();
    properties.store(out, null);
    return out.toString();
  }

  /**
   * Returns the project in {@code dir}. A folder without metadata that has files in it (a
   * repository that was cloned, or copied here) is taken in as a project: the metadata is
   * written from what its Gradle files say. An empty or hidden folder, or one whose name is not
   * a project name, is not a project, and null is returned.
   */
  private Project read(File dir) throws IOException, ProjectException {
    File metadata = new File(dir, METADATA_PATH);
    if (!metadata.isFile()) {
      return adopt(dir, metadata);
    }
    String text = files.readText(metadata);
    try {
      Properties properties = new Properties();
      properties.load(new StringReader(text));
      if (!FORMAT.equals(properties.getProperty("format"))) {
        throw new ProjectException(Reason.INVALID_METADATA, "unsupported format in " + dir.getName());
      }
      ProjectName name = ProjectName.of(dir.getName());
      PackageName packageName = PackageName.of(properties.getProperty("package"));
      ProjectType type = ProjectType.fromId(properties.getProperty("type"));
      long created = Long.parseLong(properties.getProperty("created"));
      return new Project(new ProjectSpec(name, packageName, type), created);
    } catch (IllegalArgumentException e) {
      throw new ProjectException(Reason.INVALID_METADATA, "invalid metadata in " + dir.getName(), e);
    }
  }

  private Project adopt(File dir, File metadata) throws IOException {
    String name = dir.getName();
    String[] entries = dir.list();
    if (name.startsWith(".")
        || !ProjectName.validate(name).isValid()
        || entries == null
        || entries.length == 0) {
      return null;
    }
    ProjectSpec spec =
        new ProjectSpec(
            ProjectName.of(name),
            PackageName.of(ProjectInference.packageName(dir)),
            ProjectInference.type(dir));
    Project project = new Project(spec, clock.getAsLong());
    files.writeText(metadata, serialize(project));
    keepOutOfGit(dir);
    return project;
  }

  /** The metadata folder is the IDE's, not the repository's: a cloned project ignores it. */
  private void keepOutOfGit(File dir) {
    if (!new File(dir, ".git").isDirectory()) {
      return;
    }
    File exclude = new File(dir, ".git/info/exclude");
    try {
      if (!exclude.getParentFile().isDirectory() && !exclude.getParentFile().mkdirs()) {
        return;
      }
      String current = exclude.isFile() ? files.readText(exclude) : "";
      for (String line : current.split("\n")) {
        if (line.trim().equals(".asm/")) {
          return;
        }
      }
      String separator = current.isEmpty() || current.endsWith("\n") ? "" : "\n";
      files.writeText(exclude, current + separator + ".asm/\n");
    } catch (IOException e) {
      // Only the Git screen would list the folder as new; the project itself is fine.
    }
  }

  private static ProjectException storage(String message, IOException cause) {
    return new ProjectException(Reason.STORAGE, message, cause);
  }
}
