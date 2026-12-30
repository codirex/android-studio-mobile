# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-29 by Claude Sonnet
5.6.

## 1. State

- T-014 (plugin languages) is merged into `main` from `feat/plugin-languages`. CI run 473 was green on
  the branch (`09b3933`); CI run 474 on `main` (`ba5a393`) is green.
- The Hello sample is 1.3.0 (template, editor theme and a `.hello` language).
- Nothing about plugin languages, themes, templates or events has been tried on a device (owner's job).

## 2. Next

1. The owner installs the `hello-plugin-asmext` artifact with the `asm-debug-apk` build and opens a
   `.hello` file.
2. T-015 is built on `feat/plugin-language-servers` (CI run 475 green). Merge when the owner says so.

## 3. Notes

- The catalog `codirex/asm-plugins` still has the sample 1.0.0.
- Plugin events reach only the editor's saves (idea I-008).
- Docs are stale in places (`README.md`, `docs/adr/README.md`): `.ai/knowledge/known-issues.md`.
- Agents cannot run Android code; Android-side behaviour is proven only by CI.
