# Project status

Last verified: **2026-12-27**, `main` at the commit named in `HANDOFF.md`. Update this file when the
state changes; label every claim (see `.ai/README.md`).

## Build and tests

- CI (`ci.yml`, three jobs: layering and policies, build, sample plugin): **green** on `5472c9d` (run 456, 2026-12-26) and on `cb75421` (run 455: layering and policies, build including all unit tests, sample plugin). Verified by reading the runs' results.
- Local checks that hold at this commit (verified 2026-12-26): `tools/check_layering.py` passes for
  51 modules; `tools/check_policies.py` passes.
- Pure-Java unit tests run in CI for the JVM and Android modules (`:domain:*:test`,
  `testDebugUnitTest`, `:terminal:emulator:test`); PTY JNI tests run against a host-built library.

## What exists (built, CI-built; **not** verified on a device by an agent)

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
| Plugin system: host, permissions, install from file, icons, fragment panels, settings page, separate resources, multi-dex, sample plugin | built; **owner-stated 2026-12-26: it works on his device** | ADR-0049, `samples/hello-plugin` |
| Plugin catalog client (browse an https `index.json`, download with checksum, install through the normal prompt) | built; the default catalog `codirex/asm-plugins` exists with the sample plugin (T-002, verified 2026-12-27 by downloading it); the screen itself is not tried on a device | `docs/plugins.md`, `data/plugin/.../PluginCatalog.java` |
| UI restyled to the Figma file (`waritE8A6Ff8C8TnfvUA76`) | most screens done | `knowledge/known-issues.md` for gaps |

## Not built (see TASKS.md and IDEAS.md)

Plugin events (file saved, build finished), plugin extension points for languages/templates/themes
(the manifest can list them; the app does not consume them yet: unverified, check before relying),
package signing, update without restart, GitHub device-code login, a first release.

## External dependencies

- `codirex/asm-packages` provides the userland packages (separate repository).
- `codirex/asm-plugins` is the plugin catalog (separate repository, created 2026-12-27).
- Signing secrets and releases are the owner's (no release workflow exists on purpose).
