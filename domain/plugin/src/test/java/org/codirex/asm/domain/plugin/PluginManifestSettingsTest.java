package org.codirex.asm.domain.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public final class PluginManifestSettingsTest {

  private static String json(String permissions, String settings) {
    return "{\"id\":\"com.example.set\",\"name\":\"Set\",\"version\":\"1.0.0\",\"permissions\":["
        + permissions
        + "],\"settings\":["
        + settings
        + "]}";
  }

  private static void refused(String settings, String part) {
    try {
      PluginManifest.parse(json("\"settings\"", settings));
      fail("should be refused: " + settings);
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains(part));
    }
  }

  @Test
  public void noSettingsMeansAnEmptyList() throws Exception {
    PluginManifest m =
        PluginManifest.parse("{\"id\":\"com.example.set\",\"name\":\"Set\",\"version\":\"1.0.0\"}");
    assertTrue(m.settings().isEmpty());
  }

  @Test
  public void allThreeTypesAreRead() throws Exception {
    PluginManifest m =
        PluginManifest.parse(
            json(
                "\"settings\"",
                "{\"key\":\"auto\",\"type\":\"boolean\",\"title\":\"Auto\",\"default\":true},"
                    + "{\"key\":\"name\",\"type\":\"string\",\"title\":\"Name\",\"summary\":\"Shown\"},"
                    + "{\"key\":\"mode\",\"type\":\"choice\",\"title\":\"Mode\",\"choices\":[\"a\",\"b\"],\"default\":\"b\"}"));
    assertEquals(3, m.settings().size());
    PluginSetting auto = m.settings().get(0);
    assertEquals(PluginSetting.Type.BOOLEAN, auto.type());
    assertTrue(auto.defaultBoolean());
    PluginSetting name = m.settings().get(1);
    assertEquals("", name.defaultValue());
    assertEquals("Shown", name.summary());
    PluginSetting mode = m.settings().get(2);
    assertEquals("b", mode.defaultValue());
    assertEquals(2, mode.choices().size());
  }

  @Test
  public void aSwitchDefaultsToOffAndAChoiceToItsFirstEntry() throws Exception {
    PluginManifest m =
        PluginManifest.parse(
            json(
                "\"settings\"",
                "{\"key\":\"x\",\"type\":\"boolean\",\"title\":\"X\"},"
                    + "{\"key\":\"y\",\"type\":\"choice\",\"title\":\"Y\",\"choices\":[\"one\",\"two\"]}"));
    assertFalse(m.settings().get(0).defaultBoolean());
    assertEquals("one", m.settings().get(1).defaultValue());
  }

  @Test
  public void settingsNeedThePermission() {
    try {
      PluginManifest.parse(json("", "{\"key\":\"x\",\"type\":\"boolean\",\"title\":\"X\"}"));
      fail("should be refused");
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("'settings' permission"));
    }
  }

  @Test
  public void badLinesAreRefused() {
    refused("{\"key\":\"1x\",\"type\":\"boolean\",\"title\":\"X\"}", "key");
    refused("{\"key\":\"x\",\"type\":\"slider\",\"title\":\"X\"}", "unknown type");
    refused("{\"key\":\"x\",\"type\":\"boolean\"}", "title");
    refused("{\"key\":\"x\",\"type\":\"choice\",\"title\":\"X\"}", "choices");
    refused("{\"key\":\"x\",\"type\":\"choice\",\"title\":\"X\",\"choices\":[\"a\",\"a\"]}", "twice");
    refused(
        "{\"key\":\"x\",\"type\":\"choice\",\"title\":\"X\",\"choices\":[\"a\"],\"default\":\"z\"}",
        "not one of its choices");
    refused("{\"key\":\"x\",\"type\":\"boolean\",\"title\":\"X\",\"default\":\"yes\"}", "true or false");
    refused("{\"key\":\"x\",\"type\":\"string\",\"title\":\"X\",\"choices\":[\"a\"]}", "not a choice");
    refused("\"text\"", "object");
  }

  @Test
  public void aKeyCannotBeUsedTwice() {
    refused(
        "{\"key\":\"x\",\"type\":\"boolean\",\"title\":\"A\"},{\"key\":\"x\",\"type\":\"boolean\",\"title\":\"B\"}",
        "share the key");
  }

  @Test
  public void thereIsALimit() {
    StringBuilder many = new StringBuilder();
    for (int i = 0; i <= PluginSetting.MAX_COUNT; i++) {
      if (i > 0) {
        many.append(',');
      }
      many.append("{\"key\":\"k").append(i).append("\",\"type\":\"boolean\",\"title\":\"T\"}");
    }
    refused(many.toString(), "more than");
  }
}
