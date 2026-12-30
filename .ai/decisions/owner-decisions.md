# Decisions the owner stated (not ADRs)

All **owner-stated** (said in conversation with an agent, not independently checked). Dates are when
they were recorded, not necessarily when they were said. Treat them as standing until the owner changes
them, and keep this file append-only (mark old lines superseded instead of deleting).

- Project name and package: "Android Studio Mobile", `org.codirex.asm`, repository
  `codirex/android-studio-mobile`; started from scratch after stopping work on another IDE project.
- Wants a clear, strong, long-term architecture: separation of concerns, multi-module, latest Android
  approaches, no rushed work, a complete product. Wants to review release ordering if an advanced step
  depends on a later one.
- minSdk 24, targetSdk 28; distribution via GitHub Releases only.
- XML Views, not Compose. Sora editor with its TextMate engines ("the platform must be complete, with
  the best tools").
- The terminal runs as a separate process and is part of v1.0.0; userland packages are built by us on
  GitHub Actions from open Termux packages with the prefix `/data/data/org.codirex.asm/files/usr`.
- Projects live in `files/projects` and can be exported/imported as zip.
- Builds happen only on GitHub Actions (he cannot build locally).
- 2026-11-17: stop polishing templates and the terminal and move forward; light-mode screens dropped for
  now. Postponed: JDK 8/11 packages, arm/x86_64/i686 package builds, licence review before release.
- No first release yet and no signing/release workflow; he adds the signing secrets himself. Agents
  never handle his keystore, passwords or tokens.
- openjdk-25 is not to be built in asm-packages; jdt.ls is pinned to 1.61.0 on openjdk-21.
- On-device testing is his; agents proceed without waiting for it.
- 2026-12-06 order of work: onboarding, settings, Git, clangd/native analyzer (all built).
- 2026-12-10: the app should look like the Figma file (`waritE8A6Ff8C8TnfvUA76`); clean up the UI screen
  by screen.
- 2026-12-21 plugin system: plugins are full APK/DEX code; extension points are palette commands,
  languages and language servers, templates and themes, new panels, app-wide behaviour; distribution
  by both a GitHub catalog and a manual file; panels are `Fragment`s; plugins carry their own separate
  resources.
- **Superseded 2026-12-30 (see below).** Roadmap releases: v1.0.0 projects/templates/tree/editor/terminal; v1.2.0 Java LSP; v1.3.0 env vars,
  SDK manager, Gradle builds; v1.4.0 API info, log reader, XML LSP and resource completion; v1.5.0 UI
  designer; v1.6.0 string translator, asset studio; v2.0.0 Kotlin support.
- He merges his own branches into `main` (for example the SAF documents provider and APK install/share
  work, 2026-12-18), so other people's changes can appear at any time: always pull first.
- 2026-12-30: the project no longer follows the version roadmap; there is no approved plan yet.
