package org.codirex.asm.data.plugin;

import dalvik.system.DexClassLoader;
import java.io.File;

/** The real loader: a {@link DexClassLoader} over the read-only {@code classes.dex}. */
final class DexCodeLoader implements CodeLoader {

  @Override
  public ClassLoader create(File dex, File workDirectory, ClassLoader parent) {
    if (!workDirectory.isDirectory() && !workDirectory.mkdirs()) {
      throw new IllegalStateException("cannot create " + workDirectory);
    }
    return new DexClassLoader(dex.getAbsolutePath(), workDirectory.getAbsolutePath(), null, parent);
  }
}
