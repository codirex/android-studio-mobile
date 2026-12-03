package org.codirex.asm.domain.layoutdesigner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class CustomWidgetsTest {

  @Test
  public void projectAndLibraryViewsAreSeparated() {
    List<WidgetCatalog.Widget> widgets =
        CustomWidgets.of(
            Arrays.asList(
                "org.example.app.ui.AvatarView",
                "com.google.android.material.chip.Chip",
                "androidx.cardview.widget.CardView",
                "org.example.app.ui.FlowLayout"));
    assertEquals(3, widgets.size());
    assertEquals("Chip", widgets.get(0).label());
    assertEquals(CustomWidgets.LIBRARIES, widgets.get(0).group());
    assertEquals(CustomWidgets.PROJECT, widgets.get(1).group());
    assertEquals("AvatarView", widgets.get(1).label());
    assertFalse(widgets.get(1).container());
    assertTrue(widgets.get(2).container());
  }

  @Test
  public void snippetWritesTheFullClassName() {
    WidgetCatalog.Widget w = CustomWidgets.of("org.example.app.ui.AvatarView");
    assertEquals(
        "<org.example.app.ui.AvatarView android:layout_width=\"wrap_content\" android:layout_height=\"wrap_content\" />",
        WidgetCatalog.snippet(w, null));
  }
}
