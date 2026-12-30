# Project status

Last verified: **2026-12-30**, `main` at the commit named in `HANDOFF.md`. Update this file when the
state changes; label every claim (see `.ai/README.md`).

## Build and tests

- CI (`ci.yml`, three jobs: layering and policies, build, sample plugin): **green** on `main` after the T-015 merge (run 479, 2026-12-30, as recorded in the handoff of that merge).
- Local checks (verified 2026-12-26): `tools/check_layering.py` passes for
  51 modules; `tools/check_policies.py` passes.
- Pure-Java unit tests run in CI for the JVM and Android modules (`:domain:*:test`,
  `testDebugUnitTest`, `:terminal:emulator:test`); PTY JNI tests run against a host-built library.

## Device testing

**Owner-stated 2026-12-30: he tried and tested everything.** No per-feature or per-step results were
recorded, and no agent has run the app on a device.

## What exists (built and CI-built)

| Area | State | Where to look |
|---|---|---|
| Projects, templates, file tree, editor with tabs, auto-save | built | ADR-0012..0019, 0021 |
| Terminal (own emulator, PTY, separate process, userland installer) | built | ADR-0006, 0020..0025 |
| Toolchain: JDKs, env vars, SDK manager, Gradle build screen and sync | built | ADR-0027..0030, 0032, 0037, 0046 |
| Language servers: Java (jdt.ls), XML (lemminx), Kotlin (kotlin-ls), C/C++ (clangd) | built; lemminx and kotlin-ls on JDK 21 await publication (T-006) | ADR-0031, 0033, 0045 |
| XML/Gradle/Java assist, command palette, problems, search, resources manager | built | ADR-0035, 0036, 0038, 0039 |
| Layout designer with real preview, drawable editor | built | ADR-0040, 0041 |
| First-run setup, settings (editor, formatters, build, native, appearance), project transfer | built | ADR-0042, 0043, 0047 |
| Git (changes, commit, diff per hunk, history, branches, remotes, publish, clone) | built | ADR-0044 |
| Plugin system: host, permissions, install from file, icons, fragment panels, settings page, separate resources, multi-dex, sample plugin | built | ADR-0049, `samples/hello-plugin` |
| Plugin events (project opened and closed, file saved by the editor, build finished) | built (T-003) | `docs/plugins.md`, `domain/common/.../AppEvents.java` |
| Plugin project templates (T-004) | merged (PR #2, #3) | `docs/plugin-templates.md`, `data/plugin/.../PluginTemplates.java` |
| Plugin editor themes (T-013) | merged (PR #4) | `docs/plugin-themes.md`, `data/plugin/.../PluginThemes.java` |
| Plugin languages (T-014), highlighting only | merged | `docs/plugin-languages.md`, `data/plugin/.../PluginLanguages.java` |
| Plugin language servers (T-015) | merged (PR #5) | ADR-0050, ADR-0051, `docs/plugin-language-servers-testing.md` |
| Plugin catalog client (browse an https `index.json`, download with checksum, install through the normal prompt) | built; default catalog `codirex/asm-plugins` | `docs/plugins.md`, `data/plugin/.../PluginCatalog.java` |
| UI restyled to the Figma file (`waritE8A6Ff8C8TnfvUA76`) | most screens done | `knowledge/known-issues.md` for gaps |

## Not built (see TASKS.md and IDEAS.md)

Package signing, update without restart, GitHub device-code login, a first release.

## External dependencies

- `codirex/asm-packages` provides the userland packages (separate repository).
- `codirex/asm-plugins` is the plugin catalog (separate repository, created 2026-12-27).
- Signing secrets and releases are the owner's (no release workflow exists on purpose).
