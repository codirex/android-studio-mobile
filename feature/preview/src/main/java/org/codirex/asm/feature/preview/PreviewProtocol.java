package org.codirex.asm.feature.preview;

/** The keys of the bundles between the UI process and the preview process (ADR-0040). */
final class PreviewProtocol {
  private PreviewProtocol() {}

  // Request.
  static final String BASE_APK = "base_apk";
  static final String OVERLAY_APK = "overlay_apk";
  /** The path of the compiled layout inside the overlay, such as res/layout/activity_main.xml. */
  static final String LAYOUT_FILE = "layout_file";
  /** The name of a style to use as the theme, or absent for the theme of the manifest. */
  static final String THEME = "theme";
  static final String WIDTH_PX = "width_px";
  static final String HEIGHT_PX = "height_px";
  static final String DPI = "dpi";
  static final String NIGHT = "night";
  /** Draw in Arabic, right to left. */
  static final String RTL = "rtl";
  static final String OUT_PNG = "out_png";

  /** Absent for a layout; {@link #MODE_DRAWABLES} to draw drawables. */
  static final String MODE = "mode";
  static final String MODE_DRAWABLES = "drawables";
  /** Drawables to draw: {@code x:res/<dir>/<name>} inside the overlay, or {@code f:<absolute file>}. */
  static final String ENTRIES = "entries";
  static final String TILE_PX = "tile_px";
  /** Draw the state variants of drawables that react to states. */
  static final String STATES = "states";
  /** The folder to write one PNG per entry into, named by its position. */
  static final String OUT_DIR = "out_dir";

  // Result.
  /** For each entry the text of what went wrong, or an empty string. */
  static final String ERRORS = "errors";
  /** For each entry how many tiles its picture has side by side (one, or the number of states). */
  static final String COUNTS = "counts";
  static final String OK = "ok";
  static final String ERROR = "error";
  /** Numbers of the views in the order they were created (RenderOrder), and their rectangles. */
  static final String ORDERS = "orders";
  /** Left, top, right and bottom in pixels, for each of ORDERS. */
  static final String RECTS = "rects";
  static final String THEME_NAME = "theme_name";
  static final String TIMEOUT = "timeout";
}
