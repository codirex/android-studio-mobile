# ADR-0049: The plugin system

Status: proposed (the manifest and the index are built; the loader and the extension points follow)

## Context

The IDE should be extended by other people without changing the app: commands, languages and
language servers, templates and themes, new panels, and behaviour across the whole app. The
decision of December 2026 is that a plugin is **real code** (a DEX file of Java or Kotlin loaded at
run time), because commands and panels need logic, and that plugins come **both from a catalog on
GitHub and from a file** on the device.

Code that runs inside the app has every permission the app has: its files, the tokens in the git
vault, the network. No design can change that without moving the plugin to another process, and a
panel (a `View`) cannot cross a process. So the design below limits what a plugin is *shown* and
what it is *told*, makes the person decide knowingly, and keeps a broken plugin from breaking the
IDE. It does not make a hostile plugin harmless, and the install prompt says so.

## Decision

**Package.** A plugin is a ZIP named `*.asmext` with, at the root: `plugin.json` (the manifest,
`PluginManifest`), `classes.dex` (optional: a plugin may carry only data), and the data files the
manifest names under `provides` (TextMate grammars, theme files, template folders). An optional `icon` in the manifest names a PNG, WebP or JPEG of at most
256 KB in the package; it is shown in the plugin list and the install prompt (a default puzzle-piece icon when
absent). A path that is
absolute, contains `..` or `\` is refused. The id is reverse domain style (`com.example.name`).

**Permissions.** The manifest lists what the plugin needs (`commands`, `editor.read`,
`editor.write`, `project.read`, `project.write`, `terminal`, `network`, `panels`, `languages`,
`templates`, `themes`, `events`, `settings`). The person approves them at install; the host checks
the permission at every call of the plugin API and throws `SecurityException` otherwise. The risky
ones (`editor.write`, `project.write`, `terminal`, `network`) are shown first and in a different
colour. Data in `provides` needs its permission too.

**API version.** The plugin API is versioned by one integer (`PluginManifest.API_VERSION`, 1). A
plugin says `minApi`; a newer one than the IDE offers is listed but cannot be installed.
Compatible changes (new methods, new permissions) keep the number; a breaking change raises it and
the old number is kept working for as long as the ADR that raises it says.

**Modules** (to be added in this order):
- `domain:plugin` (pure JVM): `PluginManifest`, `PluginPermission`, `PluginVersion`,
  `PluginIndex`, `PluginException`, and the contribution types the features read.
- `core:plugin-api` (Android library, almost no logic): what a plugin compiles against:
  `AsmPlugin`, `PluginContext`, the registries it can use. It is published so authors can depend
  on it, and only its packages are visible to plugin code (next point).
- `data:plugin`: reads packages, verifies them, loads the code, keeps the state of each plugin in
  `files/plugins/<id>/`, and implements `PluginContext` for the host.
- `feature:plugins`: the screen of installed and available plugins. `app` composes it and lets the
  command palette, the dock and the editor read the contributions.

**Loading.** One `DexClassLoader` per plugin. Its parent is a filtering loader that shows the
plugin only `java.*`, `android.*`, `androidx.*` and the packages of `core:plugin-api`; the app's own
classes are not visible, so a plugin cannot call them by name. (Reflection through the framework
can still reach more; this is a speed bump, not a wall.) The `.dex` is copied to the plugin's folder
and made read-only before it is loaded, as Android 14 requires.

**Lifecycle and isolation.** `onLoad(PluginContext)` runs once on the main thread (nothing can
interrupt a slow one, so it is only logged); `onUnload()` when the plugin is disabled or removed. Every call from the host into plugin
code goes through a guard that catches `Throwable`; a plugin that throws three times in one session
is disabled and the person is told. A plugin that blocks the main thread cannot be stopped
(Android has no way to kill a thread), which is why work belongs on the `Executor` the context
offers.

**Distribution.** (1) A catalog: a JSON file (`PluginIndex`) in a public GitHub repository, like
the package index of asm-packages. Each entry has an https URL and the package's SHA-256; the app
downloads, checks the hash, then installs. (2) A file: the person picks a `*.asmext`; the prompt
says the file did not come from a catalog. Neither is signed in this version. The hash protects
against a corrupted or swapped download, not against a malicious author.

**Settings and state.** A plugin has a private folder and a private `SharedPreferences`; it cannot
read another plugin's. Enabled/disabled, the approved permissions and the crash count are kept by
the host, not by the plugin.

### Resources and panels

A plugin may carry its own resources: `resources` in `plugin.json` names an APK inside the package
(built with aapt2 or taken from a Gradle module). `PluginContext.pluginContext()` is a context over
that APK, so layouts, drawables and strings work as in any app. The resources stay **separate** from
the IDE's: the plugin's theme is `PluginTheme` when the APK defines one, else a plain platform theme
of the IDE's light or dark mode, and the IDE's libraries (Material, AppCompat) are not in the
plugin's resource table, so layouts use the framework's widgets and the plugin's own views.

A panel is a `Fragment` made by the plugin's `PanelFactory` and shown full screen from the command
palette. The fragment's class lives in the plugin's code, which the IDE cannot reload after the app
was killed, so then the IDE makes a fresh one. Its callbacks run on the IDE's main thread without a
guard: a failure while the panel opens is caught and counted against the plugin, a later one is not.

### Settings page

A plugin with the `settings` permission may list `settings` in `plugin.json`: a `key`, a
`type` (`boolean`, `string` or `choice`), a `title`, an optional `summary`, a `default` and, for a
choice, its `choices`. The IDE draws the page (from the plugins screen: tap the plugin, then
Settings) and keeps each value in the plugin's own preferences under its key, so the plugin reads
it with `PluginContext.preferences()`. The page is data, not code: it works while the plugin is off.

## The catalog client

The plugins screen has a **Browse the catalog** button. `PluginCatalog` (in `data:plugin`) reads an
`index.json` ([`PluginIndex`]) from an https address, by default `PluginCatalog.DEFAULT_ADDRESS`
(a repository `codirex/asm-plugins`); the person can change the address in the catalog screen.
A tap downloads the package of the newest version of that plugin into the cache, refuses it unless
its size and SHA-256 match the entry, and hands the file to the normal install prompt, which shows
what the plugin asks for. Plain http is refused, also after a redirect; an index is limited to
1 MB and a package to 32 MB. The screen marks a plugin as installed, as having an update (a newer
version than the installed one) or as needing a newer IDE. The checksum protects against a damaged
or swapped package, not against a catalog whose owner is hostile; that is why the install prompt
stays and why signing is still an open item. Index format and publishing: `docs/plugins.md`.

## Consequences

- A plugin is trusted code. The install prompt must say that plainly, and the catalog should be
  curated by the person who runs it.
- Panels and app-wide behaviour force in-process code. If a later version needs a real sandbox, it
  can run plugins without panels in a separate process behind the same API.
- Plugin authors need a build recipe (a Gradle module that depends on `core:plugin-api` and runs
  `d8` to make `classes.dex`); a sample plugin and a short guide are part of the work.
- `domain:plugin` reads JSON through `domain:lsp`'s `Json` for now; moving it to `domain:common` is
  a cleanup for later.

## Open items

- Signing of packages and of the catalog index.
- The default catalog repository `codirex/asm-plugins` exists since 2026-12-27 and lists the sample plugin
  (its workflow `publish-sample.yml` builds and publishes it); more plugins are added by the owner.
- Updating a plugin while the IDE runs (this version: restart to apply).
- Per-plugin resource limits.
