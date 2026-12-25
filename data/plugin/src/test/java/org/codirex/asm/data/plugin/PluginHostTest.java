package org.codirex.asm.data.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginPermission;
import org.codirex.asm.plugin.api.AsmPlugin;
import org.codirex.asm.plugin.api.PanelFactory;
import org.codirex.asm.plugin.api.PluginContext;
import org.codirex.asm.plugin.api.Registration;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class PluginHostTest {

  // ---- plugins under test, loaded by name; what they do is set per test

  interface Body {
    void run(PluginContext context) throws Exception;
  }

  static volatile Body onLoadBody;
  static volatile boolean unloaded;
  static volatile int loads;

  public static final class Configurable implements AsmPlugin {
    @Override
    public void onLoad(PluginContext context) throws Exception {
      loads++;
      if (onLoadBody != null) {
        onLoadBody.run(context);
      }
    }

    @Override
    public void onUnload() {
      unloaded = true;
    }
  }

  public static final class NotAPlugin {}

  // ---- a fake IDE

  static final class Fake implements HostServices {
    final Map<String, Runnable> commands = new HashMap<>();
    final Map<String, PanelFactory> panels = new HashMap<>();
    final List<Consumer<String>> fileSaved = new ArrayList<>();
    final List<String> logs = new ArrayList<>();
    final List<String> disabled = new ArrayList<>();
    final List<String> written = new ArrayList<>();
    String text = "text";
    File lastResources;
    ClassLoader lastLoader;
    boolean resourcesFail;
    String path = "src/A.java";

    @Override
    public Context applicationContext() {
      return null;
    }

    @Override
    public SharedPreferences preferences(String pluginId) {
      return null;
    }

    @Override
    public Executor background() {
      return Runnable::run;
    }

    @Override
    public void runOnMainThread(Runnable action) {
      action.run();
    }

    @Override
    public void log(String pluginId, String message) {
      logs.add(pluginId + ": " + message);
    }

    @Override
    public Registration addCommand(String pluginId, String commandId, String title, Runnable action) {
      final String key = pluginId + "/" + commandId;
      commands.put(key, action);
      return () -> commands.remove(key);
    }

    @Override
    public String currentPath() {
      return path;
    }

    @Override
    public String currentText() {
      return text;
    }

    @Override
    public void replaceCurrentText(String t) {
      text = t;
    }

    @Override
    public void openFile(String relativePath) {
      path = relativePath;
    }

    @Override
    public File projectRoot() {
      return new File("/project");
    }

    @Override
    public void writeProjectFile(String relativePath, String t) {
      written.add(relativePath);
    }

    @Override
    public Registration onProjectOpened(Consumer<File> listener) {
      return () -> {};
    }

    @Override
    public Registration onProjectClosed(Runnable listener) {
      return () -> {};
    }

    @Override
    public Registration onFileSaved(final Consumer<String> listener) {
      fileSaved.add(listener);
      return () -> fileSaved.remove(listener);
    }

    @Override
    public Registration onBuildFinished(Consumer<Boolean> listener) {
      return () -> {};
    }

    @Override
    public Registration addPanel(String pluginId, String panelId, String title, PanelFactory factory) {
      final String key = pluginId + "/" + panelId;
      panels.put(key, factory);
      return () -> panels.remove(key);
    }

    @Override
    public Context resourceContext(String pluginId, File resourcesApk, ClassLoader loader)
        throws IOException {
      if (resourcesFail) {
        throw new IOException("not an APK");
      }
      lastResources = resourcesApk;
      lastLoader = loader;
      return null;
    }

    @Override
    public void pluginDisabled(String pluginId, String reason) {
      disabled.add(pluginId + ": " + reason);
    }
  }

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private Fake fake;
  private PluginStore store;
  private PluginHost host;
  private int counter;

  @Before
  public void setUp() {
    fake = new Fake();
    store = new PluginStore(new File(tmp.getRoot(), "plugins"));
    host =
        new PluginHost(
            store,
            fake,
            new File(tmp.getRoot(), "work"),
            (dex, work, parent) -> PluginHostTest.class.getClassLoader(),
            PluginHostTest.class.getClassLoader());
    onLoadBody = null;
    unloaded = false;
    loads = 0;
  }

  private static Set<PluginPermission> perms(String... ids) {
    Set<PluginPermission> set = EnumSet.noneOf(PluginPermission.class);
    for (String id : ids) {
      set.add(PluginPermission.forId(id));
    }
    return set;
  }

  private InstalledPlugin install(String entry, String... permissionIds) throws Exception {
    String id = "com.example.p" + (++counter);
    StringBuilder list = new StringBuilder();
    for (String p : permissionIds) {
      list.append(list.length() == 0 ? "" : ",").append('"').append(p).append('"');
    }
    String json =
        "{\"id\":\"" + id + "\",\"name\":\"P" + counter + "\",\"version\":\"1.0.0\""
            + (entry == null ? "" : ",\"entry\":\"" + entry + "\"")
            + ",\"permissions\":[" + list + "]}";
    File file = new File(tmp.getRoot(), id + ".asmext");
    try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
      out.putNextEntry(new ZipEntry("plugin.json"));
      out.write(json.getBytes(StandardCharsets.UTF_8));
      out.closeEntry();
      if (entry != null) {
        out.putNextEntry(new ZipEntry("classes.dex"));
        out.write(new byte[] {1, 2, 3});
        out.closeEntry();
      }
    }
    return store.install(file, perms(permissionIds), "file");
  }

  private static final String CONFIGURABLE = PluginHostTest.class.getName() + "$Configurable";

  private static void failsWith(PluginHost host, InstalledPlugin plugin, String part) {
    try {
      host.load(plugin);
      fail("should not start");
    } catch (PluginException e) {
      assertTrue(e.getMessage(), e.getMessage().contains(part));
    }
  }

  // ---- tests

  @Test
  public void aPluginRegistersACommandAndIsStoppedCleanly() throws Exception {
    final int[] ran = {0};
    onLoadBody = c -> c.commands().register("hello", "Say hello", () -> ran[0]++);
    InstalledPlugin p = install(CONFIGURABLE, "commands");
    host.load(p);
    assertTrue(host.isRunning(p.manifest().id()));
    Runnable command = fake.commands.get(p.manifest().id() + "/hello");
    assertNotNull(command);
    command.run();
    assertEquals(1, ran[0]);
    host.unload(p.manifest().id());
    assertTrue("onUnload was called", unloaded);
    assertFalse(host.isRunning(p.manifest().id()));
    assertTrue("what it registered is taken back", fake.commands.isEmpty());
  }

  @Test
  public void aCallWithoutTheApprovedPermissionIsRefused() throws Exception {
    final SecurityException[] seen = new SecurityException[1];
    onLoadBody =
        c -> {
          try {
            c.editor().currentText();
          } catch (SecurityException e) {
            seen[0] = e;
          }
          try {
            c.project().write("a.txt", "x");
          } catch (SecurityException e) {
            seen[0] = e;
          }
        };
    InstalledPlugin p = install(CONFIGURABLE, "commands");
    host.load(p);
    assertNotNull(seen[0]);
    assertTrue(seen[0].getMessage().contains("project.write"));
    assertTrue(fake.written.isEmpty());
  }

  @Test
  public void thePermissionsGrantedAreExactlyTheApprovedOnes() throws Exception {
    final String[] got = new String[2];
    onLoadBody =
        c -> {
          got[0] = c.editor().currentPath();
          got[1] = c.editor().currentText();
          c.editor().replaceCurrentText("changed");
          c.project().write("notes/readme.txt", "hi");
        };
    InstalledPlugin p = install(CONFIGURABLE, "editor.read", "editor.write", "project.write");
    host.load(p);
    assertEquals("src/A.java", got[0]);
    assertEquals("text", got[1]);
    assertEquals("changed", fake.text);
    assertEquals(1, fake.written.size());
  }

  @Test
  public void aPathThatLeavesTheProjectIsRefused() throws Exception {
    final List<Exception> errors = new ArrayList<>();
    onLoadBody =
        c -> {
          for (String bad : new String[] {"../x", "/etc/passwd", "a/../../b", "dir/"}) {
            try {
              c.project().write(bad, "x");
              errors.add(new IllegalStateException("accepted " + bad));
            } catch (IllegalArgumentException | IOException expected) {
              // refused
            }
          }
          try {
            c.editor().open("../outside");
            errors.add(new IllegalStateException("opened outside"));
          } catch (IllegalArgumentException expected) {
            // refused
          }
        };
    host.load(install(CONFIGURABLE, "project.write", "editor.read"));
    assertTrue(errors.toString(), errors.isEmpty());
    assertTrue(fake.written.isEmpty());
  }

  @Test
  public void aFailingOnLoadStopsThePluginAndTakesBackWhatItRegistered() throws Exception {
    onLoadBody =
        c -> {
          c.commands().register("a", "A", () -> {});
          throw new IllegalStateException("boom");
        };
    InstalledPlugin p = install(CONFIGURABLE, "commands");
    failsWith(host, p, "onLoad failed: IllegalStateException: boom");
    assertFalse(host.isRunning(p.manifest().id()));
    assertTrue(fake.commands.isEmpty());
    assertEquals(1, store.get(p.manifest().id()).crashes());
  }

  @Test
  public void aCommandThatKeepsFailingSwitchesThePluginOff() throws Exception {
    onLoadBody = c -> c.commands().register("bad", "Bad", () -> {
      throw new RuntimeException("always");
    });
    InstalledPlugin p = install(CONFIGURABLE, "commands");
    host.load(p);
    String key = p.manifest().id() + "/bad";
    for (int i = 0; i < PluginHost.MAX_CRASHES; i++) {
      Runnable command = fake.commands.get(key);
      assertNotNull("still registered after " + i + " failures", command);
      command.run(); // the guard swallows the exception
    }
    assertFalse(host.isRunning(p.manifest().id()));
    assertTrue(fake.commands.isEmpty());
    assertTrue(unloaded);
    assertFalse(store.get(p.manifest().id()).enabled());
    assertEquals(1, fake.disabled.size());
    assertTrue(fake.disabled.get(0).contains("always"));
  }

  @Test
  public void aListenerThatThrowsDoesNotReachTheIde() throws Exception {
    onLoadBody = c -> c.events().onFileSaved(path -> {
      throw new IllegalStateException("listener");
    });
    InstalledPlugin p = install(CONFIGURABLE, "events");
    host.load(p);
    assertEquals(1, fake.fileSaved.size());
    fake.fileSaved.get(0).accept("A.java"); // must not throw
    assertEquals(1, store.get(p.manifest().id()).crashes());
    assertTrue(fake.logs.get(fake.logs.size() - 1).contains("listener"));
  }

  @Test
  public void aPanelThatFailsGivesNothingInsteadOfCrashing() throws Exception {
    onLoadBody = c -> c.panels().add("p", "Panel", () -> {
      throw new IllegalStateException("fragment");
    });
    InstalledPlugin p = install(CONFIGURABLE, "panels");
    host.load(p);
    PanelFactory factory = fake.panels.get(p.manifest().id() + "/p");
    assertNull(factory.create());
    assertEquals(1, store.get(p.manifest().id()).crashes());
  }

  @Test
  public void anEntryThatIsNotAPluginOrNotThereIsRefused() throws Exception {
    failsWith(host, install(PluginHostTest.class.getName() + "$NotAPlugin"), "does not implement AsmPlugin");
    failsWith(host, install("com.example.Missing"), "entry class not found");
  }

  @Test
  public void aPluginWithOnlyDataStartsWithNothingToRun() throws Exception {
    InstalledPlugin p = install(null);
    host.load(p);
    assertTrue(host.isRunning(p.manifest().id()));
    assertEquals(0, loads);
    host.unload(p.manifest().id());
    assertFalse(unloaded);
  }

  @Test
  public void switchingOffAndOnStopsAndStartsThePlugin() throws Exception {
    onLoadBody = c -> c.commands().register("x", "X", () -> {});
    InstalledPlugin p = install(CONFIGURABLE, "commands");
    host.load(p);
    host.setEnabled(p.manifest().id(), false);
    assertFalse(host.isRunning(p.manifest().id()));
    assertTrue(fake.commands.isEmpty());
    host.setEnabled(p.manifest().id(), true);
    assertTrue(host.isRunning(p.manifest().id()));
    assertEquals(1, fake.commands.size());
    host.uninstall(p.manifest().id());
    assertNull(store.get(p.manifest().id()));
    assertTrue(fake.commands.isEmpty());
  }

  @Test
  public void loadAllStartsTheEnabledOnesAndReportsTheBrokenOnes() throws Exception {
    onLoadBody = c -> {};
    InstalledPlugin good = install(CONFIGURABLE);
    InstalledPlugin off = install(CONFIGURABLE);
    store.setEnabled(off.manifest().id(), false);
    InstalledPlugin broken = install("com.example.Missing");
    List<String> problems = host.loadAll();
    assertTrue(host.isRunning(good.manifest().id()));
    assertFalse(host.isRunning(off.manifest().id()));
    assertFalse(host.isRunning(broken.manifest().id()));
    assertEquals(1, problems.size());
    assertTrue(problems.get(0).contains("entry class not found"));
    host.unloadAll();
    assertFalse(host.isRunning(good.manifest().id()));
  }

  @Test
  public void thePluginOnlySeesThePlatformAndTheApi() throws Exception {
    PluginClassFilter filter = new PluginClassFilter(PluginHostTest.class.getClassLoader());
    assertEquals(String.class, filter.loadClass("java.lang.String"));
    assertEquals(AsmPlugin.class, filter.loadClass(AsmPlugin.class.getName()));
    for (String hidden :
        new String[] {
          PluginStore.class.getName(), "org.codirex.asm.domain.plugin.PluginManifest", "org.junit.Test"
        }) {
      try {
        filter.loadClass(hidden);
        fail(hidden + " must be hidden from plugins");
      } catch (ClassNotFoundException expected) {
        assertTrue(expected.getMessage().contains("not part of the plugin API"));
      }
    }
    assertNull(filter.getResource("plugin.json"));
    assertNull(filter.getResourceAsStream("plugin.json"));
    assertFalse(filter.getResources("x").hasMoreElements());
  }
}
