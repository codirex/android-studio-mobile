package org.codirex.asm.domain.javaassist;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** The classes of a list of jar files, looked up in their order. Keeps the jars open; close it when done. */
public final class JarClasspath implements ClassSource, AutoCloseable {

  private final List<File> jars;
  private final Map<File, ZipFile> open = new HashMap<>();

  public JarClasspath(List<File> jars) {
    this.jars = new ArrayList<>(jars);
  }

  /** The jars of the {@code lib} entries of an Eclipse {@code .classpath} file, in its order. */
  public static List<File> libsOf(String classpathXml) {
    List<File> out = new ArrayList<>();
    java.util.regex.Matcher m =
        java.util.regex.Pattern.compile("<classpathentry[^>]*kind=\"lib\"[^>]*path=\"([^\"]+)\"")
            .matcher(classpathXml);
    while (m.find()) {
      String path = m.group(1).replace("&amp;", "&").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">");
      out.add(new File(path));
    }
    return out;
  }

  @Override
  public synchronized byte[] read(String internalName) throws IOException {
    String entryName = internalName + ".class";
    for (File jar : jars) {
      ZipFile zip = open.get(jar);
      if (zip == null) {
        if (!jar.isFile() || open.containsKey(jar)) {
          continue;
        }
        try {
          zip = new ZipFile(jar);
        } catch (IOException e) {
          open.put(jar, null);
          continue;
        }
        open.put(jar, zip);
      }
      ZipEntry entry = zip.getEntry(entryName);
      if (entry == null) {
        continue;
      }
      try (InputStream in = zip.getInputStream(entry)) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) > 0) {
          out.write(buffer, 0, n);
        }
        return out.toByteArray();
      }
    }
    return null;
  }

  @Override
  public synchronized void close() {
    for (ZipFile zip : open.values()) {
      if (zip != null) {
        try {
          zip.close();
        } catch (IOException ignored) {
          // Nothing to do.
        }
      }
    }
    open.clear();
  }
}
