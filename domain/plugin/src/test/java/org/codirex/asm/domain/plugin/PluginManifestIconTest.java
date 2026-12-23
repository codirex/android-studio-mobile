package org.codirex.asm.domain.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public final class PluginManifestIconTest {

  private static String json(String extra) {
    return "{\"id\":\"com.example.icon\",\"name\":\"Icon\",\"version\":\"1.0.0\"" + extra + "}";
  }

  private static void refused(String extra, String part) {
    try {
      PluginManifest.parse(json(extra));
      fail("should be refused: " + extra);
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains(part));
    }
  }

  @Test
  public void noIconMeansAnEmptyPath() throws Exception {
    assertEquals("", PluginManifest.parse(json("")).icon());
  }

  @Test
  public void anImageInsideThePackageIsAccepted() throws Exception {
    assertEquals("res/icon.png", PluginManifest.parse(json(",\"icon\":\"res/icon.png\"")).icon());
    assertEquals("a.WEBP", PluginManifest.parse(json(",\"icon\":\"a.WEBP\"")).icon());
    assertEquals("a.jpeg", PluginManifest.parse(json(",\"icon\":\"a.jpeg\"")).icon());
  }

  @Test
  public void aPathOutsideThePackageOrAFolderIsRefused() {
    refused(",\"icon\":\"../icon.png\"", "not a file inside the plugin");
    refused(",\"icon\":\"/icon.png\"", "not a file inside the plugin");
    refused(",\"icon\":\"images/\"", "not a file inside the plugin");
  }

  @Test
  public void aFileThatIsNotAnImageIsRefused() {
    refused(",\"icon\":\"icon.svg\"", "PNG, WebP or JPEG");
    refused(",\"icon\":\"classes.dex\"", "PNG, WebP or JPEG");
  }
}
