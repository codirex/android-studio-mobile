# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-29 by Claude Sonnet
5.6.

## 1. State

- `main` at `1aa5e99`: PR #2 merged (plugin project templates, T-004 part 1). CI was green on its last
  branch commit `bdd89b4`; the run on the merge commit was not checked.
- Branch `feat/sample-template`: the Hello sample (1.1.0) carries a Java library template. Its build is
  unverified until CI. The template passes `TemplateValidator` locally.
- Nothing about plugin templates or events has been tried on a device (owner's job).

## 2. Next

1. Check CI for `feat/sample-template`; the owner merges. Then he can install the `hello-plugin-asmext`
   artifact with the `asm-debug-apk` build and look for "Hello Java library".
2. Rest of T-004: themes, grammars, language servers.
3. Possible: a total size limit across plugin templates (today it is per template); a "plugin" label in
   the template list (they show as built-in).

## 3. Notes

- `STATUS.md` and `.ai/history/CHANGELOG.md` were not updated for plugin templates.
- The catalog `codirex/asm-plugins` still has the sample 1.0.0.
- Plugin events reach only the editor's saves (idea I-008).
- Docs are stale in places (`README.md`, `docs/adr/README.md`): `.ai/knowledge/known-issues.md`.
- Agents cannot run Android code; Android-side behaviour is proven only by CI.
