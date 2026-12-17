package org.codirex.asm.domain.layoutdesigner;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ConstraintsTest {

  private static final String CONSTRAINT =
      "<androidx.constraintlayout.widget.ConstraintLayout\n"
          + "    xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
          + "    android:layout_width=\"match_parent\"\n"
          + "    android:layout_height=\"match_parent\">\n"
          + "\n"
          + "    <Button\n"
          + "        android:id=\"@+id/first\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\" />\n"
          + "</androidx.constraintlayout.widget.ConstraintLayout>\n";

  private static final String MIXED =
      "<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
          + "    xmlns:app=\"http://schemas.android.com/apk/res-auto\"\n"
          + "    android:layout_width=\"match_parent\"\n"
          + "    android:layout_height=\"match_parent\">\n"
          + "\n"
          + "    <androidx.constraintlayout.widget.ConstraintLayout\n"
          + "        android:layout_width=\"match_parent\"\n"
          + "        android:layout_height=\"200dp\">\n"
          + "\n"
          + "        <Button\n"
          + "            android:id=\"@+id/pinned\"\n"
          + "            android:layout_width=\"wrap_content\"\n"
          + "            android:layout_height=\"wrap_content\"\n"
          + "            android:layout_marginTop=\"12dp\"\n"
          + "            app:layout_constraintBottom_toBottomOf=\"parent\"\n"
          + "            app:layout_constraintEnd_toEndOf=\"parent\" />\n"
          + "    </androidx.constraintlayout.widget.ConstraintLayout>\n"
          + "\n"
          + "    <FrameLayout\n"
          + "        android:layout_width=\"match_parent\"\n"
          + "        android:layout_height=\"wrap_content\" />\n"
          + "</LinearLayout>\n";

  private static WidgetCatalog.Widget widget(String label) {
    for (WidgetCatalog.Widget w : WidgetCatalog.all()) {
      if (w.label().equals(label)) {
        return w;
      }
    }
    throw new AssertionError(label);
  }

  private static LayoutNode child(String text, int... path) {
    LayoutNode root = LayoutParser.parse(text);
    assertNotNull(text, root);
    LayoutNode node = LayoutParser.find(root, path);
    assertNotNull(node);
    return node;
  }

  @Test
  public void dropInTheTopLeftTiesToStartAndTop() {
    String text = Constraints.add(CONSTRAINT, new int[0], 1, widget("TextView"), new double[] {30, 20, 400, 800});
    LayoutNode added = child(text, 1);
    assertEquals("parent", added.attr("app:layout_constraintStart_toStartOf"));
    assertEquals("30dp", added.attr("android:layout_marginStart"));
    assertEquals("parent", added.attr("app:layout_constraintTop_toTopOf"));
    assertEquals("20dp", added.attr("android:layout_marginTop"));
    assertNull(added.attr("app:layout_constraintEnd_toEndOf"));
    assertNull(added.attr("app:layout_constraintBottom_toBottomOf"));
  }

  @Test
  public void dropInTheBottomRightTiesToEndAndBottomWithTheDistanceToTheEdges() {
    String text = Constraints.add(CONSTRAINT, new int[0], 1, widget("TextView"), new double[] {350, 700, 400, 800});
    LayoutNode added = child(text, 1);
    assertEquals("parent", added.attr("app:layout_constraintEnd_toEndOf"));
    assertEquals("50dp", added.attr("android:layout_marginEnd"));
    assertEquals("parent", added.attr("app:layout_constraintBottom_toBottomOf"));
    assertEquals("100dp", added.attr("android:layout_marginBottom"));
  }

  @Test
  public void declaresTheAppNamespaceOnTheRootOnlyOnce() {
    String once = Constraints.add(CONSTRAINT, new int[0], 1, widget("TextView"), new double[] {1, 1, 10, 10});
    assertEquals("http://schemas.android.com/apk/res-auto", child(once).attr("xmlns:app"));
    String twice = Constraints.add(once, new int[0], 2, widget("Button"), new double[] {1, 1, 10, 10});
    assertEquals(1, twice.split("xmlns:app", -1).length - 1);
  }

  @Test
  public void withoutAPointTheViewGoesToTheTopLeftCorner() {
    LayoutNode added = child(Constraints.add(CONSTRAINT, new int[0], 0, widget("Button"), null), 0);
    assertEquals("0dp", added.attr("android:layout_marginStart"));
    assertEquals("0dp", added.attr("android:layout_marginTop"));
  }

  @Test
  public void otherLayoutsGetNoConstraints() {
    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), new double[] {5, 5, 100, 100});
    LayoutNode added = child(text, 1, 0);
    assertNull(added.attr("app:layout_constraintStart_toStartOf"));
    assertNull(added.attr("android:layout_marginStart"));
  }

  @Test
  public void movingInsideAConstraintLayoutReplacesTheOldConstraints() {
    String text = Constraints.move(MIXED, new int[] {0, 0}, new int[] {0}, 1, new double[] {10, 15, 300, 200});
    LayoutNode moved = child(text, 0, 0);
    assertEquals("pinned", moved.id());
    assertEquals("parent", moved.attr("app:layout_constraintStart_toStartOf"));
    assertEquals("10dp", moved.attr("android:layout_marginStart"));
    assertEquals("parent", moved.attr("app:layout_constraintTop_toTopOf"));
    assertEquals("15dp", moved.attr("android:layout_marginTop"));
    assertNull(moved.attr("app:layout_constraintBottom_toBottomOf"));
    assertNull(moved.attr("app:layout_constraintEnd_toEndOf"));
  }

  @Test
  public void leavingAConstraintLayoutDropsItsConstraints() {
    String text = Constraints.move(MIXED, new int[] {0, 0}, new int[] {1}, 0, null);
    LayoutNode moved = child(text, 1, 0);
    assertEquals("pinned", moved.id());
    assertNull(moved.attr("app:layout_constraintBottom_toBottomOf"));
    assertNull(moved.attr("app:layout_constraintEnd_toEndOf"));
    assertNull(moved.attr("android:layout_marginTop"));
  }

  @Test
  public void movedPathFollowsTheViewWhereverItLands() {
    // Down inside the same parent: the index counts the view itself, as the canvas gives it.
    String text =
        "<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\">\n"
            + "    <View android:id=\"@+id/a\" />\n"
            + "    <View android:id=\"@+id/b\" />\n"
            + "    <View android:id=\"@+id/c\" />\n"
            + "</LinearLayout>\n";
    assertArrayEquals(new int[] {2}, LayoutEditor.movedPath(text, new int[] {0}, new int[0], 3));
    assertArrayEquals(new int[] {0}, LayoutEditor.movedPath(text, new int[] {2}, new int[0], 0));
    assertNull(LayoutEditor.movedPath(text, new int[] {0}, new int[] {0}, 0));
    String moved = LayoutEditor.move(text, new int[] {0}, new int[0], 3);
    assertEquals("a", child(moved, 2).id());
  }

  @Test
  public void clearKeepsOtherAttributes() {
    String text = Constraints.clear(MIXED, new int[] {0, 0});
    LayoutNode node = child(text, 0, 0);
    assertEquals("pinned", node.id());
    assertEquals("wrap_content", node.attr("android:layout_width"));
    assertFalse(node.attributes().toString().contains("layout_constraint"));
    assertTrue(text.contains("xmlns:app"));
  }
}
