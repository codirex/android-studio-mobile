# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-30 by Claude Sonnet
5.6.

## 1. State

- T-013 (editor themes), T-014 (languages) and T-015 (language servers) are merged into `main`.
- PR #5 (T-015) was merged at the owner's request as `9783273`. CI run 479 on `main` is green.
- The only conflict was `HANDOFF.md`.
- The owner reported on 2026-12-30 that the device trial was fine. It is not recorded whether that
  trial included the language server table in `docs/plugin-language-servers-testing.md`, which still
  marks every step as not run.

## 2. Next

1. Run (or record) the device table for language servers.
2. Update `.ai/coordination/TASKS.md` (T-013 to T-015) and `.ai/history/CHANGELOG.md`.

## 3. Notes

- The catalog `codirex/asm-plugins` still has the sample 1.0.0.
- Plugin events reach only the editor's saves (idea I-008).
- Docs are stale in places (`README.md`, `docs/adr/README.md`): `.ai/knowledge/known-issues.md`.
- Agents cannot run Android code; Android-side behaviour is proven only by CI.
