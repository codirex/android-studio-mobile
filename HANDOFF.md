# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-30 by Claude Sonnet
5.6.

## 1. State

- T-013 (editor themes), T-014 (languages) and T-015 (language servers) are merged into `main`.
  CI run 479 on `main` is green.
- Owner-stated 2026-12-30: he tried and tested everything (T-008 closed). Per-step results were not
  recorded.

## 2. Next

1. The owner picks. T-007 (stale documents) is done. Suggested next: publish the newer sample to the catalog, then
   a first release.
2. The catalog `codirex/asm-plugins` still has the sample 1.0.0; publishing the newer one is pending.

## 3. Notes

- Plugin events reach only the editor's saves (idea I-008).
- Docs are stale in places (`README.md`, `docs/adr/README.md`): `.ai/knowledge/known-issues.md`.
- Agents cannot run Android code; Android-side behaviour is proven by CI and the owner's testing.
