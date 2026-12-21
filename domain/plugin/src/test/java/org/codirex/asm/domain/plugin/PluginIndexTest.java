package org.codirex.asm.domain.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public final class PluginIndexTest {

  private static final String HASH =
      "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

  private static String entry(String id, String version, String url, String hash) {
    return "{\"id\":\"" + id + "\",\"name\":\"N\",\"version\":\"" + version + "\",\"url\":\"" + url
        + "\",\"sha256\":\"" + hash + "\",\"size\":1234}";
  }

  private static void refused(String json, String part) {
    try {
      PluginIndex.parse(json);
      fail("should be refused");
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains(part));
    }
  }

  @Test
  public void anIndexIsReadAndTheNewestVersionIsFound() throws Exception {
    PluginIndex index =
        PluginIndex.parse(
            "{\"plugins\":["
                + entry("com.example.a", "1.0.0", "https://h/a1.asmext", HASH) + ","
                + entry("com.example.a", "1.2.0", "https://h/a2.asmext", HASH.toUpperCase()) + ","
                + entry("com.example.b", "0.1.0", "https://h/b.asmext", HASH) + "]}");
    assertEquals(3, index.entries().size());
    assertEquals("1.2.0", index.find("com.example.a").version().toString());
    assertEquals(HASH, index.find("com.example.a").sha256());
    assertEquals(1234, index.find("com.example.b").size());
    assertNull(index.find("com.example.none"));
  }

  @Test
  public void anEntryNeedingANewerApiIsMarked() throws Exception {
    PluginIndex index =
        PluginIndex.parse(
            "{\"plugins\":[{\"id\":\"com.example.a\",\"name\":\"N\",\"version\":\"1.0.0\","
                + "\"url\":\"https://h/a\",\"sha256\":\"" + HASH + "\",\"minApi\":"
                + (PluginManifest.API_VERSION + 1) + "}]}");
    assertFalse(index.entries().get(0).isCompatible());
  }

  @Test
  public void unsafeOrBrokenEntriesAreRefused() {
    refused("{\"plugins\":[" + entry("com.example.a", "1.0.0", "http://h/a", HASH) + "]}", "https");
    refused("{\"plugins\":[" + entry("com.example.a", "1.0.0", "https://h/a", "abc") + "]}", "64 hex");
    refused("{\"plugins\":[" + entry("Bad", "1.0.0", "https://h/a", HASH) + "]}", "bad id");
    refused("{\"plugins\":[" + entry("com.example.a", "x", "https://h/a", HASH) + "]}", "not a version");
    refused(
        "{\"plugins\":[" + entry("com.example.a", "1.0.0", "https://h/a", HASH) + ","
            + entry("com.example.a", "1.0.0", "https://h/b", HASH) + "]}",
        "twice");
    refused("{\"plugins\":5}", "no 'plugins' list");
    refused("[]", "no 'plugins' list");
    refused("nonsense", "not valid JSON");
    refused(null, "missing");
  }
}
