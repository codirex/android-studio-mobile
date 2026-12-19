package org.codirex.asm.domain.layoutdesigner;

/**
 * Snaps the size a view is dragged to onto the views around it: its far edge lands on the edge of a
 * neighbour, or its size becomes the size of one.
 */
public final class ResizeSnap {

  /** The size to use, and the edge it snapped to (NaN when it matched a size or did not snap). */
  public static final class Result {
    public final double size;
    public final boolean snapped;
    public final double edge;

    Result(double size, boolean snapped, double edge) {
      this.size = size;
      this.snapped = snapped;
      this.edge = edge;
    }
  }

  private ResizeSnap() {}

  /**
   * @param origin where the view starts on this axis
   * @param size the size dragged to
   * @param edges edges of other views on this axis (where a neighbour starts or ends)
   * @param sizes sizes of other views on this axis
   * @param tolerance how far from a candidate the size may be and still snap
   */
  public static Result snap(double origin, double size, double[] edges, double[] sizes, double tolerance) {
    double best = tolerance;
    double chosen = size;
    double chosenEdge = Double.NaN;
    boolean snapped = false;
    double far = origin + size;
    if (edges != null) {
      for (double edge : edges) {
        double distance = Math.abs(far - edge);
        if (!Double.isNaN(edge) && edge > origin && distance <= best && (!snapped || distance < best)) {
          best = distance;
          chosen = edge - origin;
          chosenEdge = edge;
          snapped = true;
        }
      }
    }
    if (sizes != null) {
      for (double candidate : sizes) {
        double distance = Math.abs(size - candidate);
        // A size only wins over an edge when it is strictly closer.
        if (!Double.isNaN(candidate) && candidate > 0 && distance <= best && (!snapped || distance < best)) {
          best = distance;
          chosen = candidate;
          chosenEdge = Double.NaN;
          snapped = true;
        }
      }
    }
    return new Result(chosen, snapped, chosenEdge);
  }
}
