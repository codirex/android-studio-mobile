package org.codirex.asm.domain.lsp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import org.junit.Test;

public final class RenameTest {

  private static Object json(String text) {
    try {
      return Json.parse(text);
    } catch (JsonException e) {
      throw new AssertionError(e);
    }
  }

  private static TextEdit edit(int l1, int c1, int l2, int c2, String text) {
    return new TextEdit(l1, c1, l2, c2, text);
  }

  @Test
  public void changesByUriAreRead() {
    WorkspaceEdit edit =
        LanguageSession.workspaceEditOf(
            json("{\"changes\":{\"file:///A.java\":[{\"range\":{\"start\":{\"line\":1,\"character\":2},\"end\":{\"line\":1,\"character\":5}},\"newText\":\"x\"}]}}"));
    assertEquals(1, edit.changes().get("file:///A.java").size());
    assertTrue(edit.renames().isEmpty());
  }

  @Test
  public void documentChangesGiveEditsAndFileRenames() {
    WorkspaceEdit edit =
        LanguageSession.workspaceEditOf(
            json("{\"documentChanges\":["
                + "{\"textDocument\":{\"uri\":\"file:///A.java\",\"version\":null},\"edits\":["
                + "{\"range\":{\"start\":{\"line\":0,\"character\":0},\"end\":{\"line\":0,\"character\":1}},\"newText\":\"B\"}]},"
                + "{\"kind\":\"rename\",\"oldUri\":\"file:///A.java\",\"newUri\":\"file:///B.java\"},"
                + "{\"kind\":\"delete\",\"uri\":\"file:///C.java\"}]}"));
    assertEquals(1, edit.changes().get("file:///A.java").size());
    assertEquals(
        Arrays.asList(new WorkspaceEdit.FileRename("file:///A.java", "file:///B.java")),
        edit.renames());
  }

  @Test
  public void nothingIsAnEmptyEdit() {
    assertTrue(LanguageSession.workspaceEditOf(null).isEmpty());
    assertTrue(LanguageSession.workspaceEditOf(json("{}")).isEmpty());
  }

  @Test
  public void editsApplyToATextInAnyOrder() {
    String text = "class Foo {\n  Foo foo;\n}\n";
    String result =
        TextEdits.apply(
            text,
            Arrays.asList(
                edit(0, 6, 0, 9, "Bar"), edit(1, 2, 1, 5, "Bar"), edit(1, 6, 1, 9, "bar")));
    assertEquals("class Bar {\n  Bar bar;\n}\n", result);
  }

  @Test
  public void editsPastTheEndAreClamped() {
    assertEquals("ab", TextEdits.apply("a", Arrays.asList(edit(0, 1, 5, 9, "b"))));
    assertEquals("x\n", TextEdits.apply("\n", Arrays.asList(edit(0, 0, 0, 0, "x"))));
  }

  @Test
  public void multiLineEditsReplaceTheWholeRange() {
    assertEquals("a-f", TextEdits.apply("abc\ndef", Arrays.asList(edit(0, 1, 1, 2, "-"))));
  }
}
