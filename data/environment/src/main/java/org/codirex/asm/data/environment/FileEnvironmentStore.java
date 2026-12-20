package org.codirex.asm.data.environment;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.codirex.asm.domain.environment.EnvironmentException;
import org.codirex.asm.domain.environment.EnvironmentStore;
import org.codirex.asm.domain.environment.EnvironmentVariable;

/**
 * Keeps the variables in a {@code .properties} file in UTF-8. The terminal service reads the same
 * file when a session starts (ADR-0028), so the format is a contract: one {@code NAME=value} per
 * variable, in the format of {@link Properties}.
 */
final class FileEnvironmentStore implements EnvironmentStore {

  /** Moves a file over another; false if it could not. */
  interface Mover {
    boolean move(File from, File to);
  }

  private final File file;
  private final Mover mover;

  FileEnvironmentStore(File file) {
    this(file, File::renameTo);
  }

  FileEnvironmentStore(File file, Mover mover) {
    this.file = file;
    this.mover = mover;
  }

  @Override
  public List<EnvironmentVariable> load() throws IOException {
    List<EnvironmentVariable> result = new ArrayList<>();
    if (!file.isFile()) {
      return result;
    }
    Properties properties = new Properties();
    try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
      properties.load(reader);
    }
    for (String name : properties.stringPropertyNames()) {
      try {
        result.add(new EnvironmentVariable(name, properties.getProperty(name)));
      } catch (EnvironmentException e) {
        // A hand-edited entry that breaks the rules is ignored, like the terminal ignores it.
      }
    }
    return result;
  }

  @Override
  public void save(List<EnvironmentVariable> variables) throws IOException {
    Properties properties = new Properties();
    for (EnvironmentVariable variable : variables) {
      properties.setProperty(variable.name(), variable.value());
    }
    File parent = file.getParentFile();
    if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
      throw new IOException("cannot create " + parent);
    }
    // Write beside the target, then move over it: a crash never leaves half a file.
    File temporary = new File(file.getPath() + ".tmp");
    try {
      try (FileOutputStream out = new FileOutputStream(temporary);
          Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
        properties.store(writer, "Custom environment variables of the terminal");
        writer.flush();
        out.getFD().sync();
      }
      replace(temporary);
    } finally {
      if (temporary.exists() && !temporary.delete()) {
        temporary.deleteOnExit();
      }
    }
  }

  private void replace(File temporary) throws IOException {
    if (mover.move(temporary, file)) {
      return;
    }
    // A rename replaces the target on Linux, so this is a file system that does not, or a real
    // problem. The old file is kept until the new one is in place: deleting it first would leave
    // no file at all if the second move failed too.
    File backup = new File(file.getPath() + ".bak");
    if (file.exists()) {
      if (backup.exists() && !backup.delete()) {
        throw new IOException("cannot clear " + backup);
      }
      if (!mover.move(file, backup)) {
        throw new IOException("cannot replace " + file);
      }
    }
    if (!mover.move(temporary, file)) {
      if (backup.exists() && !mover.move(backup, file)) {
        throw new IOException(
            "cannot move " + temporary + " to " + file + "; the old content is in " + backup);
      }
      throw new IOException("cannot move " + temporary + " to " + file);
    }
    if (backup.exists() && !backup.delete()) {
      backup.deleteOnExit();
    }
  }
}
