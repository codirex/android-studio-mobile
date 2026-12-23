package org.codirex.asm.data.plugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginManifest;
import org.codirex.asm.domain.plugin.PluginPermission;

/**
 * The plugins on this device, one folder each under {@code files/plugins/<id>/} (ADR-0049): the
 * unpacked package and a {@code state.properties} the host keeps (enabled, approved permissions,
 * crash count, source). Installing unpacks beside the old folder and swaps, so a failed install
 * leaves the old version as it was.
 *
 * <p>Every method may block; call them from a background job.
 */
public final class PluginStore {

  private static final String STATE = "state.properties";

  private final File root;
  private final PluginPackage.Limits limits;

  public PluginStore(File root) {
    this(root, PluginPackage.Limits.DEFAULT);
  }

  PluginStore(File root, PluginPackage.Limits limits) {
    this.root = root;
    this.limits = limits;
  }

  /** Reads and checks a package without installing it, so the person can see what it asks for. */
  public PluginManifest inspect(File file) throws PluginException, IOException {
    return PluginPackage.inspect(file, limits).manifest();
  }

  /** The plugin's icon from a package that {@link #inspect} accepted, or null when it has none. */
  public byte[] iconOf(File file, PluginManifest manifest) throws IOException {
    return PluginPackage.readIcon(file, manifest);
  }

  /**
   * Installs the package. {@code approved} is what the person agreed to; it must cover everything
   * the manifest asks for. A plugin that is installed already is replaced and keeps its enabled
   * switch.
   */
  public synchronized InstalledPlugin install(File file, Set<PluginPermission> approved, String source)
      throws PluginException, IOException {
    PluginPackage pack = PluginPackage.inspect(file, limits);
    PluginManifest manifest = pack.manifest();
    if (!manifest.isCompatible()) {
      throw new PluginException(
          manifest.name() + " needs plugin API " + manifest.minApi() + "; this IDE has " + PluginManifest.API_VERSION);
    }
    for (PluginPermission wanted : manifest.permissions()) {
      if (!approved.contains(wanted)) {
        throw new PluginException("the permission '" + wanted.id() + "' was not approved");
      }
    }
    if (!root.isDirectory() && !root.mkdirs()) {
      throw new IOException("cannot create " + root);
    }
    File target = new File(root, manifest.id());
    boolean wasEnabled = true;
    InstalledPlugin before = read(target);
    if (before != null) {
      wasEnabled = before.enabled();
    }

    File staging = new File(root, ".install-" + manifest.id() + "-" + System.nanoTime());
    File old = new File(root, ".old-" + manifest.id() + "-" + System.nanoTime());
    boolean swapped = false;
    try {
      pack.extractTo(file, staging, limits);
      writeState(staging, wasEnabled, EnumSet.copyOf(approvedOrEmpty(approved, manifest)), 0, source);
      if (target.exists()) {
        Files.move(target.toPath(), old.toPath(), StandardCopyOption.ATOMIC_MOVE);
      }
      try {
        Files.move(staging.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
        swapped = true;
      } catch (IOException e) {
        if (old.exists()) {
          Files.move(old.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
        }
        throw e;
      }
    } finally {
      deleteTree(staging);
      if (swapped) {
        deleteTree(old);
      }
    }
    return read(target);
  }

  private static Set<PluginPermission> approvedOrEmpty(Set<PluginPermission> approved, PluginManifest manifest) {
    // Keep only what the plugin asks for: an approval of more must not grant more.
    Set<PluginPermission> kept = EnumSet.noneOf(PluginPermission.class);
    kept.addAll(manifest.permissions());
    kept.retainAll(approved);
    return kept.isEmpty() ? EnumSet.noneOf(PluginPermission.class) : kept;
  }

  /** The installed plugins, ordered by name. A folder that cannot be read is skipped. */
  public synchronized List<InstalledPlugin> installed() {
    List<InstalledPlugin> list = new ArrayList<>();
    File[] folders = root.listFiles();
    if (folders != null) {
      for (File folder : folders) {
        if (folder.isDirectory() && !folder.getName().startsWith(".")) {
          InstalledPlugin plugin = read(folder);
          if (plugin != null) {
            list.add(plugin);
          }
        }
      }
    }
    Collections.sort(
        list,
        new Comparator<InstalledPlugin>() {
          @Override
          public int compare(InstalledPlugin a, InstalledPlugin b) {
            return a.manifest().name().compareToIgnoreCase(b.manifest().name());
          }
        });
    return list;
  }

  public synchronized InstalledPlugin get(String id) {
    return read(new File(root, id));
  }

  public synchronized void setEnabled(String id, boolean enabled) throws IOException {
    InstalledPlugin plugin = get(id);
    if (plugin == null) {
      throw new IOException("no plugin " + id);
    }
    writeState(plugin.directory(), enabled, copy(plugin.approved()), enabled ? 0 : plugin.crashes(), plugin.source());
  }

  /** Counts one crash and returns the new count. The caller decides when to switch the plugin off. */
  public synchronized int recordCrash(String id) throws IOException {
    InstalledPlugin plugin = get(id);
    if (plugin == null) {
      throw new IOException("no plugin " + id);
    }
    int crashes = plugin.crashes() + 1;
    writeState(plugin.directory(), plugin.enabled(), copy(plugin.approved()), crashes, plugin.source());
    return crashes;
  }

  public synchronized void uninstall(String id) throws IOException {
    File folder = new File(root, id);
    if (!folder.isDirectory()) {
      return;
    }
    File gone = new File(root, ".old-" + id + "-" + System.nanoTime());
    Files.move(folder.toPath(), gone.toPath(), StandardCopyOption.ATOMIC_MOVE);
    deleteTree(gone);
  }

  private static Set<PluginPermission> copy(Set<PluginPermission> set) {
    return set.isEmpty() ? EnumSet.noneOf(PluginPermission.class) : EnumSet.copyOf(set);
  }

  private InstalledPlugin read(File folder) {
    File manifestFile = new File(folder, PluginPackage.MANIFEST);
    if (!manifestFile.isFile()) {
      return null;
    }
    try {
      PluginManifest manifest = PluginManifest.parse(readAll(manifestFile));
      if (!manifest.id().equals(folder.getName())) {
        return null;
      }
      Properties state = new Properties();
      File stateFile = new File(folder, STATE);
      if (stateFile.isFile()) {
        try (InputStream in = new FileInputStream(stateFile)) {
          state.load(in);
        }
      }
      Set<PluginPermission> approved = EnumSet.noneOf(PluginPermission.class);
      String list = state.getProperty("permissions", "");
      if (!list.isEmpty()) {
        for (String id : list.split(",")) {
          PluginPermission permission = PluginPermission.forId(id.trim());
          if (permission != null && manifest.permissions().contains(permission)) {
            approved.add(permission);
          }
        }
      }
      int crashes;
      try {
        crashes = Math.max(0, Integer.parseInt(state.getProperty("crashes", "0")));
      } catch (NumberFormatException e) {
        crashes = 0;
      }
      return new InstalledPlugin(
          manifest,
          folder,
          Boolean.parseBoolean(state.getProperty("enabled", "true")),
          approved,
          crashes,
          state.getProperty("source", "file"));
    } catch (PluginException | IOException e) {
      return null;
    }
  }

  private static void writeState(
      File folder, boolean enabled, Set<PluginPermission> approved, int crashes, String source)
      throws IOException {
    Properties state = new Properties();
    state.setProperty("enabled", Boolean.toString(enabled));
    StringBuilder list = new StringBuilder();
    for (PluginPermission permission : approved) {
      if (list.length() > 0) {
        list.append(',');
      }
      list.append(permission.id());
    }
    state.setProperty("permissions", list.toString());
    state.setProperty("crashes", Integer.toString(crashes));
    state.setProperty("source", source);
    File temp = new File(folder, STATE + ".tmp");
    try (FileOutputStream out = new FileOutputStream(temp)) {
      state.store(out, "kept by the IDE, not by the plugin");
      out.getFD().sync();
    }
    Files.move(
        temp.toPath(),
        new File(folder, STATE).toPath(),
        StandardCopyOption.ATOMIC_MOVE,
        StandardCopyOption.REPLACE_EXISTING);
  }

  private static String readAll(File file) throws IOException {
    return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
  }

  private static void deleteTree(File file) {
    if (!file.exists()) {
      return;
    }
    File[] children = file.isDirectory() && !Files.isSymbolicLink(file.toPath()) ? file.listFiles() : null;
    if (children != null) {
      for (File child : children) {
        deleteTree(child);
      }
    }
    file.setWritable(true);
    file.delete();
  }
}
