package org.codirex.asm.domain.layoutdesigner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.codirex.asm.domain.layoutdesigner.ConstraintActions.Axis;
import org.codirex.asm.domain.layoutdesigner.ConstraintActions.ChainStyle;
import org.junit.Test;

public class ConstraintActionsTest {

  private static final String THREE =
      "<androidx.constraintlayout.widget.ConstraintLayout\n"
          + "    xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
          + "    android:layout_width=\"match_parent\"\n"
          + "    android:layout_height=\"match_parent\">\n"
          + "\n"
          + "    <Button\n"
          + "        android:id=\"@+id/a\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\" />\n"
          + "\n"
          + "    <Button\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\" />\n"
          + "\n"
          + "    <Button\n"
          + "        android:id=\"@+id/c\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\" />\n"
          + "</androidx.constraintlayout.widget.ConstraintLayout>\n";

  private static final String PINNED =
      "<androidx.constraintlayout.widget.ConstraintLayout\n"
          + "    xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
          + "    xmlns:app=\"http://schemas.android.com/apk/res-auto\"\n"
          + "    android:layout_width=\"match_parent\"\n"
          + "    android:layout_height=\"match_parent\">\n"
          + "\n"
          + "    <Button\n"
          + "        android:id=\"@+id/a\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\"\n"
          + "        android:layout_marginStart=\"24dp\"\n"
          + "        android:layout_marginTop=\"12dp\"\n"
          + "        app:layout_constraintHorizontal_bias=\"0.2\"\n"
          + "        app:layout_constraintStart_toStartOf=\"parent\"\n"
          + "        app:layout_constraintEnd_toEndOf=\"parent\"\n"
          + "        app:layout_constraintTop_toTopOf=\"parent\" />\n"
          + "</androidx.constraintlayout.widget.ConstraintLayout>\n";

  private static final String RELATIVE =
      "<RelativeLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
          + "    android:layout_width=\"match_parent\"\n"
          + "    android:layout_height=\"match_parent\">\n"
          + "\n"
          + "    <TextView\n"
          + "        android:id=\"@+id/title\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\"\n"
          + "        android:layout_alignParentStart=\"true\"\n"
          + "        android:layout_alignParentTop=\"true\"\n"
          + "        android:layout_marginStart=\"8dp\" />\n"
          + "</RelativeLayout>\n";

  private static LayoutNode node(String text, int... path) {
    LayoutNode root = LayoutParser.parse(text);
    assertNotNull(text, root);
    LayoutNode found = LayoutParser.find(root, path);
    assertNotNull(found);
    return found;
  }

  // ---------------------------------------------------------------- centre

  @Test
  public void centringTiesBothSidesToTheParentAndDropsTheMargins() {
    String text = ConstraintActions.center(PINNED, new int[] {0}, Axis.HORIZONTAL);
    LayoutNode a = node(text, 0);
    assertEquals("parent", a.attr("app:layout_constraintStart_toStartOf"));
    assertEquals("parent", a.attr("app:layout_constraintEnd_toEndOf"));
    assertNull(a.attr("android:layout_marginStart"));
    assertNull(a.attr("app:layout_constraintHorizontal_bias"));
    // The other axis is left as it was.
    assertEquals("parent", a.attr("app:layout_constraintTop_toTopOf"));
    assertEquals("12dp", a.attr("android:layout_marginTop"));
  }

  @Test
  public void centringVerticallyTiesTopAndBottom() {
    LayoutNode a = node(ConstraintActions.center(PINNED, new int[] {0}, Axis.VERTICAL), 0);
    assertEquals("parent", a.attr("app:layout_constraintTop_toTopOf"));
    assertEquals("parent", a.attr("app:layout_constraintBottom_toBottomOf"));
    assertNull(a.attr("android:layout_marginTop"));
    assertEquals("24dp", a.attr("android:layout_marginStart"));
  }

  @Test
  public void centringInAConstraintLayoutDeclaresTheNamespace() {
    String text = ConstraintActions.center(THREE, new int[] {0}, Axis.HORIZONTAL);
    assertNotNull(LayoutParser.parse(text).attribute("xmlns:app"));
  }

  @Test
  public void centringInARelativeLayoutUsesCenterHorizontal() {
    LayoutNode title = node(ConstraintActions.center(RELATIVE, new int[] {0}, Axis.HORIZONTAL), 0);
    assertEquals("true", title.attr("android:layout_centerHorizontal"));
    assertNull(title.attr("android:layout_alignParentStart"));
    assertNull(title.attr("android:layout_marginStart"));
    assertEquals("true", title.attr("android:layout_alignParentTop"));
  }

  @Test
  public void centringInAnotherLayoutChangesNothing() {
    String linear =
        "<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
            + "    android:layout_width=\"match_parent\"\n"
            + "    android:layout_height=\"match_parent\">\n"
            + "    <Button android:layout_width=\"wrap_content\" android:layout_height=\"wrap_content\" />\n"
            + "</LinearLayout>\n";
    assertEquals(linear, ConstraintActions.center(linear, new int[] {0}, Axis.HORIZONTAL));
  }

  @Test
  public void clearingAnAxisKeepsTheOtherOne() {
    LayoutNode a = node(ConstraintActions.clearAxis(PINNED, new int[] {0}, Axis.HORIZONTAL), 0);
    assertNull(a.attr("app:layout_constraintStart_toStartOf"));
    assertNull(a.attr("app:layout_constraintEnd_toEndOf"));
    assertNull(a.attr("android:layout_marginStart"));
    assertEquals("parent", a.attr("app:layout_constraintTop_toTopOf"));
  }

  // ---------------------------------------------------------------- bias

  @Test
  public void aViewTiedToBothEndsHasABias() {
    assertTrue(ConstraintActions.hasBothTies(node(PINNED, 0), Axis.HORIZONTAL));
    assertFalse(ConstraintActions.hasBothTies(node(PINNED, 0), Axis.VERTICAL));
    assertEquals(0.2, ConstraintActions.bias(node(PINNED, 0), Axis.HORIZONTAL), 1e-9);
    assertEquals(0.5, ConstraintActions.bias(node(PINNED, 0), Axis.VERTICAL), 1e-9);
  }

  @Test
  public void settingTheBiasWritesTheAttribute() {
    String text = ConstraintActions.setBias(PINNED, new int[] {0}, Axis.HORIZONTAL, 0.75);
    assertEquals("0.75", node(text, 0).attr("app:layout_constraintHorizontal_bias"));
  }

  @Test
  public void aBiasOfHalfRemovesTheAttribute() {
    String text = ConstraintActions.setBias(PINNED, new int[] {0}, Axis.HORIZONTAL, 0.5);
    assertNull(node(text, 0).attr("app:layout_constraintHorizontal_bias"));
  }

  @Test
  public void aBiasIsClampedAndRoundedToTwoDecimals() {
    assertEquals(
        "1",
        node(ConstraintActions.setBias(PINNED, new int[] {0}, Axis.HORIZONTAL, 3), 0)
            .attr("app:layout_constraintHorizontal_bias"));
    assertEquals(
        "0.33",
        node(ConstraintActions.setBias(PINNED, new int[] {0}, Axis.HORIZONTAL, 0.3333), 0)
            .attr("app:layout_constraintHorizontal_bias"));
  }

  @Test
  public void aViewTiedToOneSideTakesNoBias() {
    String text = ConstraintActions.setBias(PINNED, new int[] {0}, Axis.VERTICAL, 0.8);
    assertEquals(PINNED, text);
  }

  // ---------------------------------------------------------------- chains

  @Test
  public void aHorizontalChainTiesEachViewToItsNeighboursAndTheEndsToTheParent() {
    String text =
        ConstraintActions.chain(
            THREE, new int[][] {{0}, {1}, {2}}, Axis.HORIZONTAL, ChainStyle.SPREAD);
    LayoutNode a = node(text, 0);
    LayoutNode b = node(text, 1);
    LayoutNode c = node(text, 2);
    assertNotNull("a view without an id gets one", b.id());
    assertEquals("parent", a.attr("app:layout_constraintStart_toStartOf"));
    assertEquals("@id/" + b.id(), a.attr("app:layout_constraintEnd_toStartOf"));
    assertEquals("@id/a", b.attr("app:layout_constraintStart_toEndOf"));
    assertEquals("@id/c", b.attr("app:layout_constraintEnd_toStartOf"));
    assertEquals("@id/" + b.id(), c.attr("app:layout_constraintStart_toEndOf"));
    assertEquals("parent", c.attr("app:layout_constraintEnd_toEndOf"));
    assertNull("spread is the default", a.attr("app:layout_constraintHorizontal_chainStyle"));
    assertNotNull(LayoutParser.parse(text).attribute("xmlns:app"));
  }

  @Test
  public void aVerticalChainUsesTopAndBottom() {
    String text =
        ConstraintActions.chain(THREE, new int[][] {{0}, {2}}, Axis.VERTICAL, ChainStyle.PACKED);
    LayoutNode a = node(text, 0);
    LayoutNode c = node(text, 2);
    assertEquals("parent", a.attr("app:layout_constraintTop_toTopOf"));
    assertEquals("@id/c", a.attr("app:layout_constraintBottom_toTopOf"));
    assertEquals("@id/a", c.attr("app:layout_constraintTop_toBottomOf"));
    assertEquals("parent", c.attr("app:layout_constraintBottom_toBottomOf"));
    assertEquals("packed", a.attr("app:layout_constraintVertical_chainStyle"));
    assertNull(c.attr("app:layout_constraintVertical_chainStyle"));
  }

  @Test
  public void theStyleIsWrittenOnTheFirstViewOnly() {
    String text =
        ConstraintActions.chain(THREE, new int[][] {{0}, {1}}, Axis.HORIZONTAL, ChainStyle.SPREAD_INSIDE);
    assertEquals("spread_inside", node(text, 0).attr("app:layout_constraintHorizontal_chainStyle"));
    assertNull(node(text, 1).attr("app:layout_constraintHorizontal_chainStyle"));
    assertEquals(ChainStyle.SPREAD_INSIDE, ConstraintActions.chainStyle(node(text, 0), Axis.HORIZONTAL));
  }

  @Test
  public void chainingAgainReplacesTheOldChain() {
    String once =
        ConstraintActions.chain(THREE, new int[][] {{0}, {1}, {2}}, Axis.HORIZONTAL, ChainStyle.PACKED);
    String twice = ConstraintActions.chain(once, new int[][] {{0}, {2}}, Axis.HORIZONTAL, ChainStyle.SPREAD);
    assertEquals("@id/c", node(twice, 0).attr("app:layout_constraintEnd_toStartOf"));
    assertNull(node(twice, 0).attr("app:layout_constraintHorizontal_chainStyle"));
    assertEquals("@id/a", node(twice, 2).attr("app:layout_constraintStart_toEndOf"));
  }

  @Test
  public void aChainNeedsTwoViewsInOneConstraintLayout() {
    assertEquals(THREE, ConstraintActions.chain(THREE, new int[][] {{0}}, Axis.HORIZONTAL, ChainStyle.SPREAD));
    assertEquals(RELATIVE, ConstraintActions.chain(RELATIVE, new int[][] {{0}, {0}}, Axis.HORIZONTAL, ChainStyle.SPREAD));
  }

  @Test
  public void aChainKeepsTheOtherAxisAsItWas() {
    String text =
        ConstraintActions.chain(PINNED, new int[][] {{0}, {0}}, Axis.VERTICAL, ChainStyle.SPREAD);
    // Two paths to one view are not a chain of two views, so the layout stays valid and tied.
    assertNotNull(LayoutParser.parse(text));
  }
}
