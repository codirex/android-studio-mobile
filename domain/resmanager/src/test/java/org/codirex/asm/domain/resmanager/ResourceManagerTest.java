package org.codirex.asm.domain.resmanager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ResourceManagerTest {

  @Rule public TemporaryFolder tmp = new TemporaryFolder();
  private File root;

  private static final String HEADER = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n";

  @Before
  public void setUp() throws IOException {
    root = tmp.newFolder("p");
    put("app/src/main/res/values/strings.xml", HEADER
        + "<resources>\n"
        + "    <!-- <string name=\"ghost\">no</string> -->\n"
        + "    <string name=\"app_name\">My App</string>\n"
        + "    <string name=\"hello\">It\\'s &amp; <b>bold</b></string>\n"
        + "    <string name=\"plain\">Line\\nTwo</string>\n"
        + "    <string name=\"code\" translatable=\"false\">X1</string>\n"
        + "    <string name=\"empty\"/>\n"
        + "</resources>\n");
    put("app/src/main/res/values-ar/strings.xml", HEADER
        + "<resources>\n    <string name=\"app_name\">تطبيقي</string>\n</resources>\n");
    put("app/src/main/res/values-fr/strings.xml", HEADER
        + "<resources>\n    <string name=\"app_name\">Mon app</string>\n    <string name=\"plain\">Ligne</string>\n</resources>\n");
    put("app/src/main/res/values/colors.xml", HEADER
        + "<resources>\n    <color name=\"brand\">#3DDC84</color>\n    <item name=\"gap\" type=\"dimen\">8dp</item>\n</resources>\n");
    put("app/build/generated/res/values/strings.xml", HEADER + "<resources><string name=\"built\">x</string></resources>");
  }

  private void put(String path, String text) throws IOException {
    File f = new File(root, path);
    f.getParentFile().mkdirs();
    Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
  }

  private String get(String path) throws IOException {
    return new String(Files.readAllBytes(new File(root, path).toPath()), StandardCharsets.UTF_8);
  }

  private ResourceTable.Row row(ResourceTable t, String type, String name) {
    for (ResourceTable.Row r : t.rows()) {
      if (r.type().equals(type) && r.name().equals(name)) {
        return r;
      }
    }
    return null;
  }

  @Test
  public void readsValuesSkipsCommentsAndBuildOutput() {
    ResourceTable t = ResourceTable.scan(root);
    assertNull(row(t, "string", "ghost"));
    assertNull(row(t, "string", "built"));
    assertEquals("My App", row(t, "string", "app_name").base().value());
    assertEquals("Mon app", row(t, "string", "app_name").get("fr").value());
    assertEquals("#3DDC84", row(t, "color", "brand").base().value());
    assertEquals("8dp", row(t, "dimen", "gap").base().value());
    assertEquals(4, row(t, "string", "app_name").base().line());
  }

  @Test
  public void resolvesEscapesAndKeepsMarkup() {
    ResourceTable t = ResourceTable.scan(root);
    ResourceEntry hello = row(t, "string", "hello").base();
    assertTrue(hello.rich());
    assertEquals("It\\'s &amp; <b>bold</b>", hello.value());
    assertEquals("Line\nTwo", row(t, "string", "plain").base().value());
  }

  @Test
  public void findsMissingTranslations() {
    ResourceTable t = ResourceTable.scan(root);
    assertEquals(2, t.locales("app/src/main/res").size());
    List<String> missing = row(t, "string", "hello").missing(t);
    assertEquals(2, missing.size());
    assertEquals("ar", row(t, "string", "plain").missing(t).get(0));
    assertTrue(row(t, "string", "code").missing(t).isEmpty());
    assertTrue(row(t, "string", "app_name").missing(t).isEmpty());
    assertTrue(row(t, "color", "brand").missing(t).isEmpty());
  }

  @Test
  public void filtersByTypeNameAndValue() {
    ResourceTable t = ResourceTable.scan(root);
    assertEquals(1, t.filter("color", "").size());
    assertEquals(1, t.filter(null, "3ddc").size());
    assertEquals(1, t.filter("string", "تطبيقي").size());
  }

  @Test
  public void setKeepsEverythingElseAndEscapes() throws IOException {
    ResourceTable t = ResourceTable.scan(root);
    String before = get("app/src/main/res/values/strings.xml");
    String path = ResourceEditor.set(root, row(t, "string", "app_name").base(), "Bob's <App> & \"co\"\nnew");
    assertEquals("app/src/main/res/values/strings.xml", path);
    String after = get(path);
    assertTrue(after.contains("<string name=\"app_name\">Bob\\'s &lt;App> &amp; \\\"co\\\"\\nnew</string>"));
    assertTrue(after.contains("<!-- <string name=\"ghost\">"));
    assertEquals(before.split("\n").length, after.split("\n").length);
    assertEquals("Bob's <App> & \"co\"\nnew", row(ResourceTable.scan(root), "string", "app_name").base().value());
  }

  @Test
  public void setOnSelfClosingAndItemAndRich() throws IOException {
    ResourceTable t = ResourceTable.scan(root);
    ResourceEditor.set(root, row(t, "string", "empty").base(), "now full");
    ResourceEditor.set(root, row(t, "dimen", "gap").base(), "16dp");
    ResourceEditor.set(root, row(t, "string", "hello").base(), "Hi <i>you</i>");
    String text = get("app/src/main/res/values/strings.xml");
    assertTrue(text, text.contains("<string name=\"empty\">now full</string>"));
    assertTrue(text.contains("<string name=\"hello\">Hi <i>you</i></string>"));
    assertTrue(get("app/src/main/res/values/colors.xml").contains("<item name=\"gap\" type=\"dimen\">16dp</item>"));
  }

  @Test
  public void addInsertsBeforeClosingTagAndCreatesFiles() throws IOException {
    String res = "app/src/main/res";
    assertEquals(res + "/values-ar/strings.xml", ResourceEditor.add(root, res, "ar", "string", "hello", "مرحبا", true));
    assertNull(ResourceEditor.add(root, res, "ar", "string", "hello", "again", true));
    String ar = get(res + "/values-ar/strings.xml");
    assertTrue(ar, ar.contains("    <string name=\"hello\">مرحبا</string>\n</resources>"));
    assertNotNull(ResourceEditor.add(root, res, "", "integer", "max_items", "5", true));
    String ints = get(res + "/values/integers.xml");
    assertTrue(ints.contains("<resources>\n    <integer name=\"max_items\">5</integer>\n</resources>"));
    assertEquals(res + "/values-de/strings.xml", ResourceEditor.add(root, res, "de", "string", "x", "y", false));
    assertTrue(get(res + "/values-de/strings.xml").contains("translatable=\"false\""));
  }

  @Test(expected = IOException.class)
  public void addRejectsBadNames() throws IOException {
    ResourceEditor.add(root, "app/src/main/res", "", "string", "1bad name", "v", true);
  }

  @Test
  public void removeDropsTheWholeLine() throws IOException {
    ResourceTable t = ResourceTable.scan(root);
    String path = ResourceEditor.remove(root, row(t, "string", "plain").base());
    String text = get(path);
    assertFalse(text.contains("plain"));
    assertTrue(text.contains("    <string name=\"code\""));
    assertFalse(text.contains("\n\n"));
  }

  @Test
  public void applySetsAddsAndClearsTranslations() throws IOException {
    ResourceTable t = ResourceTable.scan(root);
    ResourceTable.Row r = row(t, "string", "plain");
    List<String> written = new ArrayList<>();
    ResourceEditor.apply(root, r, "ar", "سطر", written);
    ResourceEditor.apply(root, r, "fr", "", written);
    ResourceEditor.apply(root, r, "", "Line", written);
    ResourceTable after = ResourceTable.scan(root);
    assertEquals("سطر", row(after, "string", "plain").get("ar").value());
    assertNull(row(after, "string", "plain").get("fr"));
    assertEquals("Line", row(after, "string", "plain").base().value());
    assertEquals(3, written.size());
  }

  @Test
  public void validNames() {
    assertTrue(ResourceEditor.validName("a_b.c1"));
    assertFalse(ResourceEditor.validName("1a"));
    assertFalse(ResourceEditor.validName("a b"));
    assertFalse(ResourceEditor.validName(""));
  }
}
