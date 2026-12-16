package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public final class CloneProgressTest {

  @Test
  public void startingIsConnecting() {
    CloneProgress p = CloneProgress.parse("Cloning into 'android-studio-mobile'...");
    assertEquals(CloneProgress.Step.CONNECTING, p.step());
    assertEquals(-1, p.percent());
  }

  @Test
  public void remoteCountingHasAPercentAndCounts() {
    CloneProgress p = CloneProgress.parse("remote: Counting objects:  63% (13/21)");
    assertEquals(CloneProgress.Step.COUNTING, p.step());
    assertEquals(63, p.percent());
    assertEquals("13 of 21", p.detail());
  }

  @Test
  public void receivingHasSizeAndSpeed() {
    CloneProgress p = CloneProgress.parse("Receiving objects:  63% (13/21), 41.20 MiB | 9.80 MiB/s");
    assertEquals(CloneProgress.Step.RECEIVING, p.step());
    assertEquals(63, p.percent());
    assertEquals("13 of 21 · 41.20 MiB · 9.80 MiB/s", p.detail());
  }

  @Test
  public void aFinishedStepKeepsItsHundredPercent() {
    CloneProgress p = CloneProgress.parse("Resolving deltas: 100% (5/5), done.");
    assertEquals(CloneProgress.Step.RESOLVING, p.step());
    assertEquals(100, p.percent());
  }

  @Test
  public void checkingOutIsUpdatingFiles() {
    CloneProgress p = CloneProgress.parse("Updating files:  50% (10/20)");
    assertEquals(CloneProgress.Step.CHECKING_OUT, p.step());
    assertEquals(50, p.percent());
  }

  @Test
  public void otherLinesAreNotProgress() {
    assertNull(CloneProgress.parse("warning: redirecting to https://x"));
    assertNull(CloneProgress.parse(null));
  }

  @Test
  public void theStepsAreInOrder() {
    assertEquals(0, CloneProgress.Step.CONNECTING.ordinal());
    assertEquals(5, CloneProgress.Step.OPENING.ordinal());
  }
}
