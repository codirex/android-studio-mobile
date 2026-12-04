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
  static final String OUT_PNG = "out_png";

  // Result.
  static final String OK = "ok";
  static final String ERROR = "error";
  /** Numbers of the views in the order they were created (RenderOrder), and their rectangles. */
  static final String ORDERS = "orders";
  /** Left, top, right and bottom in pixels, for each of ORDERS. */
  static final String RECTS = "rects";
  static final String THEME_NAME = "theme_name";
  static final String TIMEOUT = "timeout";
}
