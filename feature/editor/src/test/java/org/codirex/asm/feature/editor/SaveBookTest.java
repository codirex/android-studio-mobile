package org.codirex.asm.feature.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import org.junit.Test;

public class SaveBookTest {

  private final SaveBook book = new SaveBook();

  @Test
  public void aSecondRequestWaitsBehindTheRunningSaveAndTheNewestTextWins() {
    int first = book.request("a.txt", "one");
    assertEquals(0, first);
    assertEquals(SaveBook.NOT_NOW, book.request("a.txt", "two"));
    assertEquals(SaveBook.NOT_NOW, book.request("a.txt", "three"));
    assertEquals("three", book.finish("a.txt", first));
    // Nothing waits any more, and the next request starts at once.
    assertEquals(0, book.request("a.txt", "four"));
  }

  @Test
  public void documentsDoNotWaitForEachOther() {
    assertEquals(0, book.request("a.txt", "x"));
    assertEquals(0, book.request("b.txt", "y"));
  }

  @Test
  public void invalidatingMakesARunningSaveStaleAndDropsTheWaitingText() {
    int started = book.request("a.txt", "old");
    book.request("a.txt", "newer");
    book.invalidate("a.txt");
    assertFalse(book.isCurrent("a.txt", started));
    assertNull(book.finish("a.txt", started));
    // The path is free for a new save, with a new generation.
    int again = book.request("a.txt", "fresh");
    assertEquals(1, again);
    assertTrue(book.isCurrent("a.txt", again));
  }

  @Test
  public void aStaleSaveThatEndsLateDoesNotFreeTheSaveOfTheNewDocument() {
    int old = book.request("a.txt", "old");
    book.invalidate("a.txt");
    int fresh = book.request("a.txt", "fresh");
    assertEquals(SaveBook.NOT_NOW, book.request("a.txt", "fresher"));
    // The old write ends now: it must not take the slot of the running one.
    assertNull(book.finish("a.txt", old));
    assertEquals(SaveBook.NOT_NOW, book.request("a.txt", "freshest"));
    assertEquals("freshest", book.finish("a.txt", fresh));
  }

  @Test
  public void invalidateUnderReachesEverythingInsideAFolder() {
    int inside = book.request("src/a.txt", "x");
    book.request("src/a.txt", "y");
    int other = book.request("srcs/b.txt", "z");
    book.invalidateUnder("src", Arrays.asList("src/deep/c.txt", "docs/d.txt"));
    assertFalse(book.isCurrent("src/a.txt", inside));
    assertFalse(book.isCurrent("src/deep/c.txt", 0));
    assertTrue("a sibling that only shares the prefix is not inside", book.isCurrent("srcs/b.txt", other));
    assertTrue(book.isCurrent("docs/d.txt", 0));
    assertNull(book.finish("src/a.txt", inside));
  }

  @Test
  public void takeWaitingUnderHandsOverTheTextsOfARenamedFolder() {
    book.request("src/a.txt", "running");
    book.request("src/a.txt", "waiting a");
    book.request("src/b.txt", "running");
    book.request("src/b.txt", "waiting b");
    book.request("other.txt", "running");
    book.request("other.txt", "waiting other");
    Map<String, String> taken = book.takeWaitingUnder("src");
    assertEquals(2, taken.size());
    assertEquals("waiting a", taken.get("src/a.txt"));
    assertEquals("waiting b", taken.get("src/b.txt"));
    assertEquals("waiting other", book.finish("other.txt", 0));
  }

  @Test
  public void aRenameKeepsTheNewestTextInsteadOfLettingAStaleOneOverwriteIt() {
    // The bug: a text waited for a.txt; the file was renamed to b.txt; the old text then
    // came back from under the new name after a newer save and overwrote it.
    int running = book.request("a.txt", "v1");
    book.request("a.txt", "v2");
    Map<String, String> carried = book.takeWaitingUnder("a.txt");
    book.invalidateUnder("a.txt", Collections.<String>emptyList());
    book.invalidate("b.txt");
    // v2 starts again under the new name; the stale write of v1 ends without effect.
    int moved = book.request("b.txt", carried.get("a.txt"));
    assertNull(book.finish("a.txt", running));
    assertEquals(SaveBook.NOT_NOW, book.request("b.txt", "v3"));
    assertEquals("v3", book.finish("b.txt", moved));
    assertNull(book.finish("b.txt", moved));
  }

  @Test
  public void aSaveOfTheSameDocumentThatEndsLateIsCurrentUntilSomethingChangesIt() {
    int generation = book.request("a.txt", "x");
    assertTrue(book.isCurrent("a.txt", generation));
    assertNull(book.finish("a.txt", generation));
    assertTrue(book.isCurrent("a.txt", generation));
  }
}
