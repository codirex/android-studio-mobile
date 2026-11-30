package org.codirex.asm.domain.lsp;

import java.util.Map;
import java.util.Objects;

/**
 * An action the server offers for a place in a document: a quick fix, a source action (organize
 * imports) or a refactoring. It carries its edit, or (when the server sends it lazily) the data
 * needed to ask for it. Immutable.
 */
public final class CodeAction {

  private final String title;
  private final String kind;
  private final boolean preferred;
  private final WorkspaceEdit edit;
  private final Map<?, ?> raw;

  public CodeAction(
      String title, String kind, boolean preferred, WorkspaceEdit edit, Map<?, ?> raw) {
    this.title = Objects.requireNonNull(title, "title");
    this.kind = kind == null ? "" : kind;
    this.preferred = preferred;
    this.edit = edit;
    this.raw = raw;
  }

  public String title() {
    return title;
  }

  /** The LSP kind ("quickfix", "source.organizeImports"...); empty when none. */
  public String kind() {
    return kind;
  }

  public boolean preferred() {
    return preferred;
  }

  /** What it changes; null while it still has to be resolved by the server. */
  public WorkspaceEdit edit() {
    return edit;
  }

  /** The action as the server sent it, to ask for the rest. */
  public Map<?, ?> raw() {
    return raw;
  }

  public boolean needsResolve() {
    return edit == null;
  }
}
