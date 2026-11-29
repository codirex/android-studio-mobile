package org.codirex.asm.domain.xmlassist;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ReferenceCompletionTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  private static final String PUBLIC =
      "<resources>\n"
          + "  <public-group type=\"attr\" first-id=\"0x01010000\">\n"
          + "    <public name=\"textColorPrimary\"/>\n"
          + "    <public name=\"textSize\"/>\n"
          + "  </public-group>\n"
          + "  <public-group type=\"color\" first-id=\"0x0106000b\">\n"
          + "    <public name=\"white\"/>\n"
          + "    <public name=\"black\"/>\n"
          + "  </public-group>\n"
          + "  <public type=\"string\" name=\"ok\" id=\"0x01040000\"/>\n"
          + "</resources>\n";

  private static final String LIB_VALUES =
      "<resources>\n"
          + "  <attr name=\"colorPrimary\" format=\"color\"/>\n"
          + "  <color name=\"material_blue\">#0000ff</color>\n"
          + "  <string name=\"abc_search\">Search</string>\n"
          + "</resources>\n";

  private static final String ATTRS =
      "<resources><declare-styleable name=\"TextView\">"
          + "<attr name=\"text\" format=\"string\"/><attr name=\"textColor\" format=\"color\"/>"
          + "<attr name=\"lines\" format=\"integer\"/>"
          + "</declare-styleable></resources>";

  private AndroidXmlCompleter cached;

  private AndroidXmlCompleter completer() throws IOException {
    if (cached == null) {
      cached = build();
    }
    return cached;
  }

  private AndroidXmlCompleter build() throws IOException {
    File res = new File(temp.getRoot(), "aar/res");
    new File(res, "values").mkdirs();
    new File(res, "drawable").mkdirs();
    Files.write(new File(res, "values/values.xml").toPath(), LIB_VALUES.getBytes(StandardCharsets.UTF_8));
    Files.write(new File(res, "drawable/ic_lib.xml").toPath(), "<vector/>".getBytes(StandardCharsets.UTF_8));
    File module = temp.newFolder("app");
    File asm = new File(module, ".asm");
    asm.mkdirs();
    Files.write(
        new File(asm, "libs.txt").toPath(),
        ("res " + res.getAbsolutePath() + "\n").getBytes(StandardCharsets.UTF_8));
    LibraryIndex libraries = LibraryIndex.load(LibraryIndex.listOf(module));
    ResourceIndex framework =
        ResourceIndex.framework(new ByteArrayInputStream(PUBLIC.getBytes(StandardCharsets.UTF_8)));
    AttrCatalog catalog =
        AttrCatalog.parse(new ByteArrayInputStream(ATTRS.getBytes(StandardCharsets.UTF_8)));
    return new AndroidXmlCompleter(catalog, ResourceIndex.empty(), libraries, framework);
  }

  private List<String> labels(String text) throws IOException {
    List<String> out = new ArrayList<>();
    for (AndroidXmlCompleter.Proposal p : completer().complete(text, text.length())) {
      out.add(p.label());
    }
    return out;
  }

  @Test
  public void frameworkPublicXmlReadsBothFormsOfPublic() throws IOException {
    ResourceIndex framework =
        ResourceIndex.framework(new ByteArrayInputStream(PUBLIC.getBytes(StandardCharsets.UTF_8)));
    assertTrue(framework.names("attr").contains("textColorPrimary"));
    assertTrue(framework.names("color").contains("white"));
    assertTrue(framework.names("string").contains("ok"));
  }

  @Test
  public void androidNamesAreProposedAfterTheTypeAndSlash() throws IOException {
    assertEquals(
        java.util.Arrays.asList("@android:color/black"),
        labels("<TextView android:text=\"@android:color/bl"));
  }

  @Test
  public void androidTypesAreProposedAfterTheColon() throws IOException {
    List<String> labels = labels("<TextView android:text=\"@android:");
    assertTrue(labels.contains("@android:color/"));
    assertTrue(labels.contains("@android:string/"));
  }

  @Test
  public void themeAttributesOfTheLibrariesAfterQuestionMarkAttr() throws IOException {
    assertEquals(
        java.util.Arrays.asList("?attr/colorPrimary"),
        labels("<TextView android:text=\"?attr/colorP"));
  }

  @Test
  public void themeAttributesOfTheFrameworkInBothForms() throws IOException {
    assertTrue(labels("<TextView android:text=\"?android:attr/textC").contains("?android:attr/textColorPrimary"));
    assertTrue(labels("<TextView android:text=\"?android:textC").contains("?android:textColorPrimary"));
  }

  @Test
  public void questionMarkOffersTheThemeRoots() throws IOException {
    List<String> labels = labels("<TextView android:text=\"?");
    assertTrue(labels.contains("?attr/"));
    assertTrue(labels.contains("?android:attr/"));
    assertFalse(labels.contains("@string/"));
  }

  @Test
  public void resourcesOfLibrariesAreProposed() throws IOException {
    assertEquals(java.util.Arrays.asList("@color/material_blue"), labels("<TextView android:textColor=\"@color/mat"));
    assertEquals(java.util.Arrays.asList("@string/abc_search"), labels("<TextView android:text=\"@string/abc"));
    assertEquals(java.util.Arrays.asList("@drawable/ic_lib"), labels("<TextView android:text=\"@drawable/ic_"));
  }

  @Test
  public void integerAndBooleanAttributesAcceptReferencesOnceTypingStarts() throws IOException {
    assertTrue(labels("<TextView android:lines=\"?").contains("?attr/"));
  }
}
