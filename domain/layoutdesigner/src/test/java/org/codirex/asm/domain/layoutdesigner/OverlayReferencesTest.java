package org.codirex.asm.domain.layoutdesigner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class OverlayReferencesTest {

  @Test
  public void referencesOfTheAppGetItsPackage() {
    String out = OverlayReferences.qualify(
        "<TextView android:text=\"@string/title\" android:textColor=\"@color/ink\"/>", "com.example");
    assertTrue(out, out.contains("\"@*com.example:string/title\""));
    assertTrue(out, out.contains("\"@*com.example:color/ink\""));
  }

  @Test
  public void frameworkAndOwnIdsStay() {
    String out = OverlayReferences.qualify(
        "<A android:id=\"@+id/one\" android:layout_below=\"@id/one\" android:src=\"@android:drawable/x\""
            + " android:labelFor=\"@id/other\"/>", "com.example");
    assertTrue(out, out.contains("\"@+id/one\""));
    assertTrue(out, out.contains("\"@id/one\""));
    assertTrue(out, out.contains("\"@android:drawable/x\""));
    assertTrue(out, out.contains("\"@*com.example:id/other\""));
  }

  @Test
  public void themeAttributesAreQualified() {
    String out = OverlayReferences.qualify(
        "<A android:background=\"?attr/colorPrimary\" android:textColor=\"?android:attr/textColorPrimary\""
            + " app:x=\"?colorSurface\"/>", "com.example");
    assertTrue(out, out.contains("\"?*com.example:attr/colorPrimary\""));
    assertTrue(out, out.contains("\"?android:attr/textColorPrimary\""));
    assertTrue(out, out.contains("\"?*com.example:attr/colorSurface\""));
  }

  @Test
  public void libraryAttributesPointToTheApp() {
    String out = OverlayReferences.qualify(
        "<A xmlns:app=\"http://schemas.android.com/apk/res-auto\" app:cardElevation=\"2dp\"/>", "com.example");
    assertTrue(out, out.contains("xmlns:app=\"http://schemas.android.com/apk/prv/res/com.example\""));
  }

  @Test
  public void xmlDeclarationIsUntouched() {
    String out = OverlayReferences.qualify("<?xml version=\"1.0\" encoding=\"utf-8\"?><A/>", "com.example");
    assertTrue(out, out.startsWith("<?xml version"));
  }

  @Test
  public void orderSkipsElementsWithoutAView() {
    LayoutNode root = LayoutParser.parse(
        "<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\">"
            + "<include layout=\"@layout/x\"/><TextView><requestFocus/></TextView><Button/></LinearLayout>");
    List<LayoutNode> nodes = RenderOrder.nodes(root);
    assertEquals(3, nodes.size());
    assertEquals("TextView", nodes.get(1).tag());
    assertEquals("Button", nodes.get(2).tag());
  }
}
