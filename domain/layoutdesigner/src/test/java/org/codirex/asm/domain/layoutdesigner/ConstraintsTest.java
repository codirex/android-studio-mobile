package org.codirex.asm.domain.layoutdesigner;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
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

  /** A title, and a button tied below it, and a note tied to the button. */
  private static final String CHAIN =
      "<androidx.constraintlayout.widget.ConstraintLayout\n"
          + "    xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
          + "    xmlns:app=\"http://schemas.android.com/apk/res-auto\"\n"
          + "    android:layout_width=\"match_parent\"\n"
          + "    android:layout_height=\"match_parent\">\n"
          + "\n"
          + "    <TextView\n"
          + "        android:id=\"@+id/title\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\"\n"
          + "        app:layout_constraintStart_toStartOf=\"parent\"\n"
          + "        app:layout_constraintTop_toTopOf=\"parent\" />\n"
          + "\n"
          + "    <Button\n"
          + "        android:id=\"@+id/action\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\"\n"
          + "        app:layout_constraintStart_toStartOf=\"@id/title\"\n"
          + "        app:layout_constraintTop_toBottomOf=\"@id/title\" />\n"
          + "\n"
          + "    <TextView\n"
          + "        android:id=\"@+id/note\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\"\n"
          + "        app:layout_constraintTop_toBottomOf=\"@id/action\" />\n"
          + "</androidx.constraintlayout.widget.ConstraintLayout>\n";

  private static final String RELATIVE =
      "<RelativeLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
          + "    android:layout_width=\"match_parent\"\n"
          + "    android:layout_height=\"match_parent\">\n"
          + "\n"
          + "    <TextView\n"
          + "        android:id=\"@+id/title\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\" />\n"
          + "</RelativeLayout>\n";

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

  private static DropPoint at(double x, double y, double width, double height) {
    return new DropPoint(x, y, width, height);
  }

  // ---------------------------------------------------------------- the parent's edges

  @Test
  public void dropInTheTopLeftTiesToStartAndTop() {
    String text = Constraints.add(CONSTRAINT, new int[0], 1, widget("TextView"), at(30, 20, 400, 800));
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
    String text = Constraints.add(CONSTRAINT, new int[0], 1, widget("TextView"), at(350, 700, 400, 800));
    LayoutNode added = child(text, 1);
    assertEquals("parent", added.attr("app:layout_constraintEnd_toEndOf"));
    assertEquals("50dp", added.attr("android:layout_marginEnd"));
    assertEquals("parent", added.attr("app:layout_constraintBottom_toBottomOf"));
    assertEquals("100dp", added.attr("android:layout_marginBottom"));
  }

  @Test
  public void declaresTheAppNamespaceOnTheRootOnlyOnce() {
    String once = Constraints.add(CONSTRAINT, new int[0], 1, widget("TextView"), at(1, 1, 10, 10));
    assertEquals("http://schemas.android.com/apk/res-auto", child(once).attr("xmlns:app"));
    String twice = Constraints.add(once, new int[0], 2, widget("Button"), at(1, 1, 10, 10));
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
    String text = Constraints.add(MIXED, new int[0], 2, widget("TextView"), at(5, 5, 100, 100));
    LayoutNode added = child(text, 2);
    assertNull(added.attr("app:layout_constraintStart_toStartOf"));
    assertNull(added.attr("android:layout_marginStart"));
    assertNull(added.attr("android:layout_gravity"));
  }

  // ---------------------------------------------------------------- FrameLayout gravity

  @Test
  public void aDropInTheTopStartCornerOfAFrameKeepsTheDefaultGravity() {
    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(20, 30, 300, 300));
    LayoutNode added = child(text, 1, 0);
    assertNull(added.attr("android:layout_gravity"));
    assertEquals("20dp", added.attr("android:layout_marginStart"));
    assertEquals("30dp", added.attr("android:layout_marginTop"));
  }

  @Test
  public void aDropInTheMiddleOfAFrameCentresTheView() {
    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(150, 150, 300, 300));
    LayoutNode added = child(text, 1, 0);
    assertEquals("center", added.attr("android:layout_gravity"));
    assertNull(added.attr("android:layout_marginStart"));
    assertNull(added.attr("android:layout_marginTop"));
  }

  @Test
  public void aDropAtTheBottomEndOfAFrameGravitatesThere() {
    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(280, 290, 300, 300));
    assertEquals("bottom|end", child(text, 1, 0).attr("android:layout_gravity"));
  }

  @Test
  public void aDropAtTheTopMiddleOfAFrameCentresItHorizontally() {
    String text = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(150, 10, 300, 300));
    LayoutNode added = child(text, 1, 0);
    assertEquals("top|center_horizontal", added.attr("android:layout_gravity"));
    assertEquals("10dp", added.attr("android:layout_marginTop"));
  }

  @Test
  public void movingAViewWithinAFrameReplacesItsGravityAndMargins() {
    String first = Constraints.add(MIXED, new int[] {1}, 0, widget("TextView"), at(280, 290, 300, 300));
    String moved = Constraints.move(first, new int[] {1, 0}, new int[] {1}, 0, at(20, 30, 300, 300));
    LayoutNode node = child(moved, 1, 0);
    assertNull(node.attr("android:layout_gravity"));
    assertEquals("20dp", node.attr("android:layout_marginStart"));
  }

  @Test
  public void aViewMovedFromAConstraintLayoutIntoAFrameLosesItsTies() {
    String moved = Constraints.move(MIXED, new int[] {0, 0}, new int[] {1}, 0, at(150, 150, 300, 300));
    LayoutNode node = child(moved, 1, 0);
    assertNull(node.attr("app:layout_constraintEnd_toEndOf"));
    assertNull(node.attr("android:layout_marginTop"));
    assertEquals("center", node.attr("android:layout_gravity"));
  }

  // ---------------------------------------------------------------- guidelines

  private static final String GUIDED =
      "<androidx.constraintlayout.widget.ConstraintLayout\n"
          + "    xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
          + "    xmlns:app=\"http://schemas.android.com/apk/res-auto\"\n"
          + "    android:layout_width=\"match_parent\"\n"
          + "    android:layout_height=\"match_parent\">\n"
          + "\n"
          + "    <androidx.constraintlayout.widget.Guideline\n"
          + "        android:id=\"@+id/guide\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\"\n"
          + "        android:orientation=\"vertical\"\n"
          + "        app:layout_constraintGuide_percent=\"0.5\" />\n"
          + "</androidx.constraintlayout.widget.ConstraintLayout>\n";

  @Test
  public void aDropNextToAGuidelineLinesUpWithIt() {
    // The container is 400dp wide, so the guideline is at 200dp.
    DropPoint point = at(206, 50, 400, 800).sibling("guide", 0, 0, 1, 1);
    LayoutNode added = child(Constraints.add(GUIDED, new int[0], 1, widget("TextView"), point), 1);
    assertEquals("@id/guide", added.attr("app:layout_constraintStart_toStartOf"));
    assertNull(added.attr("android:layout_marginStart"));
  }

  @Test
  public void aGuidelineIsNeverTiedToAnything() {
    String text = Constraints.add(GUIDED, new int[0], 1, widget("VerticalGuideline"), at(100, 100, 400, 800));
    LayoutNode added = child(text, 1);
    assertNull(added.attr("app:layout_constraintStart_toStartOf"));
    assertNull(added.attr("android:layout_marginStart"));
  }

  @Test
  public void aGuidelineDroppedInAContainerSitsWhereItWasDropped() {
    String text = Constraints.add(CONSTRAINT, new int[0], 1, widget("VerticalGuideline"), at(100, 50, 400, 800));
    LayoutNode added = child(text, 1);
    assertEquals("0.25", added.attr("app:layout_constraintGuide_percent"));
    assertEquals("vertical", added.attr("android:orientation"));
    assertNotNull(LayoutParser.parse(text).attribute("xmlns:app"));
  }

  @Test
  public void aHorizontalGuidelineFollowsTheDropHeight() {
    String text = Constraints.add(CONSTRAINT, new int[0], 1, widget("HorizontalGuideline"), at(10, 200, 400, 800));
    assertEquals("0.25", child(text, 1).attr("app:layout_constraintGuide_percent"));
  }

  @Test
  public void deletingAGuidelineFreesTheViewsTiedToIt() {
    String tied =
        GUIDED.replace(
            "</androidx.constraintlayout.widget.ConstraintLayout>",
            "    <Button\n"
                + "        android:id=\"@+id/go\"\n"
                + "        android:layout_width=\"wrap_content\"\n"
                + "        android:layout_height=\"wrap_content\"\n"
                + "        app:layout_constraintStart_toStartOf=\"@id/guide\" />\n"
                + "</androidx.constraintlayout.widget.ConstraintLayout>");
    String text = Constraints.delete(tied, new int[] {0});
    assertNull(child(text, 0).attr("app:layout_constraintStart_toStartOf"));
  }

  // ---------------------------------------------------------------- the edges of neighbours

  @Test
  public void aDropJustBelowANeighbourTiesToItsBottom() {
    DropPoint point = at(120, 96, 400, 800).sibling("first", 100, 40, 220, 90);
    LayoutNode added = child(Constraints.add(CONSTRAINT, new int[0], 1, widget("TextView"), point), 1);
    assertEquals("@id/first", added.attr("app:layout_constraintTop_toBottomOf"));
    assertEquals("6dp", added.attr("android:layout_marginTop"));
  }

  @Test
  public void aDropRightOfANeighbourTiesToItsEnd() {
    DropPoint point = at(230, 45, 400, 800).sibling("first", 100, 40, 220, 90);
    LayoutNode added = child(Constraints.add(CONSTRAINT, new int[0], 1, widget("TextView"), point), 1);
    assertEquals("@id/first", added.attr("app:layout_constraintStart_toEndOf"));
    assertEquals("10dp", added.attr("android:layout_marginStart"));
    assertEquals("@id/first", added.attr("app:layout_constraintTop_toTopOf"));
    assertNull(added.attr("android:layout_marginTop"));
  }

  @Test
  public void aDropFarFromNeighboursStaysOnTheParent() {
    DropPoint point = at(30, 300, 400, 800).sibling("first", 300, 40, 380, 90);
    LayoutNode added = child(Constraints.add(CONSTRAINT, new int[0], 1, widget("TextView"), point), 1);
    assertEquals("parent", added.attr("app:layout_constraintStart_toStartOf"));
    assertEquals("parent", added.attr("app:layout_constraintTop_toTopOf"));
  }

  @Test
  public void aViewIsNotTiedToOneThatDependsOnIt() {
    // Moving "title" next to "action", which is tied to "title": that would be a loop.
    DropPoint point = at(40, 96, 400, 800).sibling("action", 0, 40, 100, 90);
    String text = Constraints.move(CHAIN, new int[] {0}, new int[0], 3, point);
    LayoutNode moved = child(text, 2);
    assertEquals("title", moved.id());
    assertNull(moved.attr("app:layout_constraintTop_toBottomOf"));
    assertEquals("parent", moved.attr("app:layout_constraintTop_toTopOf"));
  }

  // ---------------------------------------------------------------- RelativeLayout

  @Test
  public void relativeLayoutGetsItsOwnAttributes() {
    DropPoint point = at(20, 80, 300, 600).sibling("title", 0, 0, 100, 74);
    LayoutNode added = child(Constraints.add(RELATIVE, new int[0], 1, widget("Button"), point), 1);
    assertEquals("@id/title", added.attr("android:layout_below"));
    assertEquals("6dp", added.attr("android:layout_marginTop"));
    assertEquals("true", added.attr("android:layout_alignParentStart"));
    assertEquals("20dp", added.attr("android:layout_marginStart"));
    assertNull(added.attr("app:layout_constraintStart_toStartOf"));
    assertNull(child(Constraints.add(RELATIVE, new int[0], 1, widget("Button"), point)).attr("xmlns:app"));
  }

  @Test
  public void relativeLayoutAlignsWithANeighbourWhenCloseToItsEdge() {
    DropPoint point = at(103, 500, 300, 600).sibling("title", 100, 0, 200, 74);
    LayoutNode added = child(Constraints.add(RELATIVE, new int[0], 1, widget("Button"), point), 1);
    assertEquals("@id/title", added.attr("android:layout_alignStart"));
    assertNull(added.attr("android:layout_marginStart"));
    assertEquals("true", added.attr("android:layout_alignParentBottom"));
  }

  @Test
  public void movingBetweenConstraintAndRelativeSwapsTheAttributes() {
    String both =
        "<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\">\n"
            + "    <RelativeLayout android:layout_width=\"match_parent\" android:layout_height=\"100dp\">\n"
            + "        <Button android:id=\"@+id/b\" android:layout_alignParentTop=\"true\" android:layout_marginTop=\"4dp\" />\n"
            + "    </RelativeLayout>\n"
            + "    <androidx.constraintlayout.widget.ConstraintLayout android:layout_width=\"match_parent\" android:layout_height=\"100dp\" />\n"
            + "</LinearLayout>\n";
    String text = Constraints.move(both, new int[] {0, 0}, new int[] {1}, 0, at(10, 10, 300, 100));
    LayoutNode moved = child(text, 1, 0);
    assertEquals("b", moved.id());
    assertNull(moved.attr("android:layout_alignParentTop"));
    assertEquals("parent", moved.attr("app:layout_constraintStart_toStartOf"));
  }

  // ---------------------------------------------------------------- moving

  @Test
  public void movingInsideAConstraintLayoutReplacesTheOldConstraints() {
    String text = Constraints.move(MIXED, new int[] {0, 0}, new int[] {0}, 1, at(10, 15, 300, 200));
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
  public void movingToAnotherParentFreesTheViewsThatPointedAtIt() {
    String both =
        "<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
            + "    xmlns:app=\"http://schemas.android.com/apk/res-auto\">\n"
            + "    <androidx.constraintlayout.widget.ConstraintLayout android:layout_width=\"match_parent\" android:layout_height=\"100dp\">\n"
            + "        <Button android:id=\"@+id/a\" />\n"
            + "        <Button android:id=\"@+id/b\" app:layout_constraintTop_toBottomOf=\"@id/a\" app:layout_constraintStart_toStartOf=\"parent\" />\n"
            + "    </androidx.constraintlayout.widget.ConstraintLayout>\n"
            + "    <FrameLayout android:layout_width=\"match_parent\" android:layout_height=\"100dp\" />\n"
            + "</LinearLayout>\n";
    String text = Constraints.move(both, new int[] {0, 0}, new int[] {1}, 0, null);
    LayoutNode b = child(text, 0, 0);
    assertEquals("b", b.id());
    assertNull(b.attr("app:layout_constraintTop_toBottomOf"));
    assertEquals("parent", b.attr("app:layout_constraintStart_toStartOf"));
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

  // ---------------------------------------------------------------- deleting

  @Test
  public void deletingAViewRemovesTheTiesThatPointedAtIt() {
    String text = Constraints.delete(CHAIN, new int[] {1});
    assertEquals(2, child(text).children().size());
    LayoutNode note = child(text, 1);
    assertEquals("note", note.id());
    assertNull(note.attr("app:layout_constraintTop_toBottomOf"));
    assertFalse(text.contains("@id/action"));
    assertTrue(text.contains("android:id=\"@+id/title\""));
  }

  @Test
  public void deletingARelativeViewRemovesWhatPointedAtIt() {
    String text =
        "<RelativeLayout xmlns:android=\"http://schemas.android.com/apk/res/android\">\n"
            + "    <TextView android:id=\"@+id/a\" />\n"
            + "    <TextView android:id=\"@+id/b\" android:layout_below=\"@id/a\" android:layout_alignStart=\"@+id/a\" android:layout_marginTop=\"6dp\" />\n"
            + "</RelativeLayout>\n";
    String updated = Constraints.delete(text, new int[] {0});
    LayoutNode b = child(updated, 0);
    assertEquals("b", b.id());
    assertNull(b.attr("android:layout_below"));
    assertNull(b.attr("android:layout_alignStart"));
    assertEquals("6dp", b.attr("android:layout_marginTop"));
  }

  @Test
  public void deletingAViewRemovesItFromTheListOfABarrier() {
    String text =
        "<androidx.constraintlayout.widget.ConstraintLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
            + "    xmlns:app=\"http://schemas.android.com/apk/res-auto\">\n"
            + "    <TextView android:id=\"@+id/a\" />\n"
            + "    <TextView android:id=\"@+id/b\" />\n"
            + "    <androidx.constraintlayout.widget.Barrier android:id=\"@+id/bar\" app:constraint_referenced_ids=\"a,b\" />\n"
            + "</androidx.constraintlayout.widget.ConstraintLayout>\n";
    String updated = Constraints.delete(text, new int[] {0});
    assertEquals("b", child(updated, 1).attr("app:constraint_referenced_ids"));
    String both = Constraints.delete(updated, new int[] {0});
    assertNull(child(both, 0).attr("app:constraint_referenced_ids"));
  }

  @Test
  public void deletingTheRootOrAnUnknownViewStillFails() {
    assertNull(Constraints.delete(CHAIN, new int[0]));
    assertNull(Constraints.delete(CHAIN, new int[] {9}));
  }

  // ---------------------------------------------------------------- guides

  @Test
  public void guidesShowTheEdgesTheDropSnapsTo() {
    LayoutNode parent = child(CONSTRAINT);
    DropPoint point = at(230, 45, 400, 800).sibling("first", 100, 40, 220, 90);
    List<Constraints.Guide> guides = Constraints.guides(parent, null, point);
    assertEquals(2, guides.size());
    assertTrue(guides.get(0).vertical);
    assertEquals(220, guides.get(0).position, 0.001);
    assertFalse(guides.get(1).vertical);
    assertEquals(40, guides.get(1).position, 0.001);
  }

  @Test
  public void noGuidesInLinearLayoutsOrFarFromEverything() {
    assertTrue(Constraints.guides(child(MIXED), null, at(10, 10, 100, 100)).isEmpty());
    LayoutNode parent = child(CONSTRAINT);
    assertTrue(Constraints.guides(parent, null, at(200, 400, 400, 800)).isEmpty());
  }
}
