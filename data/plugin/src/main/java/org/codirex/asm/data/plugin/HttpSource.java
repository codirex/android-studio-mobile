package org.codirex.asm.data.plugin;

import java.io.IOException;
import java.io.InputStream;

/** Opens an address and gives its body; tests substitute their own, the app uses {@link UrlSource}. */
interface HttpSource {

  /** The body of {@code url}. The caller closes it. Throws if the server did not answer 200. */
  InputStream open(String url) throws IOException;

  /** The length the server announced, or -1. Valid after {@link #open} on the same thread. */
  default long length() {
    return -1;
  }
}
