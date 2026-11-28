package org.codirex.asm.feature.filetree;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import androidx.annotation.NonNull;

/** A small badge for a file type: a coloured circle or rounded square with a letter or two in it. */
final class GlyphIcon extends Drawable {

  private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF bounds = new RectF();
  private final String text;
  private final boolean square;
  private final int size;

  GlyphIcon(Context context, int color, String text, boolean square) {
    float density = context.getResources().getDisplayMetrics().density;
    this.size = Math.round(24 * density);
    this.text = text;
    this.square = square;
    fill.setColor(color);
    ink.setColor(0xFFFFFFFF);
    ink.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
    ink.setTextAlign(Paint.Align.CENTER);
    ink.setTextSize(size * (text.length() > 1 ? 0.34f : 0.52f));
  }

  @Override
  public void draw(@NonNull Canvas canvas) {
    float inset = size * 0.08f;
    bounds.set(inset, inset, size - inset, size - inset);
    if (square) {
      canvas.drawRoundRect(bounds, size * 0.18f, size * 0.18f, fill);
    } else {
      canvas.drawCircle(size / 2f, size / 2f, size / 2f - inset, fill);
    }
    float baseline = size / 2f - (ink.descent() + ink.ascent()) / 2f;
    canvas.drawText(text, size / 2f, baseline, ink);
  }

  @Override
  public int getIntrinsicWidth() {
    return size;
  }

  @Override
  public int getIntrinsicHeight() {
    return size;
  }

  @Override
  public void setAlpha(int alpha) {
    fill.setAlpha(alpha);
    ink.setAlpha(alpha);
  }

  @Override
  public void setColorFilter(ColorFilter filter) {
    fill.setColorFilter(filter);
  }

  @Override
  public int getOpacity() {
    return PixelFormat.TRANSLUCENT;
  }
}
