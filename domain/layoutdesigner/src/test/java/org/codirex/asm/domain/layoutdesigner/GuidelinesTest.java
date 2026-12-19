package org.codirex.asm.domain.layoutdesigner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GuidelinesTest {

  private static String layout(String guideAttr, String orientation) {
    return "<androidx.constraintlayout.widget.ConstraintLayout\n"
        + "    xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
        + "    xmlns:app=\"http://schemas.android.com/apk/res-auto\"\n"
        + "    android:layout_width=\"match_parent\"\n"
        + "    android:layout_height=\"match_parent\">\n"
        + "\n"
        + "    <androidx.constraintlayout.widget.Guideline\n"
        + "        android:id=\"@+id/guide\"\n"
        + "        android:layout_width=\"wrap_content\"\n"
        + "        android:layout_height=\"wrap_content\"\n"
        + "        android:orientation=\""
        + orientation
        + "\"\n"
        + "        "
        + guideAttr
        + " />\n"
        + "\n"
        + "    <Button\n"
        + "        android:layout_width=\"wrap_content\"\n"
        + "        android:layout_height=\"wrap_content\" />\n"
        + "</androidx.constraintlayout.widget.ConstraintLayout>\n";
  }

  private static LayoutNode guide(String text) {
    LayoutNode root = LayoutParser.parse(text);
    assertNotNull(text, root);
    return LayoutParser.find(root, new int[] {0});
  }

  @Test
  public void aPercentGuidelineIsAFractionOfTheParent() {
    LayoutNode g = guide(layout("app:layout_constraintGuide_percent=\"0.25\"", "vertical"));
    assertTrue(Guidelines.isGuideline(g));
    assertTrue(Guidelines.vertical(g));
    assertEquals(100, Guidelines.position(g, 400), 1e-9);
  }

  @Test
  public void aBeginGuidelineIsADistanceFromTheStart() {
    LayoutNode g = guide(layout("app:layout_constraintGuide_begin=\"64dp\"", "horizontal"));
    assertFalse(Guidelines.vertical(g));
    assertEquals(64, Guidelines.position(g, 800), 1e-9);
  }

  @Test
  public void anEndGuidelineIsADistanceFromTheEnd() {
    LayoutNode g = guide(layout("app:layout_constraintGuide_end=\"64dp\"", "vertical"));
    assertEquals(336, Guidelines.position(g, 400), 1e-9);
  }

  @Test
  public void aDimenReferenceHasNoKnownPosition() {
    LayoutNode g = guide(layout("app:layout_constraintGuide_begin=\"@dimen/gap\"", "vertical"));
    assertTrue(Double.isNaN(Guidelines.position(g, 400)));
  }

  @Test
  public void aViewIsNotAGuideline() {
    LayoutNode root = LayoutParser.parse(layout("app:layout_constraintGuide_percent=\"0.5\"", "vertical"));
    assertFalse(Guidelines.isGuideline(LayoutParser.find(root, new int[] {1})));
    assertFalse(Guidelines.isGuideline(null));
  }

  @Test
  public void movingAPercentGuidelineWritesANewPercent() {
    String text = layout("app:layout_constraintGuide_percent=\"0.25\"", "vertical");
    String moved = Guidelines.set(text, new int[] {0}, 300, 400);
    assertEquals("0.75", guide(moved).attr("app:layout_constraintGuide_percent"));
  }

  @Test
  public void movingABeginGuidelineKeepsItsMode() {
    String text = layout("app:layout_constraintGuide_begin=\"64dp\"", "horizontal");
    String moved = Guidelines.set(text, new int[] {0}, 120.4, 800);
    assertEquals("120dp", guide(moved).attr("app:layout_constraintGuide_begin"));
    assertEquals(null, guide(moved).attr("app:layout_constraintGuide_percent"));
  }

  @Test
  public void movingAnEndGuidelineWritesTheDistanceFromTheEnd() {
    String text = layout("app:layout_constraintGuide_end=\"64dp\"", "vertical");
    String moved = Guidelines.set(text, new int[] {0}, 300, 400);
    assertEquals("100dp", guide(moved).attr("app:layout_constraintGuide_end"));
  }

  @Test
  public void aGuidelineStaysInsideItsParent() {
    String text = layout("app:layout_constraintGuide_percent=\"0.25\"", "vertical");
    assertEquals("1", guide(Guidelines.set(text, new int[] {0}, 900, 400)).attr("app:layout_constraintGuide_percent"));
    assertEquals("0", guide(Guidelines.set(text, new int[] {0}, -50, 400)).attr("app:layout_constraintGuide_percent"));
  }

  @Test
  public void settingAnythingButAGuidelineChangesNothing() {
    String text = layout("app:layout_constraintGuide_percent=\"0.25\"", "vertical");
    assertEquals(text, Guidelines.set(text, new int[] {1}, 100, 400));
  }
}
