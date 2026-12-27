# Known issues and open questions

Each item: what, how it is known, what to do. Remove an item (move it to `lessons.md` if it taught
something) only after the fix is verified.

## Stale documents (verified 2026-12-26 by reading them)

- `README.md` still says "pre-alpha ... Still to do for v1.0.0: the template manager screens,
  highlighting for XML, Gradle, JSON and Markdown, and the final userland"; the code has far more
  (see `STATUS.md`). `docs/ROADMAP.md` is the original plan, not the state.
- `docs/adr/README.md` index stops at ADR-0031; ADRs 0032-0049 exist. Two ADRs are numbered 0026.
- Many ADRs say `Proposed` although implemented. Task: T-007.

## Not verified on a device (owner tests)

Everything except the plugin system (owner: works, 2026-12-26) has been built by CI but never run by
an agent. Likely trouble spots named earlier: running clangd and git through `termux-exec`
(`sh -c exec`), jdt.ls `.classpath` import, AAR artifact views with AGP 9, the hidden `AssetManager`
reflection in the layout preview, userland clang with the NDK sysroot, the Termux `aidl` 17.0.0.1 with
AGP arguments, the first Gradle run after AGP downloads the NDK/CMake mid-run. The catalog screen
and a download by the app itself are untried too (the catalog files were checked by downloading them).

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
