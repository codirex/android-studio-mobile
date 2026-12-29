package org.codirex.asm.domain.editor;

import java.util.List;

/** The editor themes added to the built-in ones. Reads the disk: call it from a background job. */
public interface AddedEditorThemes {

  List<EditorTheme> themes();
}
