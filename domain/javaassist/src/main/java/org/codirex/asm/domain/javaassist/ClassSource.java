package org.codirex.asm.domain.javaassist;

import java.io.IOException;

/** Where the compiled classes of a project come from (its libraries and the Android platform). */
public interface ClassSource {

  /**
   * The bytes of a class file.
   *
   * @param internalName the name with slashes, for example {@code android/app/Activity}
   * @return the bytes, or null if no library has the class
   */
  byte[] read(String internalName) throws IOException;
}
