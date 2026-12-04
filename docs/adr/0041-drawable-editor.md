# ADR-0041: Drawable renderer and editor

## Status

Accepted. Builds on ADR-0040.

## Context

Projects keep their pictures as drawables: shapes, selectors, layer lists, ripples, vectors and
images. The layout preview (ADR-0040) already loads the built app's resources and theme in the
`:preview` process. Drawables should be drawn the same way, so that a shape with
`@color/primary` shows the project's color and not a guess, and a selector can be seen in each of
its states.

## Decision

- `Drawable.createFromXml` draws XML drawables with the resources and the theme of the built app.
  The XML is linked into the same kind of aapt2 overlay as a layout, so the edited text is drawn
  before it is built. Pictures are decoded from their files.
- One request draws many drawables with one link of the overlay. When the link fails (one file does
  not compile) the pictures still draw and the XML ones report the reason.
- A drawable that reacts to states is drawn once per state (default, pressed, focused, selected,
  checked, disabled) in one strip.
- The editor works on the XML text through `LayoutEditor`, as the layout designer does, with
  `DrawableCatalog` giving the elements each parent accepts, the attributes worth offering, the
  fixed values and the colors. No `android:id` is added to elements of a drawable.
- The list and the editor are app fragments, because features must not know each other.

## Consequences

- A drawable needs a built debug APK to be drawn; before that the screens say so.
- One unresolved reference in any XML drawable fails the link of the list; the editor links only the
  file being edited, so it still works.
