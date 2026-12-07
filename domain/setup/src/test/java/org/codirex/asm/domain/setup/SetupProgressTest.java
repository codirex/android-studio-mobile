package org.codirex.asm.domain.setup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class SetupProgressTest {

  @Test
  public void markersMoveTheStepsAlong() {
    SetupProgress progress = new SetupProgress(3);
    assertTrue(progress.accept("@@ASM|0|start"));
    assertEquals(0, progress.running());
    progress.accept("@@ASM|0|done");
    progress.accept("@@ASM|1|start");
    assertEquals(1, progress.running());
    assertEquals(33, progress.percent());
    assertEquals(SetupProgress.State.WAITING, progress.state(2));
  }

  @Test
  public void aFailureAndTheEnd() {
    SetupProgress progress = new SetupProgress(2);
    progress.accept("@@ASM|0|start");
    progress.accept("@@ASM|0|fail");
    assertTrue(progress.failed());
    assertFalse(progress.finished());
    SetupProgress ok = new SetupProgress(1);
    ok.accept("@@ASM|0|done");
    ok.accept("@@ASM|all|done");
    assertTrue(ok.finished());
  }

  @Test
  public void otherLinesAndBadMarkersAreIgnored() {
    SetupProgress progress = new SetupProgress(1);
    assertFalse(progress.accept("Get:1 http://x"));
    assertFalse(progress.accept("@@ASM|9|start"));
    assertFalse(progress.accept("@@ASM|x|start"));
    assertFalse(progress.accept("@@ASM|0|jump"));
  }
}
