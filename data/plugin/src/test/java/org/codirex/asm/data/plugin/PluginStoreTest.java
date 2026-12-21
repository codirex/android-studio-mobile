package org.codirex.asm.data.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

public final class PluginStoreTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private File root;
  private PluginStore store;

  @Before
  public void setUp() {
    root = new File(tmp.getRoot(), "plugins");
    store = new PluginStore(root);
  }

  private static String manifest(String id, String version, String extra) {
    return "{\"id\":\"" + id + "\",\"name\":\"Name " + id + "\",\"version\":\"" + version + "\"" + extra + "}";
  }

  private File zip(String name, Map<String, String> files) throws IOException {
    File file = new File(tmp.getRoot(), name);
    try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
      for (Map.Entry<String, String> entry : files.entrySet()) {
        out.putNextEntry(new ZipEntry(entry.getKey()));
        out.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
      }
    }
    return file;
  }

  private static Map<String, String> files(String... pairs) {
    Map<String, String> map = new LinkedHashMap<>();
    for (int i = 0; i < pairs.length; i += 2) {
      map.put(pairs[i], pairs[i + 1]);
    }
    return map;
  }

  private static Set<PluginPermission> perms(PluginPermission... p) {
    Set<PluginPermission> set = EnumSet.noneOf(PluginPermission.class);
    for (PluginPermission permission : p) {
      set.add(permission);
    }
    return set;
  }

  private File code(String id, String version) throws IOException {
    return zip(
        id + version + ".asmext",
        files(
            "plugin.json",
            manifest(id, version, ",\"entry\":\"x.Main\",\"permissions\":[\"commands\",\"terminal\"]"),
            "classes.dex",
            "dex-" + version));
  }

  private static void refused(PluginStore store, File file, Set<PluginPermission> ok, String part) throws Exception {
    try {
      store.install(file, ok, "file");
      fail("should be refused");
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains(part));
    }
  }

  @Test
  public void aPluginIsInstalledWithItsStateAndAReadOnlyDex() throws Exception {
    InstalledPlugin p =
        store.install(code("com.example.a", "1.0.0"), perms(PluginPermission.COMMANDS, PluginPermission.TERMINAL), "catalog");
    assertEquals("com.example.a", p.manifest().id());
    assertTrue(p.enabled());
    assertEquals("catalog", p.source());
    assertTrue(p.allows(PluginPermission.TERMINAL));
    assertEquals(0, p.crashes());
    File dex = p.dexFile();
    assertNotNull(dex);
    // Check the permission bits, not canWrite(): a test run as root can write anything.
    assertFalse(
        "the code must be read-only (Android 14)",
        Files.getPosixFilePermissions(dex.toPath())
            .contains(java.nio.file.attribute.PosixFilePermission.OWNER_WRITE));
    assertEquals("dex-1.0.0", new String(Files.readAllBytes(dex.toPath()), StandardCharsets.UTF_8));
    assertEquals(1, store.installed().size());
    assertEquals(1, root.list().length);
  }

  @Test
  public void aPluginWithOnlyDataHasNoCode() throws Exception {
    File f =
        zip(
            "d.asmext",
            files(
                "plugin.json",
                manifest("com.example.data", "0.1.0", ",\"permissions\":[\"themes\"],\"provides\":{\"themes\":[\"t/dark.json\"]}"),
                "t/dark.json",
                "{}"));
    InstalledPlugin p = store.install(f, perms(PluginPermission.THEMES), "file");
    assertNull(p.dexFile());
    assertTrue(new File(p.directory(), "t/dark.json").isFile());
  }

  @Test
  public void everythingTheManifestAsksForMustBeApproved() throws Exception {
    refused(store, code("com.example.a", "1.0.0"), perms(PluginPermission.COMMANDS), "'terminal' was not approved");
    assertTrue(store.installed().isEmpty());
    assertFalse(root.exists() && root.list().length > 0);
  }

  @Test
  public void anApprovalOfMoreGrantsNothingExtra() throws Exception {
    InstalledPlugin p =
        store.install(
            code("com.example.a", "1.0.0"),
            perms(PluginPermission.COMMANDS, PluginPermission.TERMINAL, PluginPermission.NETWORK),
            "file");
    assertFalse(p.allows(PluginPermission.NETWORK));
    assertEquals(2, p.approved().size());
  }

  @Test
  public void aPluginNeedingANewerApiIsRefused() throws Exception {
    File f = zip("n.asmext", files("plugin.json", manifest("com.example.n", "1.0.0", ",\"minApi\":" + (PluginManifest.API_VERSION + 1))));
    refused(store, f, perms(), "needs plugin API");
  }

  @Test
  public void reinstallingReplacesTheFilesAndKeepsTheSwitch() throws Exception {
    Set<PluginPermission> ok = perms(PluginPermission.COMMANDS, PluginPermission.TERMINAL);
    store.install(code("com.example.a", "1.0.0"), ok, "file");
    store.setEnabled("com.example.a", false);
    InstalledPlugin p = store.install(code("com.example.a", "2.0.0"), ok, "catalog");
    assertEquals("2.0.0", p.manifest().version().toString());
    assertFalse("a switched-off plugin stays off after an update", p.enabled());
    assertEquals("dex-2.0.0", new String(Files.readAllBytes(p.dexFile().toPath()), StandardCharsets.UTF_8));
    assertEquals(1, root.list().length);
  }

  @Test
  public void aBrokenUpdateLeavesTheOldVersion() throws Exception {
    Set<PluginPermission> ok = perms(PluginPermission.COMMANDS, PluginPermission.TERMINAL);
    store.install(code("com.example.a", "1.0.0"), ok, "file");
    File bad = zip("bad.asmext", files("plugin.json", manifest("com.example.a", "2.0.0", ",\"entry\":\"x.Main\"")));
    refused(store, bad, ok, "no classes.dex");
    assertEquals("1.0.0", store.get("com.example.a").manifest().version().toString());
    assertEquals(1, root.list().length);
  }

  @Test
  public void crashesAreCountedAndSwitchingOnClearsThem() throws Exception {
    store.install(code("com.example.a", "1.0.0"), perms(PluginPermission.COMMANDS, PluginPermission.TERMINAL), "file");
    assertEquals(1, store.recordCrash("com.example.a"));
    assertEquals(2, store.recordCrash("com.example.a"));
    assertEquals(2, store.get("com.example.a").crashes());
    store.setEnabled("com.example.a", false);
    assertEquals(2, store.get("com.example.a").crashes());
    store.setEnabled("com.example.a", true);
    assertEquals(0, store.get("com.example.a").crashes());
  }

  @Test
  public void uninstallRemovesEverything() throws Exception {
    store.install(code("com.example.a", "1.0.0"), perms(PluginPermission.COMMANDS, PluginPermission.TERMINAL), "file");
    store.uninstall("com.example.a");
    assertNull(store.get("com.example.a"));
    assertEquals(0, root.list().length);
    store.uninstall("com.example.a"); // not there: nothing happens
  }

  @Test
  public void installedPluginsAreSortedByNameAndBrokenFoldersSkipped() throws Exception {
    store.install(zip("b.asmext", files("plugin.json", manifest("com.example.zeta", "1.0.0", ""))), perms(), "file");
    store.install(zip("a.asmext", files("plugin.json", manifest("com.example.alpha", "1.0.0", ""))), perms(), "file");
    File broken = new File(root, "com.example.broken");
    assertTrue(broken.mkdirs());
    Files.write(new File(broken, "plugin.json").toPath(), "{nope".getBytes(StandardCharsets.UTF_8));
    File stray = new File(root, "com.example.other");
    assertTrue(stray.mkdirs());
    Files.write(
        new File(stray, "plugin.json").toPath(),
        manifest("com.example.different", "1.0.0", "").getBytes(StandardCharsets.UTF_8));
    List<InstalledPlugin> list = store.installed();
    assertEquals(2, list.size());
    assertEquals("com.example.alpha", list.get(0).manifest().id());
    assertEquals("com.example.zeta", list.get(1).manifest().id());
  }

  @Test
  public void unsafeAndMalformedPackagesAreRefused() throws Exception {
    refused(store, zip("s1.asmext", files("plugin.json", manifest("com.example.s", "1.0.0", ""), "../evil", "x")), perms(), "unsafe path");
    refused(store, zip("s2.asmext", files("plugin.json", manifest("com.example.s", "1.0.0", ""), "/abs", "x")), perms(), "unsafe path");
    refused(store, zip("s3.asmext", files("readme.txt", "no manifest")), perms(), "no plugin.json");
    refused(store, zip("s4.asmext", files("plugin.json", manifest("com.example.s", "1.0.0", ",\"permissions\":[\"themes\"],\"provides\":{\"themes\":[\"t.json\"]}"))), perms(PluginPermission.THEMES), "not in the plugin file");
    refused(store, zip("s5.asmext", files("plugin.json", manifest("com.example.s", "1.0.0", ""), "classes.dex", "x")), perms(), "names no entry class");
    File notZip = new File(tmp.getRoot(), "n.asmext");
    Files.write(notZip.toPath(), "not a zip".getBytes(StandardCharsets.UTF_8));
    refused(store, notZip, perms(), "not a valid ZIP");
    assertTrue(store.installed().isEmpty());
    assertFalse(new File(tmp.getRoot(), "evil").exists());
  }

  @Test
  public void aDirectoryEntryAsFolderOfTemplatesIsAccepted() throws Exception {
    File f =
        zip(
            "t.asmext",
            files(
                "plugin.json",
                manifest("com.example.t", "1.0.0", ",\"permissions\":[\"templates\"],\"provides\":{\"templates\":[\"tpl/java/\"]}"),
                "tpl/java/template.json",
                "{}"));
    InstalledPlugin p = store.install(f, perms(PluginPermission.TEMPLATES), "file");
    assertTrue(new File(p.directory(), "tpl/java/template.json").isFile());
  }

  @Test
  public void theLimitsStopABigOrCrowdedPackage() throws Exception {
    PluginStore small = new PluginStore(root, new PluginPackage.Limits(1 << 20, 1000, 3));
    Map<String, String> big = files("plugin.json", manifest("com.example.big", "1.0.0", ""));
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < 5000; i++) {
      text.append('x');
    }
    big.put("data.txt", text.toString());
    refused(small, zip("big.asmext", big), perms(), "unpacks to more than");
    Map<String, String> many = files("plugin.json", manifest("com.example.many", "1.0.0", ""));
    many.put("a", "1");
    many.put("b", "1");
    many.put("c", "1");
    refused(small, zip("many.asmext", many), perms(), "more than 3 entries");
    PluginStore tiny = new PluginStore(root, new PluginPackage.Limits(10, 1 << 20, 100));
    refused(tiny, code("com.example.a", "1.0.0"), perms(PluginPermission.COMMANDS, PluginPermission.TERMINAL), "larger than");
  }

  @Test
  public void theChecksumOfAFileIsComparedWithTheCatalog() throws Exception {
    File f = zip("h.asmext", files("plugin.json", manifest("com.example.h", "1.0.0", "")));
    String hash = Hashes.sha256(f);
    assertEquals(64, hash.length());
    Hashes.verify(f, hash);
    Hashes.verify(f, hash.toUpperCase());
    try {
      Hashes.verify(f, "0000000000000000000000000000000000000000000000000000000000000000");
      fail("a different hash must be refused");
    } catch (PluginException expected) {
      assertTrue(expected.getMessage().contains("checksum"));
    }
  }
}
