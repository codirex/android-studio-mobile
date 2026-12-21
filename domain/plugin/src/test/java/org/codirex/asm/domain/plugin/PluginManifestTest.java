package org.codirex.asm.domain.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public final class PluginManifestTest {

  private static final String MINIMAL =
      "{\"id\":\"com.example.hello\",\"name\":\"Hello\",\"version\":\"1.2.3\","
          + "\"entry\":\"com.example.hello.HelloPlugin\"}";

  private static void refused(String json, String part) {
    try {
      PluginManifest.parse(json);
      fail("should be refused: " + json);
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains(part));
    }
  }

  @Test
  public void aMinimalManifestIsRead() throws Exception {
    PluginManifest m = PluginManifest.parse(MINIMAL);
    assertEquals("com.example.hello", m.id());
    assertEquals("Hello", m.name());
    assertEquals("1.2.3", m.version().toString());
    assertEquals(1, m.minApi());
    assertEquals("com.example.hello.HelloPlugin", m.entry());
    assertTrue(m.permissions().isEmpty());
    assertTrue(m.isCompatible());
  }

  @Test
  public void permissionsAndDataAreRead() throws Exception {
    PluginManifest m =
        PluginManifest.parse(
            "{\"id\":\"org.acme.lang\",\"name\":\"Lang\",\"version\":\"0.1.0\","
                + "\"permissions\":[\"languages\",\"themes\",\"terminal\"],"
                + "\"provides\":{\"grammars\":[\"g/languages.json\"],\"themes\":[\"t/dark.json\"]},"
                + "\"futureField\":42}");
    assertTrue(m.permissions().contains(PluginPermission.LANGUAGES));
    assertEquals(1, m.grammars().size());
    assertEquals("t/dark.json", m.themes().get(0));
    assertEquals(1, m.riskyPermissions().size());
    assertEquals(PluginPermission.TERMINAL, m.riskyPermissions().get(0));
    assertEquals("", m.entry());
  }

  @Test
  public void aNewerApiMakesThePluginIncompatible() throws Exception {
    PluginManifest m =
        PluginManifest.parse(
            "{\"id\":\"com.example.x\",\"name\":\"X\",\"version\":\"1.0.0\",\"minApi\":"
                + (PluginManifest.API_VERSION + 1) + "}");
    assertFalse(m.isCompatible());
  }

  @Test
  public void requiredFieldsAndFormatsAreChecked() {
    refused("{\"name\":\"X\",\"version\":\"1.0.0\"}", "no 'id'");
    refused("{\"id\":\"hello\",\"name\":\"X\",\"version\":\"1.0.0\"}", "id must look like");
    refused("{\"id\":\"Com.Example.X\",\"name\":\"X\",\"version\":\"1.0.0\"}", "id must look like");
    refused("{\"id\":\"com.example.x\",\"version\":\"1.0.0\"}", "no 'name'");
    refused("{\"id\":\"com.example.x\",\"name\":\"X\",\"version\":\"one\"}", "not a version");
    refused("{\"id\":\"com.example.x\",\"name\":\"X\",\"version\":\"1.0.0\",\"entry\":\"a b\"}", "not a class name");
    refused("{\"id\":\"com.example.x\",\"name\":\"X\",\"version\":\"1.0.0\",\"minApi\":0}", "minApi");
    refused("[1]", "must be a JSON object");
    refused("{not json", "not valid JSON");
    refused(null, "missing");
  }

  @Test
  public void anUnknownPermissionIsRefused() {
    refused(
        "{\"id\":\"com.example.x\",\"name\":\"X\",\"version\":\"1.0.0\",\"permissions\":[\"root\"]}",
        "unknown permission");
  }

  @Test
  public void dataNeedsItsPermission() {
    refused(
        "{\"id\":\"com.example.x\",\"name\":\"X\",\"version\":\"1.0.0\","
            + "\"provides\":{\"grammars\":[\"g.json\"]}}",
        "'languages' permission");
    refused(
        "{\"id\":\"com.example.x\",\"name\":\"X\",\"version\":\"1.0.0\","
            + "\"provides\":{\"themes\":[\"t.json\"]}}",
        "'themes' permission");
    refused(
        "{\"id\":\"com.example.x\",\"name\":\"X\",\"version\":\"1.0.0\","
            + "\"provides\":{\"templates\":[\"t/\"]}}",
        "'templates' permission");
  }

  @Test
  public void pathsCannotLeaveThePackage() {
    for (String bad : new String[] {"../x", "/etc/passwd", "a/../b", "a\\\\b", "", "a//b", "./a"}) {
      assertFalse(bad, PluginManifest.isSafeRelativePath(bad));
    }
    assertTrue(PluginManifest.isSafeRelativePath("templates/java/"));
    assertTrue(PluginManifest.isSafeRelativePath("g/languages.json"));
    refused(
        "{\"id\":\"com.example.x\",\"name\":\"X\",\"version\":\"1.0.0\",\"permissions\":[\"themes\"],"
            + "\"provides\":{\"themes\":[\"../../secret\"]}}",
        "not a path inside the plugin");
  }

  @Test
  public void aHugeManifestIsRefused() {
    StringBuilder big = new StringBuilder(MINIMAL.substring(0, MINIMAL.length() - 1));
    big.append(",\"description\":\"");
    for (int i = 0; i < PluginManifest.MAX_BYTES; i++) {
      big.append('a');
    }
    big.append("\"}");
    refused(big.toString(), "larger than");
  }
}
