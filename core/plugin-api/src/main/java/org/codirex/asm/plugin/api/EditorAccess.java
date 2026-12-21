package org.codirex.asm.plugin.api;

/** The file that is open in the editor. Reading needs {@code editor.read}, changing {@code editor.write}. */
public interface EditorAccess {

  /** The path of the shown file relative to the project, or null if none is open. */
  String currentPath();

  /** The text of the shown file as it is now (including what is not saved), or null. */
  String currentText();

  /** Replaces the whole text of the shown file. The person can undo it. */
  void replaceCurrentText(String text);

  /** Opens a file of the project in the editor. */
  void open(String relativePath);
}
