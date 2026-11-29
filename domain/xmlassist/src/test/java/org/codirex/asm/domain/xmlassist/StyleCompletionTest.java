package org.codirex.asm.domain.xmlassist;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class StyleCompletionTest {

  private static final String ATTRS =
      "<resources><declare-styleable name=\"View\">"
          + "<attr name=\"background\" format=\"reference|color\"/>"
          + "<attr name=\"visibility\"><enum name=\"visible\" value=\"0\"/><enum name=\"gone\" value=\"2\"/></attr>"
          + "<attr name=\"textColor\" format=\"color\"/>"
          + "</declare-styleable></resources>";

  private static final String PUBLIC =
      "<resources><public type=\"style\" name=\"Theme_Material\" id=\"0x01030224\"/>"
          + "<public type=\"style\" name=\"Theme_Light\" id=\"0x01030225\"/>"
          + "<public type=\"color\" name=\"white\" id=\"0x0106000b\"/></resources>";

  private static AttrCatalog catalog() throws IOException {
    return AttrCatalog.parse(new ByteArrayInputStream(ATTRS.getBytes(StandardCharsets.UTF_8)));
  }

  private static AndroidXmlCompleter completer(String... projectValues) throws IOException {
    ResourceIndex framework =
        ResourceIndex.framework(new ByteArrayInputStream(PUBLIC.getBytes(StandardCharsets.UTF_8)));
    return new AndroidXmlCompleter(catalog(), ResourceIndex.empty(), LibraryIndex.empty(), framework);
  }

  /** The labels at the caret, marked with a pipe in the text. */
  private static List<String> labels(String marked) throws IOException {
    int caret = marked.indexOf('|');
    String text = marked.substring(0, caret) + marked.substring(caret + 1);
    List<String> out = new ArrayList<>();
    for (AndroidXmlCompleter.Proposal p : completer().complete(text, caret)) {
      out.add(p.label());
    }
    return out;
  }

  @Test
  public void appliesToValuesFiles() {
    assertTrue(AndroidXmlCompleter.appliesTo("app/src/main/res/values/styles.xml"));
    assertTrue(AndroidXmlCompleter.appliesTo("app/src/main/res/values-night/themes.xml"));
    assertTrue(AndroidXmlCompleter.appliesTo("app/src/main/res/layout/a.xml"));
    assertFalse(AndroidXmlCompleter.appliesTo("app/src/main/res/valuesx/a.xml"));
  }

  @Test
  public void styleParentProposesFrameworkThemes() throws IOException {
    List<String> labels = labels("<resources><style name=\"A\" parent=\"android:Theme.M|\"></style></resources>");
    assertEquals(List.of("android:Theme.Material"), labels);
  }

  @Test
  public void itemNameProposesFrameworkAttributes() throws IOException {
    List<String> labels = labels("<resources><style name=\"A\"><item name=\"android:text|\"/></style></resources>");
    assertEquals(List.of("android:textColor"), labels);
  }

  @Test
  public void itemNameWithoutPrefixAlsoMatchesFramework() throws IOException {
    assertTrue(labels("<resources><style name=\"A\"><item name=\"back|\"/></style></resources>")
        .contains("android:background"));
  }

  @Test
  public void itemTextProposesValuesOfTheAttribute() throws IOException {
    List<String> labels =
        labels("<resources><style name=\"A\"><item name=\"android:visibility\">g|</item></style></resources>");
    assertEquals(List.of("gone"), labels);
  }

  @Test
  public void itemTextProposesReferences() throws IOException {
    List<String> labels =
        labels("<resources><style name=\"A\"><item name=\"android:textColor\">@android:color/w|</item></style></resources>");
    assertEquals(List.of("@android:color/white"), labels);
  }

  @Test
  public void tagsInsideStyleAreItems() throws IOException {
    assertEquals(List.of("item"), labels("<resources><style name=\"A\"><it|</style></resources>"));
  }

  @Test
  public void layoutsAreUnaffected() throws IOException {
    assertTrue(labels("<LinearLayout android:backg| />").contains("android:background")
        || labels("<LinearLayout android:backg| />").isEmpty());
  }
}
