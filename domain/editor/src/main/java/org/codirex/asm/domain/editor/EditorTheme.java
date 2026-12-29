package org.codirex.asm.domain.editor;

/** A colour scheme of the editor that does not ship with the IDE: a TextMate theme in JSON. */
public final class EditorTheme {

  private final String id;
  private final String name;
  private final boolean dark;
  private final String json;

  public EditorTheme(String id, String name, boolean dark, String json) {
    this.id = id;
    this.name = name;
    this.dark = dark;
    this.json = json;
  }

  /** Stable across restarts and updates; this is what the settings store. */
  public String id() {
    return id;
  }

  public String name() {
    return name;
  }

  public boolean dark() {
    return dark;
  }

  public String json() {
    return json;
  }
}
