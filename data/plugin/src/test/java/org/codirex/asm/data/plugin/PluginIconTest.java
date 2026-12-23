package org.codirex.asm.data.plugin;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginManifest;
import org.codirex.asm.domain.plugin.PluginPermission;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class PluginIconTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private PluginStore store;
  private int counter;

  @Before
  public void setUp() {
    store = new PluginStore(new File(tmp.getRoot(), "plugins"));
  }

  private File pack(String iconField, String iconEntry, byte[] iconBytes) throws Exception {
    String json =
        "{\"id\":\"com.example.i" + (++counter) + "\",\"name\":\"I\",\"version\":\"1.0.0\""
            + (iconField == null ? "" : ",\"icon\":\"" + iconField + "\"") + "}";
    File file = new File(tmp.getRoot(), "p" + counter + ".asmext");
    try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
      out.putNextEntry(new ZipEntry("plugin.json"));
      out.write(json.getBytes(StandardCharsets.UTF_8));
      out.closeEntry();
      if (iconEntry != null) {
        out.putNextEntry(new ZipEntry(iconEntry));
        out.write(iconBytes);
        out.closeEntry();
      }
    }
    return file;
  }

  private static byte[] bytes(int n) {
    byte[] b = new byte[n];
    for (int i = 0; i < n; i++) {
      b[i] = (byte) (i * 7);
    }
    return b;
  }

  @Test
  public void theIconIsInstalledAndFound() throws Exception {
    byte[] icon = bytes(2000);
    File file = pack("res/icon.png", "res/icon.png", icon);
    PluginManifest manifest = store.inspect(file);
    assertArrayEquals(icon, store.iconOf(file, manifest));
    Set<PluginPermission> none = EnumSet.noneOf(PluginPermission.class);
    InstalledPlugin plugin = store.install(file, none, "file");
    File installed = plugin.iconFile();
    assertNotNull(installed);
    assertEquals(2000, installed.length());
    assertEquals(installed.getPath(), store.get(manifest.id()).iconFile().getPath());
  }

  @Test
  public void aPluginWithoutAnIconHasNone() throws Exception {
    File file = pack(null, null, null);
    PluginManifest manifest = store.inspect(file);
    assertNull(store.iconOf(file, manifest));
    assertNull(store.install(file, EnumSet.noneOf(PluginPermission.class), "file").iconFile());
  }

  @Test
  public void anIconThatIsNotInThePackageIsRefused() throws Exception {
    try {
      store.inspect(pack("icon.png", null, null));
      fail("a missing icon must be refused");
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("not in the plugin file"));
    }
  }

  @Test
  public void anIconThatIsTooBigIsRefused() throws Exception {
    try {
      store.inspect(pack("icon.png", "icon.png", bytes((int) PluginPackage.MAX_ICON_BYTES + 1)));
      fail("a big icon must be refused");
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains("icon is larger"));
    }
    // exactly the limit is fine
    store.inspect(pack("icon.png", "icon.png", bytes((int) PluginPackage.MAX_ICON_BYTES)));
  }
}
