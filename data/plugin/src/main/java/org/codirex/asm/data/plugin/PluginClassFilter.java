package org.codirex.asm.data.plugin;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Collections;
import java.util.Enumeration;

/**
 * The parent of every plugin's class loader (ADR-0049). It shows the plugin the platform and the
 * plugin API and nothing else, so a plugin cannot name the IDE's own classes. It is a speed bump:
 * reflection through the platform can still reach more, and a plugin runs with the app's rights.
 */
final class PluginClassFilter extends ClassLoader {

  private static final String[] ALLOWED = {
    "java.",
    "javax.",
    "android.",
    "androidx.",
    "dalvik.",
    "libcore.",
    "org.json.",
    "org.w3c.",
    "org.xml.",
    "org.xmlpull.",
    "org.codirex.asm.plugin.api."
  };

  PluginClassFilter(ClassLoader parent) {
    super(parent);
  }

  static boolean isVisible(String className) {
    for (String prefix : ALLOWED) {
      if (className.startsWith(prefix)) {
        return true;
      }
    }
    return false;
  }

  @Override
  protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
    if (!isVisible(name)) {
      throw new ClassNotFoundException(name + " is not part of the plugin API");
    }
    return super.loadClass(name, resolve);
  }

  // The IDE's resources are not the plugin's: nothing is found through this loader.
  @Override
  public URL getResource(String name) {
    return null;
  }

  @Override
  public Enumeration<URL> getResources(String name) throws IOException {
    return Collections.emptyEnumeration();
  }

  @Override
  public InputStream getResourceAsStream(String name) {
    return null;
  }
}
