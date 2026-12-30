# Significant changes (newest first)

Append at the top when a notable change lands. Commit hashes are from `git log` (verified). History
in this repository's Git starts on 2026-12-07; earlier work is only known from the owner and the ADRs.

## 2026-12-30
- Refreshed README, ROADMAP, ADR indexes and statuses, and known issues (T-007).
- Language servers from plugins (T-015, ADR-0050) merged (PR #5, `9783273`; CI run 479 green on `main`).
  The owner reported trying the server; per-step device results were not recorded.

## 2026-12-29
- Plugin languages (T-014): TextMate grammars from plugins, Hello sample 1.3.0 (CI run 473 green on
  the branch).
- Editor themes from plugins and an editor-theme chooser (T-013), Hello sample 1.2.0 (PR #4, merge
  `a3f7697`; CI green on the PR).
- Plugin project templates (T-004 part 1): `PluginTemplates` in `data:plugin`, `AddedTemplates` in
  `domain:template` (PR #2, merge `1aa5e99`; review fixes `bdd89b4`; CI green on the branch).
- Hello sample 1.1.0 carries a Java library template (PR #3, merge `2240de1`).

## 2026-12-28
- Plugin events delivered (T-003): `AppEvents` in `domain:common` (8 tests), saves from the editor and
  finished builds of the build screen raise events, `MainActivity` reports a project closed when the person
  returns to the project list, `PluginSupport` passes them to the plugins on the main thread
  (`aea0056`, `7b0cae4`, `d14245e`; CI run 460 green).

## 2026-12-27
- Created `codirex/asm-plugins` (public): `index.json`, `packages/`, and the workflow `publish-sample.yml`
  that builds `samples/hello-plugin` and updates the index. First run succeeded and the sample plugin is
  listed (T-002).

## 2026-12-26
- Plugin catalog client: `PluginCatalog` (https index, size and SHA-256 checked downloads), catalog screen,
  update marking, `tools/plugin_index.py`, `docs/plugins.md` (`b69b28f`, `d9e614e`; CI run 455 green).
- Shared agent memory system added: `AGENTS.md`, `.ai/`, `HANDOFF.md`, `IDEAS.md`.

## 2026-12-25
- Fix: a plugin's code in `classes2.dex` and later was never loaded ("entry class not found").
  The packer keeps all dex files and `DexCodeLoader` loads them (`4b8075a`); the error now carries
  the real reasons (`e81d501`); CI checks the entry class is in the package (`90c9f50`).
- Sample plugin `samples/hello-plugin` with its own Gradle build and a CI job (`38ca5cb`, `0d204bd`).
- Plugin resources (separate APK) and Fragment panels (`4debba1`).

## 2026-12-23
- Plugin settings page drawn from `plugin.json` (`43536fa`); plugin icons and card UI (`3c0d023`, `a575d22`).

## 2026-12-22
- Plugin host (filtered class loader, permission-checked context, crash isolation), palette commands,
  editor/project access, and the plugins screen (`10b3a31` .. `6f5383e`).

## 2026-12-21
- ADR-0049 plugin system and `domain:plugin`, `core:plugin-api`, `data:plugin` (`11637c9`, `df6558f`).
- ADR-0048: `AtomicFiles`, policy check with a baseline, raw-thread freeze (`e79c47f`, `6d444a8`, `3decb52`).
- Audit phase 1-3 work: PTY close sends SIGHUP then SIGKILL, installer cancel, session limit, save race
  fix, CI runs all domain tests and the PTY JNI tests (`ac06cd9`, `6bdaf44`, `f43aec7`).

## 2026-12-13 .. 2026-12-20
- Settings: formatters, build options, native options (ADR-0046, ADR-0047, 2026-12-13/14).
- UI restyle to the Figma file across onboarding, settings, Git, build, toolchain, workspace.
- Layout designer: drag and drop, preview presets, constraints, guidelines, chains, bias, snapping.

## 2026-12-07 .. 2026-12-12
- Git support (ADR-0044), clangd and native analysis (ADR-0045, 2026-12-09), first-run setup (ADR-0043),
  device-build fixes for arm64.
