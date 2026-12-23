package org.codirex.asm.feature.plugins;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;

/** Decodes plugin icons at the size the screen needs, and remembers the ones read from files. */
final class PluginIcons {

  private static final LruCache<String, Bitmap> CACHE = new LruCache<>(24);

  private PluginIcons() {}

  /** The icon in {@code path} at about {@code size} pixels, or null if it cannot be read. */
  static Bitmap fromFile(String path, int size) {
    if (path == null) {
      return null;
    }
    String key = path + "@" + size;
    Bitmap cached = CACHE.get(key);
    if (cached != null) {
      return cached;
    }
    BitmapFactory.Options bounds = new BitmapFactory.Options();
    bounds.inJustDecodeBounds = true;
    BitmapFactory.decodeFile(path, bounds);
    BitmapFactory.Options options = new BitmapFactory.Options();
    options.inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, size);
    Bitmap bitmap = BitmapFactory.decodeFile(path, options);
    if (bitmap != null) {
      CACHE.put(key, bitmap);
    }
    return bitmap;
  }

  /** The icon in {@code bytes} at about {@code size} pixels, or null if it cannot be read. */
  static Bitmap fromBytes(byte[] bytes, int size) {
    if (bytes == null || bytes.length == 0) {
      return null;
    }
    BitmapFactory.Options bounds = new BitmapFactory.Options();
    bounds.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
    BitmapFactory.Options options = new BitmapFactory.Options();
    options.inSampleSize = sampleFor(bounds.outWidth, bounds.outHeight, size);
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
  }

  /** The largest power of two that keeps the picture at least {@code size} pixels wide. */
  static int sampleFor(int width, int height, int size) {
    int sample = 1;
    int smallest = Math.min(width, height);
    while (smallest > 0 && smallest / (sample * 2) >= size) {
      sample *= 2;
    }
    return sample;
  }
}
