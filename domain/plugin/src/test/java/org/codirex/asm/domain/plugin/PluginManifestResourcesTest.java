package org.codirex.asm.domain.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public final class PluginManifestResourcesTest {

  private static String json(String extra) {
    return "{\"id\":\"com.example.res\",\"name\":\"Res\",\"version\":\"1.0.0\"" + extra + "}";
  }

  private static void refused(String path) {
    try {
      PluginManifest.parse(json(",\"resources\":\"" + path + "\""));
      fail("should be refused: " + path);
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("resources"));
    }
  }

  @Test
  public void noResourcesMeansAnEmptyPath() throws Exception {
    assertEquals("", PluginManifest.parse(json("")).resources());
  }

  @Test
  public void anApkInsideThePackageIsAccepted() throws Exception {
    assertEquals("res/plugin.apk", PluginManifest.parse(json(",\"resources\":\"res/plugin.apk\"")).resources());
    assertEquals("R.APK", PluginManifest.parse(json(",\"resources\":\"R.APK\"")).resources());
  }

  @Test
  public void anythingElseIsRefused() {
    refused("plugin.zip");
    refused("../plugin.apk");
    refused("/plugin.apk");
    refused("a//plugin.apk");
    refused("folder/");
  }
}
