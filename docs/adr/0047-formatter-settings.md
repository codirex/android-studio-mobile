# ADR-0047: What the formatter settings do

Status: accepted

## Context

The Formatters page stored its choices but nothing read them: the Format action always asked the
Java server for a 4 space layout, and Kotlin and XML had no settings at all. Two of the engine
choices (google-java-format, ktlint) are not installed in the userland, so choosing them could
never work.

## Decision

- Every format request first sends the language's settings to its server with
  `workspace/didChangeConfiguration`, so a change applies at once and no server is restarted.
- **Java:** jdt.ls with an Eclipse formatter profile written from the style (Google: 2 spaces,
  AOSP: 4 spaces, continuation of two units, 100 columns). The engine row lists only Eclipse JDT.
- **Kotlin:** ktfmt inside kotlin-ls. Kotlin lang maps to ktfmt's 4 space dropbox style, Meta to
  facebook, Google to google; the "remove unused imports" row is ktfmt's option. The engine row
  lists only ktfmt.
- **XML:** lemminx with `splitAttributes` (one per line), `spaceBeforeEmptyCloseTag`,
  `preservedNewlines` and `maxLineWidth`. "Wrap" and "keep" behave the same: lemminx does not
  reflow attributes. The Android attribute order is applied by the app after the server
  (`AndroidAttributeOrder`), on layouts, drawables, menus and the manifest.
- **Format on save** formats the shown file when the editor leaves the screen, never while typing.
  Trim trailing spaces and the final newline are applied when the text is saved (`TextTidy`).
- The Java "organize imports" row runs the organize action after a manual format.

## Consequences

Formatting needs the language server of the file to be ready; without it nothing happens
(quietly on save). The settings take effect for the next format, not for text already formatted.
