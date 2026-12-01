package org.codirex.asm.feature.editor;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.codirex.asm.domain.javaassist.JarClasspath;
import org.codirex.asm.domain.javaassist.OverrideCompleter;
import org.codirex.asm.domain.lsp.CompletionItem;
import org.codirex.asm.domain.lsp.TextEdit;

/**
 * Override proposals for a Java file (ADR-0039): the compiled classes of the module that the file
 * belongs to are read from the {@code .classpath} of the Gradle sync, and kept until that file
 * changes.
 */
final class OverrideSupport {

  private static final class Entry {
    final long modified;
    final JarClasspath classpath;
    final OverrideCompleter completer;

    Entry(long modified, JarClasspath classpath) {
      this.modified = modified;
      this.classpath = classpath;
      this.completer = new OverrideCompleter(classpath);
    }
  }

  private static final Map<File, Entry> ENTRIES = new HashMap<>();

  private OverrideSupport() {}

  /** The compiled classes of the module of a file, or null before a sync. */
  private static Entry entryOf(File projectDirectory, String path) {
    if (projectDirectory == null || path == null || !path.endsWith(".java")) {
      return null;
    }
    File module = LibraryCache.moduleOf(projectDirectory, path);
    File classpathFile = module == null ? null : new File(module, ".classpath");
    if (classpathFile == null || !classpathFile.isFile()) {
      return null;
    }
    Entry entry = ENTRIES.get(module);
    if (entry == null || entry.modified != classpathFile.lastModified()) {
      if (entry != null) {
        entry.classpath.close();
      }
      try {
        String xml = new String(Files.readAllBytes(classpathFile.toPath()), StandardCharsets.UTF_8);
        entry = new Entry(classpathFile.lastModified(), new JarClasspath(JarClasspath.libsOf(xml)));
      } catch (IOException e) {
        return null;
      }
      ENTRIES.put(module, entry);
    }
    return entry;
  }

  /**
   * Every method the supertypes of a class allow to override; null before a Gradle sync (no
   * {@code .classpath}), so the caller can tell the user to sync.
   */
  static synchronized List<OverrideCompleter.Proposal> listAll(
      File projectDirectory,
      String path,
      String text,
      org.codirex.asm.domain.javaassist.ClassOutline outline) {
    Entry entry = entryOf(projectDirectory, path);
    return entry == null ? null : entry.completer.overridable(text, outline);
  }

  /** The override proposals at a position; empty before a sync or when there is nothing to override. */
  static synchronized List<CompletionItem> complete(
      File projectDirectory, String path, String text, int line, int column) {
    Entry entry = entryOf(projectDirectory, path);
    if (entry == null) {
      return Collections.emptyList();
    }
    List<CompletionItem> items = new ArrayList<>();
    for (OverrideCompleter.Proposal p : entry.completer.complete(text, line, column)) {
      List<TextEdit> edits = null;
      if (p.importLine() >= 0) {
        edits = Collections.singletonList(new TextEdit(p.importLine(), 0, p.importLine(), 0, p.importText()));
      }
      items.add(
          new CompletionItem(
              p.label(), p.detail(), 2, p.text(), p.startLine(), p.startColumn(), line, column, edits, p.caret()));
    }
    return items;
  }

  /**
   * Ours first; the server's own override proposals for the same methods are dropped, since the
   * server may not know the parameter names or the libraries yet.
   */
  static List<CompletionItem> merge(List<CompletionItem> own, List<CompletionItem> fromServer) {
    List<CompletionItem> merged = new ArrayList<>(own);
    if (fromServer == null) {
      return merged;
    }
    for (CompletionItem item : fromServer) {
      if (item.insertText().contains("@Override") && namedLike(own, item.label())) {
        continue;
      }
      merged.add(item);
    }
    return merged;
  }

  private static boolean namedLike(List<CompletionItem> own, String label) {
    int paren = label.indexOf('(');
    String name = paren < 0 ? label : label.substring(0, paren);
    for (CompletionItem o : own) {
      String l = o.label();
      if (l.substring(0, l.indexOf('(')).equals(name)) {
        return true;
      }
    }
    return false;
  }
}
