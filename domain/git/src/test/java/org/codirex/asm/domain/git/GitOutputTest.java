package org.codirex.asm.domain.git;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class GitOutputTest {

  @Test
  public void splitsTheExitMarker() {
    GitOutput out = GitOutput.of("hello\n@@ASM|exit|0\n");
    assertEquals("hello", out.text());
    assertTrue(out.ok());
  }

  @Test
  public void keepsTheFailureCode() {
    GitOutput out = GitOutput.of("fatal: nope\n@@ASM|exit|128\n");
    assertEquals(128, out.exitCode());
    assertFalse(out.ok());
    assertEquals("fatal: nope", out.text());
  }

  @Test
  public void aCutOffRunHasNoCode() {
    assertEquals(-1, GitOutput.of("partial").exitCode());
    assertEquals(-1, GitOutput.of(null).exitCode());
  }
}
