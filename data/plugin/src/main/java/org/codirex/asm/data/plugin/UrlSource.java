package org.codirex.asm.data.plugin;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** The real source: an https request with time limits. Redirects between https addresses are followed. */
final class UrlSource implements HttpSource {

  private static final int CONNECT_TIMEOUT_MS = 15_000;
  private static final int READ_TIMEOUT_MS = 30_000;

  private long length = -1;

  @Override
  public InputStream open(String url) throws IOException {
    HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
    connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
    connection.setReadTimeout(READ_TIMEOUT_MS);
    connection.setInstanceFollowRedirects(true);
    boolean ok = false;
    try {
      int code = connection.getResponseCode();
      if (code != HttpURLConnection.HTTP_OK) {
        throw new IOException("the server answered " + code);
      }
      // A redirect must not have left https behind.
      if (!"https".equals(connection.getURL().getProtocol())) {
        throw new IOException("the server redirected to a plain http address");
      }
      length = connection.getContentLengthLong();
      InputStream in = connection.getInputStream();
      ok = true;
      return new FilterInputStream(in) {
        @Override
        public void close() throws IOException {
          try {
            super.close();
          } finally {
            connection.disconnect();
          }
        }
      };
    } finally {
      if (!ok) {
        connection.disconnect();
      }
    }
  }

  @Override
  public long length() {
    return length;
  }
}
