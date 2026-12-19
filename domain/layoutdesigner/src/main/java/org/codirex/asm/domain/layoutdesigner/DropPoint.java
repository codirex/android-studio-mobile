package org.codirex.asm.domain.layoutdesigner;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Where a view is dropped inside a container, in dp from the top-left corner of that container,
 * with the size of the container and the boxes of the views already in it. It is what decides how
 * a view in a {@code ConstraintLayout} or a {@code RelativeLayout} is tied: to the edges of the
 * parent, or to the edge of a neighbour when the drop is close to one.
 */
public final class DropPoint {

  /** A view that is already in the container, by its id. */
  public static final class Sibling {
    public final String id;
    public final double left;
    public final double top;
    public final double right;
    public final double bottom;
    /** A guideline: a line, not a box; the edges along the other axis are NaN. */
    final boolean guideline;

    Sibling(String id, double left, double top, double right, double bottom) {
      this(id, left, top, right, bottom, false);
    }

    Sibling(String id, double left, double top, double right, double bottom, boolean guideline) {
      this.id = id;
      this.left = left;
      this.top = top;
      this.right = right;
      this.bottom = bottom;
      this.guideline = guideline;
    }
  }

  public final double x;
  public final double y;
  public final double width;
  public final double height;
  private final List<Sibling> siblings = new ArrayList<>();

  public DropPoint(double x, double y, double width, double height) {
    this.x = x;
    this.y = y;
    this.width = width;
    this.height = height;
  }

  /** Adds a neighbour; one without an id cannot be pointed at and is left out. */
  public DropPoint sibling(String id, double left, double top, double right, double bottom) {
    if (id != null && !id.isEmpty()) {
      siblings.add(new Sibling(id, left, top, right, bottom));
    }
    return this;
  }

  public List<Sibling> siblings() {
    return Collections.unmodifiableList(siblings);
  }
}
