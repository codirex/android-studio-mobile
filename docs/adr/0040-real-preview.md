# ADR-0040: Real preview of layouts

Status: Accepted

## Context

The layout designer (ADR-0036 and the designer screen) drew boxes with class names. A layout has to
be seen as it will look on a device: with the views of its libraries, its own custom views, and the
theme the project declares in its values files, not the theme of the IDE.

Inflating a layout from text does not work: `obtainStyledAttributes` ignores attribute sets that
are not backed by a compiled binary XML, so styles and theme attributes would not apply.

## Decision

- The preview needs a built debug APK of the module, like Android Studio needs a build. It holds the
  project's classes (libraries and custom views), its compiled resources and its manifest.
- A process of its own, `:preview` (`feature:preview`), loads that APK: a `DexClassLoader` whose
  parent is the boot class loader (no class of the IDE leaks in), and an `AssetManager` with the APK
  added. The theme is the `android:theme` of `<application>` in the APK manifest (or a style named by
  the caller), applied to a context that never copies the IDE's theme. A crash or a hang of a view
  of the project is contained in that process; the UI process ends it after a time-out.
- The layout being edited is not in the APK yet. The UI process writes its current text, with the
  references to the app's resources qualified by the app's package (`OverlayReferences`, domain),
  into a work folder of the preview cache. The terminal service (`ITerminalService.buildOverlay`,
  the only process with the userland environment) runs `aapt2 compile` and `aapt2 link` on it as an
  overlay package with the id 0x80 on top of the framework and of the APK. The overlay holds the
  compiled binary XML of the layout; it is added to the `AssetManager` and opened with
  `openXmlResourceParser`.
- The platform's own `LayoutInflater` inflates it with a `Factory2`. With an AppCompat theme the
  factory asks the project's `AppCompatViewInflater` (so `<Button>` becomes what the project's theme
  makes of it). A class that cannot be created gives a labelled box instead of an empty preview.
  The factory numbers the views in document order; `RenderOrder` (domain) gives the same numbers to
  the elements of the text, so the rectangles reported by the preview map to nodes even where a
  library view adds views of its own.
- The result is a PNG and a rectangle for each view. `DesignCanvas` shows the picture, takes
  selection and drop targets from the rectangles, and keeps the wireframe for the blueprint mode and
  as the fallback when no build exists or rendering fails.

## Consequences

- Resources and classes are those of the last build; a change of a custom view's code or of a
  values file shows after the next build. A layout edit shows at once.
- aapt2 and an installed SDK platform are required (Toolchain screen).
- Unverified on a device: the overlay link against the app APK, the hidden `AssetManager`
  constructor and `addAssetPath`, and `AppCompatViewInflater` through reflection.
- Drawables use the same engine (next stage).
