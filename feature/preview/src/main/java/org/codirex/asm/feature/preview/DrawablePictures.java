package org.codirex.asm.feature.preview;

import android.graphics.Bitmap;
import java.io.File;
import java.util.List;

/** What a drawables preview gives back (ADR-0041): one picture strip per drawable. */
public final class DrawablePictures {

  /** One drawable of the request. */
  public static final class Item {
    public final File file;
    /** The tiles side by side, or null when the drawable could not be drawn. */
    public final Bitmap bitmap;
    /** How many tiles the picture has: more than one when the drawable reacts to states. */
    public final int tiles;
    /** Why it could not be drawn, or an empty string. */
    public final String error;

    Item(File file, Bitmap bitmap, int tiles, String error) {
      this.file = file;
      this.bitmap = bitmap;
      this.tiles = tiles;
      this.error = error;
    }
  }

  public final PreviewResult.Failure failure;
  /** The reason the XML drawables could not be linked, or a general failure. */
  public final String message;
  public final List<Item> items;

  DrawablePictures(PreviewResult.Failure failure, String message, List<Item> items) {
    this.failure = failure;
    this.message = message;
    this.items = items;
  }

  /** The names of the tiles of a drawable that reacts to states, in order. */
  public static final String[] STATE_NAMES = {"default", "pressed", "focused", "selected", "checked", "disabled"};
}
