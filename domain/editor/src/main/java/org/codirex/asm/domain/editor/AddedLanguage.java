package org.codirex.asm.domain.editor;

import java.util.List;
import java.util.Locale;

/** A language that does not ship with the IDE: a TextMate grammar and the extensions it is for. */
public final class AddedLanguage {

  private final String id;
  private final String scope;
  private final List<String> extensions;
  private final String grammar;
  private final String server;

  public AddedLanguage(String id, String scope, List<String> extensions, String grammar) {
    this(id, scope, extensions, grammar, null);
  }

  public AddedLanguage(
      String id, String scope, List<String> extensions, String grammar, String server) {
    this.id = id;
    this.scope = scope;
    this.extensions = extensions;
    this.grammar = grammar;
    this.server = server;
  }

  public String id() {
    return id;
  }

  public String scope() {
    return scope;
  }

  /** The key of the language server ({@code plugin:<plugin id>/<server id>}), or null. */
  public String server() {
    return server;
  }

  /** The grammar in JSON. */
  public String grammar() {
    return grammar;
  }

  /** The first language for the file at {@code path}, or null. Built-in languages come first. */
  public static AddedLanguage forPath(List<AddedLanguage> languages, String path) {
    if (path == null || SourceLanguage.forPath(path) != SourceLanguage.PLAIN) {
      return null;
    }
    String name = path.substring(path.lastIndexOf('/') + 1);
    int dot = name.lastIndexOf('.');
    if (dot <= 0) {
      return null;
    }
    String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
    for (AddedLanguage language : languages) {
      if (language.extensions.contains(extension)) {
        return language;
      }
    }
    return null;
  }
}
