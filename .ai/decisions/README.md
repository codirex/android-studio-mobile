# Decisions

Technical and architectural decisions are ADRs in [`docs/adr/`](../../docs/adr/README.md), one file
each, numbered in order. **Next free number: 0050.** Do not edit an accepted ADR to change its meaning;
write a new one that supersedes it. Decisions the owner gave in conversation and that are not ADRs
are in [`owner-decisions.md`](owner-decisions.md).

Notes (verified 2026-12-26):

- Two ADRs share the number 0026 (`lexer-highlighting`, `textmate-highlighting`); the TextMate one is
  the one the code follows.
- Many ADRs still say `Proposed` although the code implements them; the status field lags behind the
  code. The code is the truth (see `AGENTS.md`).
- `docs/adr/README.md` has an index that stops at 0031.

## Index (generated from the ADR files, 2026-12-26)

| ADR | Title | Status in the file |
|---|---|---|
| [0001](../../docs/adr/0001-record-architecture-decisions.md) | Record architecture decisions | Accepted |
| [0002](../../docs/adr/0002-toolchain-and-platform.md) | Toolchain and platform | Accepted |
| [0003](../../docs/adr/0003-module-layering.md) | Module layering | Accepted |
| [0004](../../docs/adr/0004-concurrency-clotho.md) | Concurrency with Clotho | Accepted. The realm scoping details in point 3 are proposed. |
| [0005](../../docs/adr/0005-ui-views-and-editor.md) | UI toolkit and editor | Accepted |
| [0006](../../docs/adr/0006-terminal-separate-process.md) | The terminal runs in a separate process | Accepted |
| [0007](../../docs/adr/0007-bootstrap-from-termux-packages.md) | Userland built from termux-packages | Accepted |
| [0008](../../docs/adr/0008-ci-on-github-actions.md) | Builds and releases run on GitHub Actions | Accepted |
| [0009](../../docs/adr/0009-hilt-with-annotation-processing.md) | Hilt with annotation processing, Java first | Proposed |
| [0010](../../docs/adr/0010-ui-foundation.md) | UI foundation | Proposed |
| [0011](../../docs/adr/0011-ports-and-file-access.md) | Domain ports and low-level file access | Proposed |
| [0012](../../docs/adr/0012-project-storage.md) | Where projects live and how they are identified | Proposed |
| [0013](../../docs/adr/0013-open-project-and-file-tree.md) | Opening a project and browsing its files | Proposed |
| [0014](../../docs/adr/0014-editor-tabs-and-workspace.md) | The editor, its tabs and the project workspace | Proposed |
| [0015](../../docs/adr/0015-create-and-delete-entries.md) | Creating, renaming and deleting files and folders | Proposed |
| [0016](../../docs/adr/0016-syntax-highlighting.md) | Syntax highlighting | Proposed |
| [0017](../../docs/adr/0017-project-templates.md) | Project templates | Proposed |
| [0018](../../docs/adr/0018-restore-open-tabs.md) | Restoring the open tabs | Proposed |
| [0019](../../docs/adr/0019-move-entries.md) | Moving files and folders | Proposed |
| [0020](../../docs/adr/0020-terminal-emulator.md) | Our own terminal emulator | Proposed |
| [0021](../../docs/adr/0021-custom-templates.md) | Custom templates | Proposed |
| [0022](../../docs/adr/0022-bootstrap-installer.md) | Installing the userland from a bootstrap archive | Proposed |
| [0023](../../docs/adr/0023-pty-native.md) | Pseudo-terminals in native code | Proposed |
| [0024](../../docs/adr/0024-terminal-service.md) | The terminal service and its protocol | Proposed |
| [0025](../../docs/adr/0025-terminal-view.md) | The terminal view | Proposed |
| [0026](../../docs/adr/0026-lexer-highlighting.md) | Highlighting with our own lexers | Proposed |
| [0026](../../docs/adr/0026-textmate-highlighting.md) | Highlighting with TextMate grammars | Proposed |
| [0027](../../docs/adr/0027-toolchain-jdk.md) | The toolchain and JDK management | Proposed |
| [0028](../../docs/adr/0028-environment-variables.md) | Custom environment variables of the terminal | Proposed |
| [0029](../../docs/adr/0029-gradle-tasks.md) | Running Gradle tasks from the IDE | Proposed |
| [0030](../../docs/adr/0030-android-sdk-manager.md) | The Android SDK manager | Proposed |
| [0031](../../docs/adr/0031-java-language-server.md) | Java language server in the userland | Accepted |
| [0032](../../docs/adr/0032-gradle-build-screen.md) | Gradle build screen with parsed output | Accepted |
| [0033](../../docs/adr/0033-xml-language-server.md) | XML language server (LemMinX) | Accepted |
| [0034](../../docs/adr/0034-design-system.md) | Design system and theme | Accepted |
| [0035](../../docs/adr/0035-command-palette.md) | Command palette | Accepted |
| [0036](../../docs/adr/0036-android-xml-completion.md) | Android XML completion | Accepted |
| [0037](../../docs/adr/0037-gradle-sync.md) | Gradle sync for the Java language server | Accepted |
| [0038](../../docs/adr/0038-library-views-and-attributes.md) | Library views and `app:` attributes in layouts | Accepted |
| [0039](../../docs/adr/0039-override-completion.md) | Override completion from the class files | Accepted |
| [0040](../../docs/adr/0040-real-preview.md) | Real preview of layouts | Accepted |
| [0041](../../docs/adr/0041-drawable-editor.md) | Drawable renderer and editor |  |
| [0042](../../docs/adr/0042-project-transfer-and-settings.md) | Project import/export and the settings screens |  |
| [0043](../../docs/adr/0043-first-run-setup.md) | First-run setup with one script | Accepted |
| [0044](../../docs/adr/0044-git-support.md) | Git support with its own screens | accepted (in progress) |
| [0045](../../docs/adr/0045-clangd-and-native-analysis.md) | C and C++ language support with clangd | accepted (in progress) |
| [0046](../../docs/adr/0046-gradle-run-options.md) | Gradle runs follow the settings of the app |  |
| [0047](../../docs/adr/0047-formatter-settings.md) | What the formatter settings do | accepted |
| [0048](../../docs/adr/0048-background-work-and-atomic-writes.md) | Background work and atomic writes | accepted |
| [0049](../../docs/adr/0049-plugin-system.md) | The plugin system | proposed (the manifest and the index are built; the loader and the extension points follow) |
