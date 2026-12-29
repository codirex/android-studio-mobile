# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-29 by Claude Sonnet
5.6.

## 1. State

- `main` at `a3f7697`: PR #4 merged (plugin editor themes, T-013). CI was green on the PR; the run on
  the merge commit was not checked when this was written.
- The Hello sample is 1.2.0 (Java library template and a dark editor theme).
- Nothing about plugin themes, templates or events has been tried on a device (owner's job).

## 2. Next

1. Check the CI run on `a3f7697`.
2. The owner tries the theme: install the `hello-plugin-asmext` artifact with the `asm-debug-apk`
   build, pick the theme in the editor settings, reopen a file.
3. Then T-014 (languages) and T-015 (language servers; security design first).

## 3. Notes

- The catalog `codirex/asm-plugins` still has the sample 1.0.0.
- Plugin events reach only the editor's saves (idea I-008).
- Docs are stale in places (`README.md`, `docs/adr/README.md`): `.ai/knowledge/known-issues.md`.
- Agents cannot run Android code; Android-side behaviour is proven only by CI.
