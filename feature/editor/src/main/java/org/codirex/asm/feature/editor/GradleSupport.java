package org.codirex.asm.feature.editor;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.codirex.asm.domain.gradleassist.GradleCompleter;
import org.codirex.asm.domain.gradleassist.GradleLint;
import org.codirex.asm.domain.gradleassist.VersionCatalog;
import org.codirex.asm.domain.lsp.CompletionItem;
import org.codirex.asm.domain.lsp.Diagnostic;

/**
 * Completion and problems for Gradle scripts, without a language server: the scripts are checked
 * and completed by {@code domain:gradleassist} and the version catalog of the project is read from
 * {@code gradle/libs.versions.toml} again only when that file changes.
 */
final class GradleSupport {

  private static File catalogFile;
  private static long catalogModified = -1;
  private static VersionCatalog catalog = VersionCatalog.empty();

  private GradleSupport() {}

  private static synchronized VersionCatalog catalogOf(File projectDirectory) {
    File file = new File(projectDirectory, "gradle/libs.versions.toml");
    long modified = file.isFile() ? file.lastModified() : -1;
    if (!file.equals(catalogFile) || modified != catalogModified) {
      catalogFile = file;
      catalogModified = modified;
      catalog = VersionCatalog.empty();
      if (modified >= 0) {
        try {
          catalog = VersionCatalog.parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } catch (IOException e) {
          // An unreadable catalog only means no libs. proposals.
        }
      }
    }
    return catalog;
  }

  /** The proposals at a position of a Gradle script (line and column count from zero). */
  static List<CompletionItem> complete(File projectDirectory, String path, String text, int line, int column) {
    List<CompletionItem> items = new ArrayList<>();
    int offset = offsetOf(text, line, column);
    GradleCompleter completer =
        new GradleCompleter(catalogOf(projectDirectory), path.endsWith(".kts"));
    for (GradleCompleter.Proposal p : completer.complete(text, offset)) {
      items.add(
          new CompletionItem(
              p.label(),
              p.detail(),
              p.kind(),
              p.insertText(),
              line,
              column - p.replaceLength(),
              line,
              column,
              null,
              p.caret()));
    }
    return items;
  }

  /** The problems of a Gradle script as the editor shows them. */
  static List<Diagnostic> check(String text) {
    List<Diagnostic> out = new ArrayList<>();
    for (GradleLint.Issue issue : GradleLint.check(text)) {
      int severity =
          issue.severity() == GradleLint.Severity.ERROR
              ? Diagnostic.ERROR
              : issue.severity() == GradleLint.Severity.WARNING ? Diagnostic.WARNING : Diagnostic.HINT;
      out.add(new Diagnostic(issue.line(), issue.column(), issue.line(), issue.endColumn(), severity, issue.message()));
    }
    return out;
  }

  private static int offsetOf(String text, int line, int column) {
    int offset = 0;
    for (int l = 0; l < line; l++) {
      int eol = text.indexOf('\n', offset);
      if (eol < 0) {
        return text.length();
      }
      offset = eol + 1;
    }
    return Math.min(text.length(), offset + column);
  }
}
