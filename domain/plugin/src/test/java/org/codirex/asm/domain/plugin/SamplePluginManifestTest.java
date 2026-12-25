package org.codirex.asm.domain.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Test;

/** The sample plugin's plugin.json (samples/hello-plugin) must stay valid for the IDE's parser. */
public final class SamplePluginManifestTest {

  @Test
  public void theSampleManifestIsValid() throws Exception {
    File file = new File("../../samples/hello-plugin/plugin/plugin.json");
    assertTrue("run from the module folder: " + file.getAbsolutePath(), file.isFile());
    PluginManifest manifest =
        PluginManifest.parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
    assertEquals("com.example.hello", manifest.id());
    assertEquals("res/plugin.apk", manifest.resources());
    assertEquals(2, manifest.settings().size());
    assertTrue(manifest.permissions().contains(PluginPermission.PANELS));
    assertTrue(manifest.isCompatible());
  }
}
