package org.codirex.asm.data.plugin;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginManifest;

/**
 * A {@code *.asmext} file: a ZIP with {@code plugin.json}, an optional {@code classes.dex} and the
 * data the manifest names (ADR-0049). Reading checks it before a byte is written anywhere, and
 * extracting never trusts a name inside the archive.
 */
final class PluginPackage {

  static final String MANIFEST = "plugin.json";
  static final String DEX = "classes.dex";

  /** An icon bigger than this is refused: it is a 96 dp picture, not a photograph. */
  static final long MAX_ICON_BYTES = 256 * 1024;

  /** What the limits allow; the defaults are for real use, tests pass smaller ones. */
  static final class Limits {
    final long maxFileBytes;
    final long maxUnpackedBytes;
    final int maxEntries;

    Limits(long maxFileBytes, long maxUnpackedBytes, int maxEntries) {
      this.maxFileBytes = maxFileBytes;
      this.maxUnpackedBytes = maxUnpackedBytes;
      this.maxEntries = maxEntries;
    }

    static final Limits DEFAULT = new Limits(32L << 20, 96L << 20, 3000);
  }

  private final PluginManifest manifest;
  private final boolean hasDex;

  private PluginPackage(PluginManifest manifest, boolean hasDex) {
    this.manifest = manifest;
    this.hasDex = hasDex;
  }

  PluginManifest manifest() {
    return manifest;
  }

  boolean hasDex() {
    return hasDex;
  }

  /** Reads and checks the package. Throws {@link PluginException} with a reason a person can read. */
  static PluginPackage inspect(File file, Limits limits) throws PluginException, IOException {
    if (file.length() > limits.maxFileBytes) {
      throw new PluginException("the plugin file is larger than " + (limits.maxFileBytes >> 20) + " MB");
    }
    try (ZipFile zip = new ZipFile(file)) {
      Set<String> names = new HashSet<>();
      long unpacked = 0;
      int count = 0;
      for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements(); ) {
        ZipEntry entry = e.nextElement();
        if (++count > limits.maxEntries) {
          throw new PluginException("the plugin file has more than " + limits.maxEntries + " entries");
        }
        String name = entry.getName();
        if (!PluginManifest.isSafeRelativePath(name)) {
          throw new PluginException("the plugin file has an unsafe path: " + name);
        }
        if (!names.add(name)) {
          throw new PluginException("the plugin file lists " + name + " twice");
        }
        long size = entry.getSize();
        if (size < 0) {
          size = measure(zip, entry, limits.maxUnpackedBytes - unpacked);
        }
        unpacked += size;
        if (unpacked > limits.maxUnpackedBytes) {
          throw new PluginException("the plugin unpacks to more than " + (limits.maxUnpackedBytes >> 20) + " MB");
        }
      }
      ZipEntry manifestEntry = zip.getEntry(MANIFEST);
      if (manifestEntry == null || manifestEntry.isDirectory()) {
        throw new PluginException("the plugin file has no " + MANIFEST);
      }
      PluginManifest manifest = PluginManifest.parse(readText(zip, manifestEntry));
      ZipEntry dex = zip.getEntry(DEX);
      boolean hasDex = dex != null && !dex.isDirectory();
      if (!manifest.entry().isEmpty() && !hasDex) {
        throw new PluginException("the manifest names an entry class but there is no " + DEX);
      }
      if (manifest.entry().isEmpty() && hasDex) {
        throw new PluginException(DEX + " is there but the manifest names no entry class");
      }
      for (String path : manifest.grammars()) {
        requirePresent(names, path);
      }
      for (String path : manifest.themes()) {
        requirePresent(names, path);
      }
      for (String path : manifest.templates()) {
        requirePresent(names, path);
      }
      if (!manifest.icon().isEmpty()) {
        ZipEntry icon = zip.getEntry(manifest.icon());
        if (icon == null || icon.isDirectory()) {
          throw new PluginException(
              "the manifest names the icon " + manifest.icon() + " but it is not in the plugin file");
        }
        long iconSize = icon.getSize() < 0 ? measure(zip, icon, MAX_ICON_BYTES + 1) : icon.getSize();
        if (iconSize > MAX_ICON_BYTES) {
          throw new PluginException("the icon is larger than " + (MAX_ICON_BYTES >> 10) + " KB");
        }
      }
      if (!manifest.resources().isEmpty()) {
        ZipEntry resources = zip.getEntry(manifest.resources());
        if (resources == null || resources.isDirectory()) {
          throw new PluginException(
              "the manifest names the resources " + manifest.resources() + " but they are not in the plugin file");
        }
      }
      return new PluginPackage(manifest, hasDex);
    } catch (ZipException e) {
      throw new PluginException("the plugin file is not a valid ZIP: " + e.getMessage(), e);
    }
  }

  /** The icon's bytes, or null when the plugin has none. The package was checked by {@link #inspect}. */
  static byte[] readIcon(File file, PluginManifest manifest) throws IOException {
    if (manifest.icon().isEmpty()) {
      return null;
    }
    try (ZipFile zip = new ZipFile(file)) {
      ZipEntry entry = zip.getEntry(manifest.icon());
      if (entry == null || entry.isDirectory()) {
        return null;
      }
      try (InputStream in = zip.getInputStream(entry)) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8 * 1024];
        long total = 0;
        int n;
        while ((n = in.read(buffer)) > 0) {
          total += n;
          if (total > MAX_ICON_BYTES) {
            return null;
          }
          out.write(buffer, 0, n);
        }
        return out.toByteArray();
      }
    }
  }

  private static void requirePresent(Set<String> names, String path) throws PluginException {
    if (names.contains(path)) {
      return;
    }
    if (path.endsWith("/")) {
      for (String name : names) {
        if (name.startsWith(path) && name.length() > path.length()) {
          return;
        }
      }
    }
    throw new PluginException("the manifest names " + path + " but it is not in the plugin file");
  }

  /** Unpacks into {@code target}, which must not exist yet. Names were checked by {@link #inspect}. */
  void extractTo(File zipFile, File target, Limits limits) throws PluginException, IOException {
    if (!target.mkdirs()) {
      throw new IOException("cannot create " + target);
    }
    String root = target.getCanonicalPath() + File.separator;
    long written = 0;
    try (ZipFile zip = new ZipFile(zipFile)) {
      for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements(); ) {
        ZipEntry entry = e.nextElement();
        File out = new File(target, entry.getName());
        if (!out.getCanonicalPath().startsWith(root)) {
          throw new PluginException("the plugin file has a path outside itself: " + entry.getName());
        }
        if (entry.isDirectory()) {
          if (!out.isDirectory() && !out.mkdirs()) {
            throw new IOException("cannot create " + out);
          }
          continue;
        }
        File parent = out.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
          throw new IOException("cannot create " + parent);
        }
        try (InputStream in = zip.getInputStream(entry);
            FileOutputStream stream = new FileOutputStream(out)) {
          byte[] buffer = new byte[16 * 1024];
          int n;
          while ((n = in.read(buffer)) > 0) {
            written += n;
            if (written > limits.maxUnpackedBytes) {
              throw new PluginException("the plugin unpacks to more than " + (limits.maxUnpackedBytes >> 20) + " MB");
            }
            stream.write(buffer, 0, n);
          }
          stream.getFD().sync();
        }
      }
    }
    File dex = new File(target, DEX);
    if (dex.isFile() && !dex.setReadOnly()) {
      throw new IOException("cannot make " + DEX + " read-only");
    }
    if (!manifest.resources().isEmpty()) {
      File resources = new File(target, manifest.resources());
      if (resources.isFile() && !resources.setReadOnly()) {
        throw new IOException("cannot make " + manifest.resources() + " read-only");
      }
    }
  }

  private static long measure(ZipFile zip, ZipEntry entry, long allowed) throws IOException, PluginException {
    long total = 0;
    try (InputStream in = zip.getInputStream(entry)) {
      byte[] buffer = new byte[16 * 1024];
      int n;
      while ((n = in.read(buffer)) > 0) {
        total += n;
        if (total > allowed) {
          throw new PluginException("the plugin unpacks to more than the allowed size");
        }
      }
    }
    return total;
  }

  private static String readText(ZipFile zip, ZipEntry entry) throws IOException, PluginException {
    try (InputStream in = zip.getInputStream(entry)) {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buffer = new byte[4096];
      int n;
      while ((n = in.read(buffer)) > 0) {
        out.write(buffer, 0, n);
        if (out.size() > 64 * 1024) {
          throw new PluginException(MANIFEST + " is larger than 64 KB");
        }
      }
      return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
  }
}
