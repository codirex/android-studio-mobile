package org.codirex.asm.domain.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.junit.Test;

public final class PluginVersionTest {

  private static PluginVersion v(String text) throws PluginException {
    return PluginVersion.parse(text);
  }

  @Test
  public void numbersAreComparedAsNumbers() throws Exception {
    assertTrue(v("1.10.0").compareTo(v("1.9.9")) > 0);
    assertTrue(v("2.0.0").compareTo(v("1.99.99")) > 0);
    assertEquals(0, v("1.2.3").compareTo(v("1.2.3")));
    assertEquals(v("1.2.3"), v("1.2.3"));
  }

  @Test
  public void aPreReleaseIsOlderThanItsRelease() throws Exception {
    assertTrue(v("1.0.0-beta1").compareTo(v("1.0.0")) < 0);
    assertTrue(v("1.0.0").compareTo(v("1.0.0-beta1")) > 0);
    assertTrue(v("1.0.0-beta2").compareTo(v("1.0.0-beta1")) > 0);
    assertEquals("1.0.0-beta1", v("1.0.0-beta1").toString());
  }

  @Test
  public void badTextIsRefused() {
    for (String bad : new String[] {"1", "1.2", "a.b.c", "1.2.3.4", "", "1.2.3-", "-1.0.0"}) {
      try {
        PluginVersion.parse(bad);
        fail("should be refused: " + bad);
      } catch (PluginException expected) {
        // fine
      }
    }
    try {
      PluginVersion.parse(null);
      fail("null");
    } catch (PluginException expected) {
      // fine
    }
  }
}
