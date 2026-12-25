package org.codirex.asm.data.plugin;

import dalvik.system.DexClassLoader;
import java.io.File;

/**
 * The real loader: a {@link DexClassLoader} over the read-only {@code classes.dex} and, when the
 * plugin was built with several dex files, {@code classes2.dex}, {@code classes3.dex} and so on.
 */
final class DexCodeLoader implements CodeLoader {

  @Override
  public ClassLoader create(File dex, File workDirectory, ClassLoader parent) {
    if (!workDirectory.isDirectory() && !workDirectory.mkdirs()) {
      throw new IllegalStateException("cannot create " + workDirectory);
    }
    StringBuilder path = new StringBuilder(dex.getAbsolutePath());
    File directory = dex.getParentFile();
    for (int i = 2; directory != null; i++) {
      File more = new File(directory, "classes" + i + ".dex");
      if (!more.isFile()) {
        break;
      }
      // Android refuses to load code from a file the app can still write to.
      if (more.canWrite() && !more.setReadOnly()) {
        throw new IllegalStateException("cannot make " + more + " read-only");
      }
      path.append(File.pathSeparator).append(more.getAbsolutePath());
    }
    return new DexClassLoader(path.toString(), workDirectory.getAbsolutePath(), null, parent);
  }
}
