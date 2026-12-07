package org.codirex.asm.core.preferences;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class AsmSettingsTest {

  @Test
  public void textSizeZeroMeansNeverChosen() {
    assertEquals(0, AsmSettings.textSize(0));
    assertEquals(0, AsmSettings.textSize(-3));
  }

  @Test
  public void textSizeStaysInsideTheRange() {
    assertEquals(AsmSettings.MIN_TEXT_SIZE, AsmSettings.textSize(3));
    assertEquals(16, AsmSettings.textSize(16));
    assertEquals(AsmSettings.MAX_TEXT_SIZE, AsmSettings.textSize(99));
  }

  @Test
  public void tabWidthOffersTwoFourAndEight() {
    assertEquals(2, AsmSettings.tabWidth("2"));
    assertEquals(4, AsmSettings.tabWidth("4"));
    assertEquals(8, AsmSettings.tabWidth("8"));
    assertEquals(AsmSettings.DEFAULT_TAB_WIDTH, AsmSettings.tabWidth("3"));
    assertEquals(AsmSettings.DEFAULT_TAB_WIDTH, AsmSettings.tabWidth(null));
  }

  @Test
  public void lineSpacingOffersFourValues() {
    assertEquals(1.2f, AsmSettings.lineSpacing("1.2"), 0f);
    assertEquals(1.6f, AsmSettings.lineSpacing("1.6"), 0f);
    assertEquals(1.0f, AsmSettings.lineSpacing("9"), 0f);
    assertEquals(1.0f, AsmSettings.lineSpacing(null), 0f);
  }

  @Test
  public void gradleHeapDefaultsToOneGigabyte() {
    assertEquals(512, AsmSettings.heapMb("512"));
    assertEquals(3072, AsmSettings.heapMb("3072"));
    assertEquals(1024, AsmSettings.heapMb("abc"));
    assertEquals(1024, AsmSettings.heapMb(null));
  }

  @Test
  public void aChoiceOutsideTheOfferedOnesFallsBack() {
    assertEquals("ktlint", AsmSettings.pick("ktlint", "ktfmt", "ktfmt", "ktlint"));
    assertEquals("ktfmt", AsmSettings.pick("spotless", "ktfmt", "ktfmt", "ktlint"));
    assertEquals("ktfmt", AsmSettings.pick(null, "ktfmt", "ktfmt", "ktlint"));
  }
}
