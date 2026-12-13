package org.codirex.asm.feature.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class AndroidAttributeOrderTest {

  @Test
  public void putsIdAndSizeFirst() {
    assertEquals(
        "<TextView android:id=\"@+id/a\" android:layout_width=\"0dp\" android:layout_height=\"1dp\""
            + " android:text=\"x\" app:foo=\"1\" tools:bar=\"2\" />",
        AndroidAttributeOrder.apply(
            "<TextView tools:bar=\"2\" app:foo=\"1\" android:text=\"x\" android:layout_height=\"1dp\""
                + " android:layout_width=\"0dp\" android:id=\"@+id/a\" />"));
  }

  @Test
  public void putsNamespacesFirst() {
    assertEquals(
        "<LinearLayout xmlns:android=\"a\" xmlns:app=\"b\" android:id=\"@+id/r\">",
        AndroidAttributeOrder.apply(
            "<LinearLayout android:id=\"@+id/r\" xmlns:app=\"b\" xmlns:android=\"a\">"));
  }

  @Test
  public void keepsTheSpacesAndLineBreaksOfTheSlots() {
    String before = "<Button\n    android:text=\"x\"\n    android:id=\"@+id/b\"\n    />";
    String after = "<Button\n    android:id=\"@+id/b\"\n    android:text=\"x\"\n    />";
    assertEquals(after, AndroidAttributeOrder.apply(before));
  }

  @Test
  public void leavesAnOrderedFileAlone() {
    String xml = "<a android:id=\"1\" android:layout_width=\"2\" />\n<!-- <b z=\"1\" a=\"2\"/> -->\n";
    assertEquals(xml, AndroidAttributeOrder.apply(xml));
  }

  @Test
  public void doesNotTouchCommentsTextOrClosingTags() {
    String xml = "<a b=\"1\">text < 3 &amp; <![CDATA[<x z=\"1\" a=\"2\"/>]]></a>";
    assertEquals(xml, AndroidAttributeOrder.apply(xml));
  }

  @Test
  public void leavesATagWithAnUnusualAttributeAlone() {
    String xml = "<a tools:z=\"1\" broken android:id=\"2\" />";
    assertEquals(xml, AndroidAttributeOrder.apply(xml));
  }

  @Test
  public void valuesMayContainAngleBrackets() {
    assertEquals(
        "<a android:id=\"1\" android:text=\"a>b\" />",
        AndroidAttributeOrder.apply("<a android:text=\"a>b\" android:id=\"1\" />"));
  }

  @Test
  public void appliesToLayoutsAndTheManifestOnly() {
    assertTrue(AndroidAttributeOrder.appliesTo("app/src/main/res/layout/a.xml"));
    assertTrue(AndroidAttributeOrder.appliesTo("app/src/main/AndroidManifest.xml"));
    assertFalse(AndroidAttributeOrder.appliesTo("app/src/main/res/values/strings.xml"));
    assertFalse(AndroidAttributeOrder.appliesTo("pom.xml"));
    assertFalse(AndroidAttributeOrder.appliesTo(null));
  }
}
