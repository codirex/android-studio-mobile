package org.codirex.asm.domain.lsp;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Keeps generated folders out of the changes of git without touching a file that is committed: the
 * line goes to {@code .git/info/exclude}, which only this clone reads.
 */
public final class LocalGitExclude {

  private LocalGitExclude() {}

  /** Adds {@code line} to the exclude file of the repository of {@code project}, if there is one. */
  public static boolean ensure(File project, String line) throws IOException {
    File git = new File(project, ".git");
    if (!git.isDirectory()) {
      return false;
    }
    File info = new File(git, "info");
    if (!info.isDirectory() && !info.mkdirs()) {
      throw new IOException("cannot create " + info);
    }
    File exclude = new File(info, "exclude");
    String text = exclude.isFile() ? new String(Files.readAllBytes(exclude.toPath()), StandardCharsets.UTF_8) : "";
    for (String existing : text.split("\n")) {
      if (existing.trim().equals(line)) {
        return false;
      }
    }
    String added = (text.isEmpty() || text.endsWith("\n") ? "" : "\n") + line + "\n";
    Files.write(
        exclude.toPath(),
        added.getBytes(StandardCharsets.UTF_8),
        java.nio.file.StandardOpenOption.CREATE,
        java.nio.file.StandardOpenOption.APPEND);
    return true;
  }
}
