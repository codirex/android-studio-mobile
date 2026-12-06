# ADR-0042: Project import/export and the settings screens

## Status

Accepted.

## Context

Projects live in the app's private storage (ADR-0012), so a person cannot back one up, move it to
another device or bring one in from a desktop. The IDE also had no place for choices: a few
screens kept their own values (the terminal text size) and nothing could be changed otherwise.

## Decision

### Import and export

- A project is exported as a zip archive with one top-level folder named after it. `build`,
  `.gradle` and `.cxx` are left out unless the person asks for them (a setting), so archives stay
  small. The IDE's own folder `.asm` is included: it holds the project's metadata, so an archive
  made here imports back exactly.
- Import accepts archives from other tools too. If the archive has no `.asm/project.properties`,
  the package name and the type are read from the Gradle files (`namespace`, `applicationId`,
  plugin ids); a wrong guess only labels the project.
- A single top-level folder that looks like a project (metadata or a build file inside) is
  flattened. A folder without those marks is kept as it is.
- Extraction refuses a name that leaves the target folder (zip-slip), skips macOS resource
  entries, and stops at fixed limits (entries and uncompressed size). A failed import removes the
  folder it created. The name comes from the file name; a number is added if it is taken.
- The port is `ProjectTransfer` in `domain:project`, implemented by `FileProjectTransfer` in
  `data:project` with `java.io` and `java.util.zip` only. The screens pass a `ContentResolver`
  stream from the system document picker, so no storage permission is needed.

### Settings

- The settings are a list of groups; each group is a page (a `PreferenceFragmentCompat`):
  Appearance (theme, language), Editor (text size, tab width, word wrap, line numbers), Terminal
  (text size, environment variables), Build and tools (Gradle sync, toolchain, SDK), Projects
  (export contents, templates) and About. The order goes from how the IDE looks, to how the tools
  behave, to the project and about pages.
- The pages live in `feature:settings`. A page that is only a door to another feature's screen
  (toolchain, SDK, environment, templates) asks the app through `SettingsNavigator`, so the feature
  stays independent (ADR-0003 rule 2).
- `AsmSettings` in `core:preferences` names every key with its default and offers typed readers.
  Modules that obey a setting read it there. A test in `feature:settings` checks that every key is
  on a page.
- Theme and language apply at once through AppCompat and are applied again at start-up by the
  application class. The editor reads its settings when its screen opens. The terminal text size
  keeps its own file ("terminal", `text_size_sp`) through a `PreferenceDataStore`, so pinch-to-zoom
  and the settings page always agree.

## Consequences

- A project can be backed up, moved and shared. Large projects take time to zip; the work runs off
  the main thread.
- A new setting is one key in `AsmSettings`, one entry in a page, and one reader.
- Not done: restoring open tabs and the Gradle cache from an archive, per-project settings,
  language-server settings.
