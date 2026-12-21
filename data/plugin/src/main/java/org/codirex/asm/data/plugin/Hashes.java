package org.codirex.asm.data.plugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import org.codirex.asm.domain.plugin.PluginException;

/** SHA-256 of a downloaded package, compared with the catalog's value before anything is installed. */
public final class Hashes {

  private Hashes() {}

  public static String sha256(File file) throws IOException {
    MessageDigest digest;
    try {
      digest = MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IOException("no SHA-256 on this device", e);
    }
    try (InputStream in = new FileInputStream(file)) {
      byte[] buffer = new byte[32 * 1024];
      int n;
      while ((n = in.read(buffer)) > 0) {
        digest.update(buffer, 0, n);
      }
    }
    StringBuilder hex = new StringBuilder();
    for (byte b : digest.digest()) {
      hex.append(String.format(Locale.ROOT, "%02x", b));
    }
    return hex.toString();
  }

  /** Throws if the file's hash is not {@code expected} (lower case hex). */
  public static void verify(File file, String expected) throws PluginException, IOException {
    String actual = sha256(file);
    if (!actual.equals(expected.toLowerCase(Locale.ROOT))) {
      throw new PluginException("the download does not match the catalog's checksum");
    }
  }
}
