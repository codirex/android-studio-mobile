package org.codirex.asm.feature.plugins;

import android.net.Uri;
import java.util.List;

/**
 * What the catalog screen needs from the app (ADR-0010): the list, and a verified download. Every
 * callback arrives on the main thread.
 */
public interface CatalogHost {

  /** Result of work that can fail: {@code error} is null on success. */
  interface Result<T> {
    void done(T value, String error);
  }

  /** Bytes received so far and the total, or -1 when it is not known. */
  interface Progress {
    void onProgress(long received, long total);
  }

  /** The catalog address in use. */
  String address();

  /** Uses another catalog. Returns false, and changes nothing, if it is not an https address. */
  boolean setAddress(String address);

  /** Goes back to the standard catalog. */
  void resetAddress();

  /** Reads the catalog. */
  void load(Result<List<CatalogItem>> result);

  /**
   * Downloads the plugin and checks it against the catalog's checksum. On success the value is the
   * file, ready for the install flow; nothing is installed yet.
   */
  void download(CatalogItem item, Progress progress, Result<Uri> result);

  /** Stops a download that is running. */
  void cancelDownload();
}
