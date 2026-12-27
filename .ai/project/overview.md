# Project overview

**Android Studio Mobile (ASM)**: an Android development environment that runs on Android itself.
Project creation from templates, a code editor, a real terminal with a userland, Gradle builds, language
servers, Git, a layout designer with a real preview, and a plugin system. Repository:
`codirex/android-studio-mobile` (public, Apache 2.0). Owner: Ahmed Masoud (GitHub `codirex`).

Status: **pre-alpha, no release** (README and ROADMAP are older than the code; see
`knowledge/known-issues.md`). The owner does not want a first release yet.

## Platform (verified: README, ADR-0002)

| | |
|---|---|
| Package | `org.codirex.asm` |
| minSdk / targetSdk | 24 / 28 (28 on purpose: the terminal executes files from its data directory) |
| Distribution | GitHub Releases only, not Google Play |
| Languages | Java 17 for app code; the UI is XML Views (not Compose) |

## Stack (verified: README, `gradle/libs.versions.toml`, `build-logic`)

AGP 9.3.1, Gradle 9.5.0 (installed by CI; no wrapper is committed, ADR-0008), JDK 17, Build Tools 36,
Material Components 1.14.0, Sora Editor (TextMate highlighting), Hilt, AndroidX ViewModel/Lifecycle/
Preferences/Startup, Clotho (the owner's concurrency library) for heavy work, Codirex Trace for log
reading (planned).

## Related repositories

| Repository | What |
|---|---|
| `codirex/asm-packages` | Builds the Termux-based userland packages (git, gh, JDKs, clang, cmake, gradle, language servers ...) on GitHub Actions and publishes them with a package index and a GPG key. Only aarch64 is built. |
| `codirex/clotho` | The owner's concurrency library |
| `codirex/codirex-trace` | Log tracing (Gradle plugin and viewer APK) |
| `codirex/asm-plugins` | The default plugin catalog: `index.json`, `packages/*.asmext`, workflow `publish-sample.yml` builds the sample plugin from this repository and publishes it (created 2026-12-27) |

## Roadmap (owner-stated; `docs/ROADMAP.md` has the original list)

v1.0.0 projects, templates, tree, editor, terminal; v1.2.0 Java LSP; v1.3.0 env vars, SDK manager,
Gradle builds; v1.4.0 API info, log reader, XML LSP and resource completion; v1.5.0 UI designer;
v1.6.0 string translator, asset studio; v2.0.0 Kotlin support. Much of this is already built, but no
release is planned until the owner decides (see `owner-decisions.md`).
