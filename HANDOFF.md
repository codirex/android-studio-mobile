# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-29 by Claude Sonnet
5.6.

## 1. State

- `main` at `8869e5e`: PR #2 and #3 merged (plugin project templates, T-004). CI green on `2240de1`
  (run 466) and `8869e5e` (run 467).
- Branch `feat/plugin-themes` (T-013): plugin editor themes and an editor-theme chooser in the editor
  settings; the Hello sample is 1.2.0 with a dark theme. CI run 468 green on `41b51b0` (all three
  jobs). Not merged yet.
- The one-off applier script (`tools/edit_plugin_themes.py`) ran and was removed, and so was its
  workflow.
- Nothing about plugin themes, templates or events has been tried on a device (owner's job).

## 2. Next

1. The owner reviews and merges `feat/plugin-themes`, then tries it: install the `hello-plugin-asmext`
   artifact with the `asm-debug-apk` build, pick the theme in the editor settings, reopen a file.
2. After the merge mark T-013 `Completed` in `TASKS.md`.
3. Then T-014 (languages) and T-015 (language servers; security design first).

## 3. Notes

- The catalog `codirex/asm-plugins` still has the sample 1.0.0.
- Plugin events reach only the editor's saves (idea I-008).
- Docs are stale in places (`README.md`, `docs/adr/README.md`): `.ai/knowledge/known-issues.md`.
- Agents cannot run Android code; Android-side behaviour is proven only by CI.
