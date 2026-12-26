# Architecture

Overview and rules are in [`docs/ARCHITECTURE.md`](../../docs/ARCHITECTURE.md) and
[ADR-0003](../../docs/adr/0003-module-layering.md). This page is the quick map; **the build files and
`tools/check_layering.py` are the truth** (verified 2026-12-26: 51 modules, layering check passes).

## Layers and what each may depend on (enforced by `tools/check_layering.py`)

| Layer | May depend on | Android APIs |
|---|---|---|
| `app` | everything | yes |
| `feature:*` | `domain:*`, `core:*`, and of `terminal:*` only `:terminal:protocol` and `:terminal:view`; never another feature | yes |
| `domain:*` | other `domain:*` only | **no** (pure Java; the checker rejects Android imports and Android/Hilt build plugins) |
| `data:*` | `domain:*`, `core:*` | yes |
| `core:*` | other `core:*` | yes |
| `terminal:*` | `terminal:*`, `core:common` | yes |

Features talk to the app through small host interfaces implemented by `MainActivity`
([ADR-0010](../../docs/adr/0010-ui-foundation.md)); the app wires features together.

## Modules (from `settings.gradle.kts`, 2026-12-26)

- **app**: (the application module)
- **core**: `common`, `concurrency`, `fs`, `preferences`, `ui`, `storage`, `plugin-api`
- **data**: `project`, `template`, `environment`, `toolchain`, `sdk`, `plugin`
- **domain**: `common`, `editor`, `filetree`, `project`, `template`, `environment`, `toolchain`, `lsp`, `palette`, `xmlassist`, `javaassist`, `gradleassist`, `layoutdesigner`, `resmanager`, `sdk`, `setup`, `git`, `plugin`
- **feature**: `build`, `editor`, `preview`, `filetree`, `project`, `terminal`, `environment`, `toolchain`, `sdk`, `settings`, `onboarding`, `git`, `plugins`
- **terminal**: `bootstrap`, `emulator`, `protocol`, `pty`, `service`, `view`

## Processes

- The app's main process: UI, editor, project and data work.
- `:terminal` process: `terminal:service` runs sessions, the PTY (native code in `terminal:pty`), the
  userland installer, Git and Gradle launches, language servers. The UI talks to it through AIDL
  (`terminal:protocol`). [ADR-0006](../../docs/adr/0006-terminal-separate-process.md)
- `:preview` process: renders the layout designer's real preview
  ([ADR-0040](../../docs/adr/0040-real-preview.md)).

## Plugins (ADR-0049, verified in code)

`*.asmext` zip packages (`plugin.json`, `classes*.dex`, optional resources APK) loaded by
`data:plugin` (`PluginHost`, one filtering `DexClassLoader` per plugin) against the API in
`core:plugin-api`; manifest and catalog index models in `domain:plugin`; screens in `feature:plugins`;
wiring in `app` (`PluginSupport`, `PluginsController`, `CatalogController`). Catalog and publishing:
[`docs/plugins.md`](../../docs/plugins.md). Sample plugin: `samples/hello-plugin` (its own Gradle build,
built by the `sample-plugin` CI job).
