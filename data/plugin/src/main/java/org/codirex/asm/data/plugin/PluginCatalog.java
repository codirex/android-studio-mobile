package org.codirex.asm.data.plugin;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.function.BooleanSupplier;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginIndex;

/**
 * Reads a plugin catalog from GitHub and downloads packages from it (ADR-0049). The catalog is a
 * JSON index ({@link PluginIndex}) at an https address; every entry carries the package's SHA-256
 * and a package that does not match is deleted, never installed. The checksum guards against a
 * damaged or swapped package; it cannot guard against a catalog whose owner is malicious, which is
 * why installing still shows what the plugin asks for.
 *
 * <p>Both calls block: run them off the main thread.
 */
public final class PluginCatalog {

  /** Where the standard catalog lives: an {@code index.json} in a GitHub repository of plugins. */
  public static final String DEFAULT_ADDRESS =
      "https://raw.githubusercontent.com/codirex/asm-plugins/main/index.json";

  /** Reports bytes received and the total, or -1 when the server did not say. */
  public interface Progress {
    void onProgress(long received, long total);
  }

  private static final int MAX_INDEX_BYTES = 1024 * 1024;
  private static final long MAX_PACKAGE_BYTES = 32L << 20;

  private final HttpSource source;

  /** The catalog over the network. */
  public PluginCatalog() {
    this(new UrlSource());
  }

  PluginCatalog(HttpSource source) {
    this.source = source;
  }

  /** True for an address the catalog may be read from: https only. */
  public static boolean isAcceptableAddress(String address) {
    return address != null
        && address.length() <= 500
        && address.startsWith("https://")
        && address.length() > "https://".length()
        && address.indexOf(' ') < 0;
  }

  /** Downloads and checks the index at {@code address}. */
  public PluginIndex fetchIndex(String address) throws PluginException, IOException {
    if (!isAcceptableAddress(address)) {
      throw new PluginException("the catalog address must be an https address");
    }
    ByteArrayOutputStream body = new ByteArrayOutputStream();
    try (InputStream in = source.open(address)) {
      byte[] buffer = new byte[8 * 1024];
      int n;
      while ((n = in.read(buffer)) > 0) {
        body.write(buffer, 0, n);
        if (body.size() > MAX_INDEX_BYTES) {
          throw new PluginException("the catalog is larger than " + (MAX_INDEX_BYTES >> 20) + " MB");
        }
      }
    }
    return PluginIndex.parse(new String(body.toByteArray(), StandardCharsets.UTF_8));
  }

  /**
   * Downloads the package of {@code entry} into {@code directory} and returns the file, after its
   * size and SHA-256 matched the catalog's. On any failure nothing is left behind.
   */
  public File download(
      PluginIndex.Entry entry, File directory, Progress progress, BooleanSupplier cancelled)
      throws PluginException, IOException {
    if (!isAcceptableAddress(entry.url())) {
      throw new PluginException("the package address must be an https address");
    }
    if (!entry.isCompatible()) {
      throw new PluginException(entry.name() + " needs a newer plugin API");
    }
    if (entry.size() > MAX_PACKAGE_BYTES) {
      throw new PluginException("the package is larger than " + (MAX_PACKAGE_BYTES >> 20) + " MB");
    }
    if (!directory.isDirectory() && !directory.mkdirs()) {
      throw new IOException("cannot create " + directory);
    }
    File part = new File(directory, entry.id() + "-" + entry.version() + ".asmext.part");
    File target = new File(directory, entry.id() + "-" + entry.version() + ".asmext");
    try {
      long total;
      long received = 0;
      try (InputStream in = source.open(entry.url());
          OutputStream out = new FileOutputStream(part)) {
        total = source.length() >= 0 ? source.length() : entry.size() > 0 ? entry.size() : -1;
        byte[] buffer = new byte[32 * 1024];
        int n;
        while ((n = in.read(buffer)) > 0) {
          if (cancelled.getAsBoolean()) {
            throw new PluginException("cancelled");
          }
          received += n;
          if (received > MAX_PACKAGE_BYTES) {
            throw new PluginException("the package is larger than " + (MAX_PACKAGE_BYTES >> 20) + " MB");
          }
          out.write(buffer, 0, n);
          progress.onProgress(received, total);
        }
      }
      if (entry.size() > 0 && received != entry.size()) {
        throw new PluginException(
            "the download is " + received + " bytes but the catalog says " + entry.size());
      }
      Hashes.verify(part, entry.sha256());
      Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
      return target;
    } finally {
      if (part.exists() && !part.delete()) {
        part.deleteOnExit();
      }
    }
  }
}
