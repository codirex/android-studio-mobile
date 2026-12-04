package org.codirex.asm.feature.preview;

import android.graphics.Bitmap;

/** What a preview gives back (ADR-0040). */
public final class PreviewResult {

  /** Why there is no picture. */
  public enum Failure {
    NONE,
    /** The project has no debug APK yet: it must be built once. */
    NEEDS_BUILD,
    FAILED
  }

  public final Failure failure;
  public final String message;
  public final Bitmap bitmap;
  /** Numbers of the views in creation order (see RenderOrder), each with four values in rects. */
  public final int[] orders;
  public final int[] rects;
  public final String theme;

  PreviewResult(Failure failure, String message, Bitmap bitmap, int[] orders, int[] rects, String theme) {
    this.failure = failure;
    this.message = message;
    this.bitmap = bitmap;
    this.orders = orders == null ? new int[0] : orders;
    this.rects = rects == null ? new int[0] : rects;
    this.theme = theme == null ? "" : theme;
  }

  public boolean ok() {
    return failure == Failure.NONE && bitmap != null;
  }

  static PreviewResult failed(Failure failure, String message) {
    return new PreviewResult(failure, message, null, null, null, null);
  }
}
