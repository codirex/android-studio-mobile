# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-30 by Claude Sonnet
5.6.

## 1. State

- T-013 (editor themes), T-014 (languages) and T-015 (language servers) are merged into `main`.
- PR #5 (T-015) was merged at the owner's request as `9783273`. CI run 479 on `main` is green.
- The only conflict was `HANDOFF.md`.
- The owner reported on 2026-12-30 that he tried the language server. Results per step of
  `docs/plugin-language-servers-testing.md` were not recorded; its table still says not run.

## 2. Next

1. Refresh `.ai/coordination/STATUS.md` and the header of the testing document for the merge.
2. No T-013 to T-015 work is left open in `TASKS.md`; the owner picks the next task.

## 3. Notes

- The catalog `codirex/asm-plugins` still has the sample 1.0.0.
- Plugin events reach only the editor's saves (idea I-008).
- Docs are stale in places (`README.md`, `docs/adr/README.md`): `.ai/knowledge/known-issues.md`.
- Agents cannot run Android code; Android-side behaviour is proven only by CI.
