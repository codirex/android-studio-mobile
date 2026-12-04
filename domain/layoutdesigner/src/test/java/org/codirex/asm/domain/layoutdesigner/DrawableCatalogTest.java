package org.codirex.asm.domain.layoutdesigner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class DrawableCatalogTest {

  @Test
  public void everyTemplateParsesAndHasItsKind() {
    for (String kind : DrawableCatalog.KINDS) {
      String text = DrawableCatalog.template(kind);
      assertNotNull(kind, text);
      assertEquals(kind, DrawableCatalog.kind(text));
    }
    assertNull(DrawableCatalog.template("nope"));
  }

  @Test
  public void addingAChildWritesNoId() {
    String text = DrawableCatalog.template("shape");
    List<WidgetCatalog.Widget> kids = DrawableCatalog.childrenFor("shape");
    WidgetCatalog.Widget stroke = null;
    for (WidgetCatalog.Widget w : kids) {
      if (w.tag().equals("stroke")) {
        stroke = w;
      }
    }
    assertNotNull(stroke);
    String out = LayoutEditor.addPlain(text, new int[0], 2, stroke);
    assertNotNull(out);
    assertTrue(out, out.contains("<stroke"));
    assertTrue(out, !out.contains("android:id"));
    LayoutNode root = LayoutParser.parse(out);
    assertEquals(3, root.children().size());
    assertEquals("stroke", root.children().get(2).tag());
  }

  @Test
  public void selectorItemsCanHoldAShape() {
    String text = DrawableCatalog.template("selector");
    WidgetCatalog.Widget shape = DrawableCatalog.childrenFor("item").get(0);
    assertEquals("shape", shape.tag());
    String out = LayoutEditor.addPlain(text, new int[] {1}, 0, shape);
    assertNotNull(out);
    LayoutNode item = LayoutParser.parse(out).children().get(1);
    assertEquals("shape", item.children().get(0).tag());
  }

  @Test
  public void attributesAreEditedInPlace() {
    String text = DrawableCatalog.template("shape");
    String out = LayoutEditor.setAttribute(text, new int[] {0}, "android:color", "#FF00FF");
    assertTrue(out, out.contains("android:color=\"#FF00FF\""));
    assertTrue(out, out.contains("<corners"));
  }

  @Test
  public void colorsParseAndFormat() {
    assertEquals(Integer.valueOf(0xFFFF0000), DrawableCatalog.parseColor("#F00"));
    assertEquals(Integer.valueOf(0x80112233), DrawableCatalog.parseColor("#80112233"));
    assertEquals(Integer.valueOf(0xFF112233), DrawableCatalog.parseColor("#112233"));
    assertNull(DrawableCatalog.parseColor("@color/ink"));
    assertNull(DrawableCatalog.parseColor("#12"));
    assertNull(DrawableCatalog.parseColor("#GG0000"));
    assertEquals("#112233", DrawableCatalog.formatColor(0xFF112233));
    assertEquals("#80112233", DrawableCatalog.formatColor(0x80112233));
    assertTrue(DrawableCatalog.isColor("android:startColor"));
    assertTrue(!DrawableCatalog.isColor("android:radius"));
  }
}
