package org.codirex.asm.domain.lsp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public final class CodeActionTest {

  private static Object json(String text) {
    try {
      return Json.parse(text);
    } catch (JsonException e) {
      throw new AssertionError(e);
    }
  }

  private static final String EDIT =
      "{\"changes\":{\"file:///A.java\":[{\"range\":{\"start\":{\"line\":0,\"character\":0},"
          + "\"end\":{\"line\":0,\"character\":0}},\"newText\":\"import java.util.List;\\n\"}]}}";

  @Test
  public void aCodeActionWithAnEditIsKept() {
    List<CodeAction> actions =
        LanguageSession.actionsOf(
            json(
                "[{\"title\":\"Import 'List'\",\"kind\":\"quickfix\",\"isPreferred\":true,\"edit\":"
                    + EDIT
                    + "}]"));
    assertEquals(1, actions.size());
    assertEquals("Import 'List'", actions.get(0).title());
    assertEquals("quickfix", actions.get(0).kind());
    assertTrue(actions.get(0).preferred());
    assertFalse(actions.get(0).needsResolve());
  }

  @Test
  public void applyWorkspaceEditCommandsGiveTheirEdit() {
    List<CodeAction> actions =
        LanguageSession.actionsOf(
            json(
                "[{\"title\":\"Organize imports\",\"command\":{\"title\":\"x\",\"command\":"
                    + "\"java.apply.workspaceEdit\",\"arguments\":["
                    + EDIT
                    + "]}}]"));
    assertEquals(1, actions.size());
    assertNotNull(actions.get(0).edit());
  }

  @Test
  public void aBareCommandWithAWorkspaceEditWorks() {
    List<CodeAction> actions =
        LanguageSession.actionsOf(
            json(
                "[{\"title\":\"Fix\",\"command\":\"java.apply.workspaceEdit\",\"arguments\":["
                    + EDIT
                    + "]}]"));
    assertEquals(1, actions.size());
  }

  @Test
  public void lazyActionsKeepWhatIsNeededToResolveThem() {
    List<CodeAction> actions =
        LanguageSession.actionsOf(json("[{\"title\":\"Add method\",\"kind\":\"quickfix\",\"data\":{\"id\":3}}]"));
    assertEquals(1, actions.size());
    assertTrue(actions.get(0).needsResolve());
    assertNotNull(actions.get(0).raw());
  }

  @Test
  public void actionsThatNeedOtherCommandsAreLeftOut() {
    List<CodeAction> actions =
        LanguageSession.actionsOf(
            json(
                "[{\"title\":\"Do it\",\"command\":{\"title\":\"x\",\"command\":\"java.action.foo\"}},"
                    + "{\"title\":\"\"},null]"));
    assertTrue(actions.isEmpty());
    assertTrue(LanguageSession.actionsOf(null).isEmpty());
  }

  @Test
  public void diagnosticsKeepTheirJsonAndSayWhatTheyTouch() {
    List<Diagnostic> found =
        LanguageSession.diagnosticsOf(
            json(
                "[{\"range\":{\"start\":{\"line\":2,\"character\":4},\"end\":{\"line\":2,\"character\":9}},"
                    + "\"severity\":1,\"message\":\"x\",\"code\":\"16777218\",\"data\":{\"a\":1}}]"));
    assertEquals(1, found.size());
    assertEquals("16777218", found.get(0).raw().get("code"));
    assertTrue(found.get(0).overlaps(2, 6, 2, 6));
    assertTrue(found.get(0).overlaps(2, 9, 2, 12));
    assertFalse(found.get(0).overlaps(2, 10, 2, 12));
    assertFalse(found.get(0).overlaps(0, 0, 1, 80));
    assertNull(new Diagnostic(0, 0, 0, 1, 1, "m").raw());
  }
}
