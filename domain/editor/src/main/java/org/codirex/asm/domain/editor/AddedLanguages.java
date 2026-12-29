package org.codirex.asm.domain.editor;

import java.util.List;

/** The languages added to the editor. Reads files, so call it off the main thread. */
public interface AddedLanguages {
  List<AddedLanguage> languages();
}
