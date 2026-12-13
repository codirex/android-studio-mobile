package org.codirex.asm.feature.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public final class TextTidyTest {

  @Test
  public void trimsSpacesAndTabsAtTheEndOfEveryLine() {
    assertEquals("a\n  b\nc", TextTidy.apply("a  \n  b\t \nc ", true, false));
  }

  @Test
  public void keepsLeadingSpacesAndInnerSpaces() {
    assertEquals("  a b\n", TextTidy.apply("  a b  \n", true, false));
  }

  @Test
  public void keepsWindowsLineBreaks() {
    assertEquals("a\r\nb\r\n", TextTidy.apply("a \r\nb\t\r\n", true, false));
  }

  @Test
  public void addsAFinalLineBreakOnlyWhenMissing() {
    assertEquals("a\n", TextTidy.apply("a", false, true));
    assertEquals("a\n", TextTidy.apply("a\n", false, true));
  }

  @Test
  public void doesBothAndLeavesEmptyTextAlone() {
    assertEquals("a\n", TextTidy.apply("a   ", true, true));
    assertEquals("", TextTidy.apply("", true, true));
    assertNull(TextTidy.apply(null, true, true));
  }

  @Test
  public void changesNothingWhenBothAreOff() {
    assertEquals("a  ", TextTidy.apply("a  ", false, false));
  }
}
