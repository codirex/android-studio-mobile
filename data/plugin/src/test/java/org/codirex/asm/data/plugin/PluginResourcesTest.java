package org.codirex.asm.data.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginPermission;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class PluginResourcesTest {

  private static final String CONFIGURABLE = PluginHostTest.class.getName() + "$Configurable";

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private PluginHostTest.Fake fake;
  private PluginStore store;
  private PluginHost host;
  private int counter;

  @Before
  public void setUp() {
    fake = new PluginHostTest.Fake();
    store = new PluginStore(new File(tmp.getRoot(), "plugins"));
    host =
        new PluginHost(
            store,
            fake,
            new File(tmp.getRoot(), "work"),
            (dex, work, parent) -> PluginResourcesTest.class.getClassLoader(),
            PluginResourcesTest.class.getClassLoader());
    PluginHostTest.onLoadBody = null;
  }

  private File zip(String resourcesField, boolean withApk) throws Exception {
    String id = "com.example.r" + (++counter);
    String json =
        "{\"id\":\"" + id + "\",\"name\":\"R\",\"version\":\"1.0.0\",\"entry\":\"" + CONFIGURABLE + "\""
            + resourcesField + "}";
    File file = new File(tmp.getRoot(), id + ".asmext");
    try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
      out.putNextEntry(new ZipEntry("plugin.json"));
      out.write(json.getBytes(StandardCharsets.UTF_8));
      out.closeEntry();
      out.putNextEntry(new ZipEntry("classes.dex"));
      out.write(new byte[] {1, 2, 3});
      out.closeEntry();
      if (withApk) {
        out.putNextEntry(new ZipEntry("res/plugin.apk"));
        out.write(new byte[] {9, 9, 9});
        out.closeEntry();
      }
    }
    return file;
  }

  private InstalledPlugin install(String resourcesField, boolean withApk) throws Exception {
    return store.install(zip(resourcesField, withApk), EnumSet.noneOf(PluginPermission.class), "file");
  }

  @Test
  public void aManifestNamingMissingResourcesIsRefused() throws Exception {
    try {
      PluginPackage.inspect(zip(",\"resources\":\"res/plugin.apk\"", false), PluginPackage.Limits.DEFAULT);
      fail("should be refused");
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("not in the plugin file"));
    }
  }

  @Test
  public void theResourcesFileIsUnpackedAndFound() throws Exception {
    InstalledPlugin p = install(",\"resources\":\"res/plugin.apk\"", true);
    File apk = p.resourcesFile();
    assertNotNull(apk);
    assertEquals("plugin.apk", apk.getName());
    assertEquals(3, apk.length());
  }

  @Test
  public void aPluginWithoutResourcesHasNoResourcesFile() throws Exception {
    assertNull(install("", false).resourcesFile());
  }

  @Test
  public void thePluginContextIsMadeFromTheResourcesAndTheCodeLoader() throws Exception {
    final Object[] seen = new Object[1];
    PluginHostTest.onLoadBody = c -> seen[0] = c.pluginContext();
    InstalledPlugin p = install(",\"resources\":\"res/plugin.apk\"", true);
    host.load(p);
    assertNull("the fake host returns no context", seen[0]);
    assertEquals(p.resourcesFile(), fake.lastResources);
    assertEquals(PluginResourcesTest.class.getClassLoader(), fake.lastLoader);
  }

  @Test
  public void withoutResourcesThePluginContextSaysSo() throws Exception {
    final String[] message = new String[1];
    PluginHostTest.onLoadBody =
        c -> {
          try {
            c.pluginContext();
          } catch (IllegalStateException e) {
            message[0] = e.getMessage();
          }
        };
    host.load(install("", false));
    assertNotNull(message[0]);
    assertTrue(message[0], message[0].contains("has no resources"));
  }

  @Test
  public void aResourcesFileTheHostCannotReadIsReportedClearly() throws Exception {
    fake.resourcesFail = true;
    final String[] message = new String[1];
    PluginHostTest.onLoadBody =
        c -> {
          try {
            c.pluginContext();
          } catch (IllegalStateException e) {
            message[0] = e.getMessage();
          }
        };
    host.load(install(",\"resources\":\"res/plugin.apk\"", true));
    assertNotNull(message[0]);
    assertTrue(message[0], message[0].contains("cannot load the resources"));
  }
}
