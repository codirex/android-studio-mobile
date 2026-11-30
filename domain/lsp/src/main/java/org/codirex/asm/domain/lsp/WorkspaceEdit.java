package org.codirex.asm.domain.lsp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * What a rename (or any refactoring) asks for: text edits per document, and files that change
 * their name. Edits of a document come last position first. Immutable once built.
 */
public final class WorkspaceEdit {

  /** A file that is moved to a new name. */
  public static final class FileRename {
    private final String oldUri;
    private final String newUri;

    public FileRename(String oldUri, String newUri) {
      this.oldUri = Objects.requireNonNull(oldUri, "oldUri");
      this.newUri = Objects.requireNonNull(newUri, "newUri");
    }

    public String oldUri() {
      return oldUri;
    }

    public String newUri() {
      return newUri;
    }

    @Override
    public boolean equals(Object other) {
      return other instanceof FileRename
          && oldUri.equals(((FileRename) other).oldUri)
          && newUri.equals(((FileRename) other).newUri);
    }

    @Override
    public int hashCode() {
      return 31 * oldUri.hashCode() + newUri.hashCode();
    }
  }

  private final Map<String, List<TextEdit>> changes;
  private final List<FileRename> renames;

  WorkspaceEdit(Map<String, List<TextEdit>> changes, List<FileRename> renames) {
    this.changes = Collections.unmodifiableMap(new LinkedHashMap<>(changes));
    this.renames = Collections.unmodifiableList(new ArrayList<>(renames));
  }

  public static WorkspaceEdit empty() {
    return new WorkspaceEdit(
        new LinkedHashMap<String, List<TextEdit>>(), new ArrayList<FileRename>());
  }

  /** The edits of each document, by its URI. */
  public Map<String, List<TextEdit>> changes() {
    return changes;
  }

  /** The files to move, in the order the server gave them. */
  public List<FileRename> renames() {
    return renames;
  }

  public boolean isEmpty() {
    return changes.isEmpty() && renames.isEmpty();
  }
}
