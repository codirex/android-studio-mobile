# Known issues and open questions

Each item: what, how it is known, what to do. Remove an item (move it to `lessons.md` if it taught
something) only after the fix is verified.

## Device testing

The owner stated on 2026-12-30 that he tried and tested everything. Per-feature results were not
recorded, and agents cannot run Android code, so later changes need CI and his testing again.

## Product decisions waiting for the owner

- `ProjectTransfer` limits an extracted zip to 4 GiB (a zip-bomb guard). Changing it is a product
  decision.
- asm-packages runs 32 and 33 (lemminx, kotlin-ls on JDK 21) are not published (T-006).

## Gaps against the Figma design (owner-asked redesign; known 2026-12-17)

No "Open folder"; the toolbar is still on top; no settings search; the dock has no selected state;
Git: no Unified/Split toggle, no "This file" history chip, no "signed in as" in the clone header;
layout designer: no font scale in the preview, no ties to a view that has no id.

## Technical debt frozen on purpose

The policy baseline (`tools/policy-baseline.json`) lists files that still use raw threads,
`renameTo` or in-place writes (for example `EditorFragment` uses raw threads). They are frozen, not
migrated; the baseline may only shrink.
