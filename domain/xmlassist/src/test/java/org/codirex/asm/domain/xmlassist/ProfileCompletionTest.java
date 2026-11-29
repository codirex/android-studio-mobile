package org.codirex.asm.domain.xmlassist;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class ProfileCompletionTest {

  private static final String ATTRS =
      "<resources>"
          + "<declare-styleable name=\"AndroidManifestActivity\">"
          + "<attr name=\"exported\" format=\"boolean\"/><attr name=\"label\" format=\"reference|string\"/>"
          + "<attr name=\"launchMode\"><enum name=\"standard\" value=\"0\"/><enum name=\"singleTop\" value=\"1\"/></attr>"
          + "</declare-styleable>"
          + "<declare-styleable name=\"MenuItem\">"
          + "<attr name=\"title\" format=\"string\"/><attr name=\"icon\" format=\"reference\"/>"
          + "</declare-styleable>"
          + "<declare-styleable name=\"VectorDrawablePath\">"
          + "<attr name=\"fillColor\" format=\"color\"/><attr name=\"pathData\" format=\"string\"/>"
          + "</declare-styleable>"
          + "<declare-styleable name=\"GradientDrawableSolid\"><attr name=\"color\" format=\"color\"/></declare-styleable>"
          + "<declare-styleable name=\"StateListDrawableItem\"><attr name=\"drawable\" format=\"reference\"/></declare-styleable>"
          + "<declare-styleable name=\"DrawableStates\"><attr name=\"state_pressed\" format=\"boolean\"/></declare-styleable>"
          + "</resources>";

  private static List<String> labels(String marked) throws IOException {
    int caret = marked.indexOf('|');
    String text = marked.substring(0, caret) + marked.substring(caret + 1);
    AttrCatalog catalog =
        AttrCatalog.parse(new ByteArrayInputStream(ATTRS.getBytes(StandardCharsets.UTF_8)));
    List<String> out = new ArrayList<>();
    for (AndroidXmlCompleter.Proposal p : new AndroidXmlCompleter(catalog).complete(text, caret)) {
      out.add(p.label());
    }
    return out;
  }

  @Test
  public void profilesAreFoundByTheRootElement() {
    assertEquals(ResourceProfile.MANIFEST, ResourceProfile.of("<?xml version=\"1.0\"?><manifest>"));
    assertEquals(ResourceProfile.MENU, ResourceProfile.of("<!-- c --><menu>"));
    assertEquals(ResourceProfile.NAVIGATION, ResourceProfile.of("<navigation>"));
    assertEquals(ResourceProfile.DRAWABLE, ResourceProfile.of("<vector>"));
    assertEquals(ResourceProfile.LAYOUT, ResourceProfile.of("<LinearLayout>"));
  }

  @Test
  public void appliesToTheFilesOfEachProfile() {
    assertTrue(AndroidXmlCompleter.appliesTo("app/src/main/AndroidManifest.xml"));
    assertTrue(AndroidXmlCompleter.appliesTo("app/src/main/res/menu/main.xml"));
    assertTrue(AndroidXmlCompleter.appliesTo("app/src/main/res/navigation/graph.xml"));
    assertTrue(AndroidXmlCompleter.appliesTo("app/src/main/res/drawable-v24/a.xml"));
    assertTrue(AndroidXmlCompleter.appliesTo("app/src/main/res/mipmap-anydpi/icon.xml"));
  }

  @Test
  public void manifestTagsFollowTheirParent() throws IOException {
    assertEquals(Arrays.asList("activity", "activity-alias"), labels("<manifest><application><act|"));
    assertEquals(Arrays.asList("action"), labels("<manifest><application><activity><intent-filter><act|"));
  }

  @Test
  public void manifestAttributesComeFromTheTagsStyleable() throws IOException {
    assertEquals(
        Arrays.asList("android:exported"),
        labels("<manifest><application><activity android:expo|"));
  }

  @Test
  public void manifestEnumValues() throws IOException {
    assertEquals(
        Arrays.asList("singleTop"),
        labels("<manifest><application><activity android:launchMode=\"singleT|"));
  }

  @Test
  public void permissionsAreProposed() throws IOException {
    List<String> labels = labels("<manifest><uses-permission android:name=\"android.permission.CAM|");
    assertEquals(Arrays.asList("android.permission.CAMERA"), labels);
  }

  @Test
  public void menuItemAttributes() throws IOException {
    assertEquals(Arrays.asList("android:title"), labels("<menu><item android:tit|"));
  }

  @Test
  public void drawableAttributesByTag() throws IOException {
    assertEquals(
        Arrays.asList("android:fillColor"), labels("<vector><path android:fillC|"));
    assertEquals(Arrays.asList("android:color"), labels("<shape><solid android:col|"));
  }

  @Test
  public void selectorItemHasStates() throws IOException {
    assertEquals(
        Arrays.asList("android:state_pressed"), labels("<selector><item android:state_pr|"));
  }

  @Test
  public void navigationKnowsItsTags() throws IOException {
    assertEquals(Arrays.asList("fragment"), labels("<navigation><frag|"));
    assertTrue(labels("<navigation><fragment android:na|").contains("android:name"));
  }
}
