package org.codirex.asm.feature.filetree;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.HorizontalScrollView;

/**
 * A horizontal scroller that lives inside the navigation drawer. It keeps the touch only while it can
 * still scroll the way the finger is going; at either end the gesture goes back to the drawer, so
 * swiping the tree closed keeps working.
 */
public final class TreeScrollView extends HorizontalScrollView {

  private float lastX;

  public TreeScrollView(Context context) {
    super(context);
  }

  public TreeScrollView(Context context, AttributeSet attrs) {
    super(context, attrs);
  }

  public TreeScrollView(Context context, AttributeSet attrs, int defStyleAttr) {
    super(context, attrs, defStyleAttr);
  }

  @Override
  public boolean dispatchTouchEvent(MotionEvent e) {
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        lastX = e.getX();
        // Nothing to scroll: leave the whole gesture to the drawer.
        getParent()
            .requestDisallowInterceptTouchEvent(
                canScrollHorizontally(1) || canScrollHorizontally(-1));
        break;
      case MotionEvent.ACTION_MOVE:
        float dx = e.getX() - lastX;
        lastX = e.getX();
        if (dx != 0) {
          // A finger moving left scrolls the content right (direction 1), and the other way round.
          boolean canScroll = canScrollHorizontally(dx < 0 ? 1 : -1);
          getParent().requestDisallowInterceptTouchEvent(canScroll);
        }
        break;
      default:
        break;
    }
    return super.dispatchTouchEvent(e);
  }
}
