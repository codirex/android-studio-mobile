package org.codirex.asm.data.plugin;

import java.io.File;

/** Makes the class loader for a plugin's {@code classes.dex}; tests substitute their own. */
interface CodeLoader {

  /** {@code parent} is the filtering loader; {@code workDirectory} is for the optimised code. */
  ClassLoader create(File dex, File workDirectory, ClassLoader parent);
}
