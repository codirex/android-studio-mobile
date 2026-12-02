package org.codirex.asm.domain.layoutdesigner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LayoutDesignerTest {

  private static final String SAMPLE =
      "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
          + "<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\"\n"
          + "    android:layout_width=\"match_parent\"\n"
          + "    android:layout_height=\"match_parent\"\n"
          + "    android:orientation=\"vertical\">\n"
          + "\n"
          + "    <!-- <Button android:id=\"@+id/ghost\" /> -->\n"
          + "    <TextView\n"
          + "        android:id=\"@+id/title\"\n"
          + "        android:layout_width=\"wrap_content\"\n"
          + "        android:layout_height=\"wrap_content\"\n"
          + "        android:text=\"Hello\" />\n"
          + "\n"
          + "    <FrameLayout\n"
          + "        android:layout_width=\"match_parent\"\n"
          + "        android:layout_height=\"wrap_content\">\n"
          + "\n"
          + "        <Button\n"
          + "            android:id=\"@+id/go\"\n"
          + "            android:layout_width=\"wrap_content\"\n"
          + "            android:layout_height=\"wrap_content\" />\n"
          + "    </FrameLayout>\n"
          + "\n"
          + "    <View android:layout_width=\"1dp\" android:layout_height=\"1dp\" />\n"
          + "</LinearLayout>\n";

  private static LayoutNode root(String text) {
    LayoutNode root = LayoutParser.parse(text);
    assertNotNull(root);
    return root;
  }

  private static WidgetCatalog.Widget widget(String label) {
    for (WidgetCatalog.Widget w : WidgetCatalog.all()) {
      if (w.label().equals(label)) {
        return w;
      }
    }
    throw new AssertionError(label);
  }

  @Test
  public void parsesTreeAndSkipsComments() {
    LayoutNode root = root(SAMPLE);
    assertEquals("LinearLayout", root.tag());
    assertEquals(3, root.children().size());
    assertEquals("title", root.children().get(0).id());
    assertEquals("go", root.children().get(1).children().get(0).id());
    assertEquals("Hello", root.children().get(0).attr("android:text"));
    assertTrue(root.children().get(2).selfClosing());
    assertEquals(2, root.children().get(1).children().get(0).path().length);
  }

  @Test
  public void rejectsBrokenMarkup() {
    assertNull(LayoutParser.parse("<A><B></A>"));
    assertNull(LayoutParser.parse("<A android:x=\"1></A>"));
    assertNull(LayoutParser.parse("<A/><B/>"));
    assertNull(LayoutParser.parse("<A>"));
  }

  @Test
  public void addAppendsInsideAContainer() {
    String out = LayoutEditor.add(SAMPLE, new int[] {1}, 1, widget("TextView"));
    assertNotNull(out);
    LayoutNode root = root(out);
    LayoutNode frame = root.children().get(1);
    assertEquals(2, frame.children().size());
    assertEquals("TextView", frame.children().get(1).tag());
    assertEquals("textView", frame.children().get(1).id());
    assertTrue(out, out.contains("        <TextView\n            android:id=\"@+id/textView\""));
    assertTrue(out.contains("    </FrameLayout>"));
  }

  @Test
  public void addInsertsBeforeASiblingAndKeepsComments() {
    String out = LayoutEditor.add(SAMPLE, new int[0], 0, widget("Button"));
    LayoutNode root = root(out);
    assertEquals("Button", root.children().get(0).tag());
    assertEquals("title", root.children().get(1).id());
    assertTrue(out.contains("<!-- <Button android:id=\"@+id/ghost\" /> -->"));
  }

  @Test
  public void addOpensASelfClosingParent() {
    String out = LayoutEditor.add(SAMPLE, new int[] {2}, 0, widget("Button"));
    LayoutNode view = root(out).children().get(2);
    assertFalse(view.selfClosing());
    assertEquals(1, view.children().size());
    assertTrue(out, out.contains("\n    </View>"));
  }

  @Test
  public void idsAreUnique() {
    String once = LayoutEditor.add(SAMPLE, new int[0], 3, widget("Button"));
    String twice = LayoutEditor.add(once, new int[0], 4, widget("Button"));
    assertEquals("button", root(twice).children().get(3).id());
    assertEquals("button2", root(twice).children().get(4).id());
  }

  @Test
  public void deleteRemovesTheLine() {
    String out = LayoutEditor.delete(SAMPLE, new int[] {0});
    LayoutNode root = root(out);
    assertEquals(2, root.children().size());
    assertEquals("FrameLayout", root.children().get(0).tag());
    assertFalse(out.contains("@+id/title"));
    assertNull(LayoutEditor.delete(SAMPLE, new int[0]));
    assertNull(LayoutEditor.delete(SAMPLE, new int[] {9}));
  }

  @Test
  public void moveIntoAnotherContainer() {
    String out = LayoutEditor.move(SAMPLE, new int[] {0}, new int[] {1}, 0);
    assertNotNull(out);
    LayoutNode root = root(out);
    assertEquals(2, root.children().size());
    LayoutNode frame = root.children().get(0);
    assertEquals("FrameLayout", frame.tag());
    assertEquals("title", frame.children().get(0).id());
    assertEquals("go", frame.children().get(1).id());
    assertTrue(out, out.contains("        <TextView\n            android:id=\"@+id/title\""));
  }

  @Test
  public void moveOutOfAContainerAndReorder() {
    String out = LayoutEditor.move(SAMPLE, new int[] {1, 0}, new int[0], 0);
    LayoutNode root = root(out);
    assertEquals("go", root.children().get(0).id());
    assertEquals(0, root.children().get(2).children().size());
    String reordered = LayoutEditor.move(SAMPLE, new int[] {0}, new int[0], 3);
    LayoutNode r = root(reordered);
    assertEquals("FrameLayout", r.children().get(0).tag());
    assertEquals("title", r.children().get(2).id());
    assertTrue(reordered.contains("    <TextView\n        android:id=\"@+id/title\""));
  }

  @Test
  public void moveRefusesIntoItself() {
    assertNull(LayoutEditor.move(SAMPLE, new int[] {1}, new int[] {1}, 0));
    assertNull(LayoutEditor.move(SAMPLE, new int[] {1}, new int[] {1, 0}, 0));
    assertNull(LayoutEditor.move(SAMPLE, new int[0], new int[] {0}, 0));
  }

  @Test
  public void setAttributeReplacesAddsAndRemoves() {
    String replaced = LayoutEditor.setAttribute(SAMPLE, new int[] {0}, "android:text", "Bye <&>");
    assertEquals("Bye <&>".replace("&", "&amp;").replace("<", "&lt;"), root(replaced).children().get(0).attr("android:text"));
    String added = LayoutEditor.setAttribute(SAMPLE, new int[] {0}, "android:textSize", "18sp");
    assertEquals("18sp", root(added).children().get(0).attr("android:textSize"));
    assertTrue(added, added.contains("        android:text=\"Hello\"\n        android:textSize=\"18sp\" />"));
    String addedInline = LayoutEditor.setAttribute(SAMPLE, new int[] {2}, "android:id", "@+id/line");
    assertEquals("line", root(addedInline).children().get(2).id());
    String removed = LayoutEditor.setAttribute(SAMPLE, new int[] {0}, "android:text", "");
    assertNull(root(removed).children().get(0).attr("android:text"));
    assertFalse(removed.contains("\n\n        android"));
    String removedInline = LayoutEditor.setAttribute(SAMPLE, new int[] {2}, "android:layout_height", null);
    assertNull(root(removedInline).children().get(2).attr("android:layout_height"));
    assertEquals(SAMPLE, LayoutEditor.setAttribute(SAMPLE, new int[] {0}, "android:nope", ""));
  }

  @Test
  public void editsRefuseBrokenText() {
    assertNull(LayoutEditor.add("<A>", new int[0], 0, widget("Button")));
    assertNull(LayoutEditor.setAttribute("<A>", new int[0], "a", "b"));
  }

  @Test
  public void containerRules() {
    assertTrue(WidgetCatalog.isContainer("LinearLayout"));
    assertTrue(WidgetCatalog.isContainer("com.example.FlowLayout"));
    assertFalse(WidgetCatalog.isContainer("Button"));
    assertTrue(root(SAMPLE).isContainer());
  }
}
