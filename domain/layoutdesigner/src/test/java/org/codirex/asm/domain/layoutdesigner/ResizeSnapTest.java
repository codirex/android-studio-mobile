package org.codirex.asm.domain.layoutdesigner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ResizeSnapTest {

  @Test
  public void theFarEdgeSnapsToTheEdgeOfANeighbour() {
    // The view starts at 20 and is dragged to 175 wide: its end is at 195, near a neighbour's end at 200.
    ResizeSnap.Result r = ResizeSnap.snap(20, 175, new double[] {200, 340}, new double[0], 6);
    assertTrue(r.snapped);
    assertEquals(180, r.size, 1e-9);
    assertEquals(200, r.edge, 1e-9);
  }

  @Test
  public void theSizeSnapsToTheSizeOfANeighbour() {
    ResizeSnap.Result r = ResizeSnap.snap(20, 118, new double[0], new double[] {120, 48}, 6);
    assertTrue(r.snapped);
    assertEquals(120, r.size, 1e-9);
    assertTrue(Double.isNaN(r.edge));
  }

  @Test
  public void nothingFarEnoughSnaps() {
    ResizeSnap.Result r = ResizeSnap.snap(20, 150, new double[] {200}, new double[] {80}, 6);
    assertFalse(r.snapped);
    assertEquals(150, r.size, 1e-9);
  }

  @Test
  public void theNearestCandidateWins() {
    ResizeSnap.Result r = ResizeSnap.snap(0, 100, new double[] {104, 98}, new double[0], 6);
    assertEquals(98, r.size, 1e-9);
  }

  @Test
  public void anEdgeWinsATieWithASize() {
    ResizeSnap.Result r = ResizeSnap.snap(0, 100, new double[] {103}, new double[] {97}, 6);
    assertEquals(103, r.size, 1e-9);
    assertEquals(103, r.edge, 1e-9);
  }

  @Test
  public void aCloserSizeBeatsAnEdge() {
    ResizeSnap.Result r = ResizeSnap.snap(0, 100, new double[] {105}, new double[] {101}, 6);
    assertEquals(101, r.size, 1e-9);
    assertTrue(Double.isNaN(r.edge));
  }

  @Test
  public void anEdgeBehindTheStartNeverSnaps() {
    ResizeSnap.Result r = ResizeSnap.snap(50, 10, new double[] {48}, new double[0], 6);
    assertFalse(r.snapped);
  }
}
