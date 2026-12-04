package org.codirex.asm.feature.preview;

import android.content.Context;
import android.content.res.XmlResourceParser;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Draws the drawables of the project (ADR-0041) the way the platform does: XML drawables are
 * inflated by {@code Drawable.createFromXml} with the resources and the theme of the built app, so
 * shapes, selectors, layer lists, ripples and vectors show what a device shows; pictures are decoded
 * from their files. A drawable that reacts to states is drawn once per state. Runs on the main
 * thread of the preview process.
 */
final class DrawableRenderer {

  private static final int[][] STATES = {
    {},
    {android.R.attr.state_pressed},
    {android.R.attr.state_focused},
    {android.R.attr.state_selected},
    {android.R.attr.state_checked},
    {-android.R.attr.state_enabled},
  };

  private DrawableRenderer() {}

  static void draw(Context app, Bundle request, Bundle out) throws Exception {
    String[] entries = request.getStringArray(PreviewProtocol.ENTRIES);
    String outDir = request.getString(PreviewProtocol.OUT_DIR);
    int tile = request.getInt(PreviewProtocol.TILE_PX);
    boolean states = request.getBoolean(PreviewProtocol.STATES);
    if (entries == null || outDir == null || tile <= 0) {
      throw new IllegalArgumentException("incomplete request");
    }
    PreviewRenderer.Env env = PreviewRenderer.open(app, request, out);
    File dir = new File(outDir);
    dir.mkdirs();
    String[] errors = new String[entries.length];
    int[] counts = new int[entries.length];
    for (int i = 0; i < entries.length; i++) {
      errors[i] = "";
      try {
        Drawable drawable = load(env, entries[i]);
        boolean stateful = states && drawable.isStateful();
        int count = stateful ? STATES.length : 1;
        Bitmap strip = Bitmap.createBitmap(tile * count, tile, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(strip);
        for (int s = 0; s < count; s++) {
          canvas.save();
          canvas.translate(s * tile, 0);
          checker(canvas, tile);
          Drawable copy = copyOf(env, drawable);
          paint(canvas, copy, tile, stateful ? STATES[s] : new int[0]);
          canvas.restore();
        }
        try (OutputStream stream = new FileOutputStream(new File(dir, i + ".png"))) {
          strip.compress(Bitmap.CompressFormat.PNG, 100, stream);
        } finally {
          strip.recycle();
        }
        counts[i] = count;
      } catch (Throwable t) {
        errors[i] = PreviewRenderer.describe(t);
      }
    }
    out.putStringArray(PreviewProtocol.ERRORS, errors);
    out.putIntArray(PreviewProtocol.COUNTS, counts);
  }

  private static Drawable load(PreviewRenderer.Env env, String entry) throws Exception {
    if (entry.startsWith("f:")) {
      String path = entry.substring(2);
      Bitmap bitmap = BitmapFactory.decodeFile(path);
      if (bitmap == null) {
        throw new IOException("the picture cannot be read");
      }
      if (path.endsWith(".9.png") && bitmap.getWidth() > 2 && bitmap.getHeight() > 2) {
        // The one-pixel border of a source nine-patch only holds the stretch marks.
        bitmap = Bitmap.createBitmap(bitmap, 1, 1, bitmap.getWidth() - 2, bitmap.getHeight() - 2);
      }
      return new BitmapDrawable(env.resources, bitmap);
    }
    if (!entry.startsWith("x:")) {
      throw new IOException("unknown entry");
    }
    if (env.overlayCookie == 0) {
      throw new IOException("the drawables could not be linked");
    }
    try (XmlResourceParser parser = env.assets.openXmlResourceParser(env.overlayCookie, entry.substring(2))) {
      Drawable drawable = Drawable.createFromXml(env.resources, parser, env.context.getTheme());
      if (drawable == null) {
        throw new IOException("not a drawable");
      }
      return drawable;
    }
  }

  private static Drawable copyOf(PreviewRenderer.Env env, Drawable drawable) {
    Drawable.ConstantState state = drawable.getConstantState();
    if (state == null) {
      return drawable;
    }
    return state.newDrawable(env.resources, env.context.getTheme()).mutate();
  }

  private static void paint(Canvas canvas, Drawable drawable, int tile, int[] state) {
    int pad = Math.max(2, tile / 10);
    int box = tile - 2 * pad;
    int width = drawable.getIntrinsicWidth();
    int height = drawable.getIntrinsicHeight();
    int w = box;
    int h = box;
    if (width > 0 && height > 0) {
      float scale = Math.min((float) box / width, (float) box / height);
      w = Math.max(1, Math.round(width * scale));
      h = Math.max(1, Math.round(height * scale));
    }
    int left = (tile - w) / 2;
    int top = (tile - h) / 2;
    drawable.setBounds(left, top, left + w, top + h);
    drawable.setState(state);
    drawable.jumpToCurrentState();
    drawable.draw(canvas);
  }

  /** A pale chessboard, so that transparent parts of a drawable can be told from white ones. */
  private static void checker(Canvas canvas, int tile) {
    Paint paint = new Paint();
    paint.setColor(0xFFF2F2F2);
    canvas.drawRect(0, 0, tile, tile, paint);
    paint.setColor(0xFFE0E0E0);
    int cell = Math.max(4, tile / 12);
    for (int y = 0; y * cell < tile; y++) {
      for (int x = 0; x * cell < tile; x++) {
        if (((x + y) & 1) == 0) {
          canvas.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, paint);
        }
      }
    }
  }
}
