# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-26 by Claude Sonnet
5.5 (updated 2026-12-28 for the plugin events). A new agent can continue from this file without the
earlier conversation.

## 1. Last confirmed state

- Branch `main` of `codirex/android-studio-mobile`. Last code commit `d9e614e`
  ("feat(plugins): browse the catalog from the plugins screen"); `cb75421` removed the one-off applier.
  Since then: the plugin events (`aea0056`, `7b0cae4`, `d14245e`) and documents (`5472c9d` the shared-memory
  files and the later updates).
- **CI run 460 on `d14245e` is green** (layering and policies, build with all unit tests, sample
  plugin); runs 455 and 456 before it too. Verified by reading the runs.
- The owner reported that the plugin system (2026-12-26) and the catalog (2026-12-27) work on his device
  (owner-stated). The plugin events have not been tried on a device.

## 2. Done this session (verified)

- Found and fixed why the sample plugin reported "entry class not found": its APK had four dex files and
  only `classes.dex` was packed. Fixed in the packer, the loader and the error message; CI now checks it
  (`e81d501`, `90c9f50`, `4b8075a`; CI run 452 green).
- Built the plugin catalog client end to end (T-001): `PluginCatalog` with 12 passing local unit tests,
  the catalog screen, `CatalogController`, wiring into the plugins screen, docs and the index tool
  (`b69b28f`, `d9e614e`).
- Added this shared-memory system.
- 2026-12-28: plugin events (T-003): `AppEvents` (`domain:common`, 8 tests) is raised by the editor's saves and
  by finished builds of the build screen; `MainActivity` reports a closed project; `PluginSupport` hands the
  events to the plugins on the main thread. `docs/plugins.md` has an Events section.
- 2026-12-27: created the catalog repository `codirex/asm-plugins` and published the sample plugin in it
  through its workflow `publish-sample.yml` (run 1 green; index and package downloaded and checked).

## 3. Files changed this session

`data/plugin`: `PluginHost.java`, `DexCodeLoader.java`, new `PluginCatalog.java`, `HttpSource.java`,
`UrlSource.java`, test `PluginCatalogTest.java`. `feature/plugins`: new `Catalog*.java`, layouts
`fragment_catalog.xml`, `item_catalog.xml`, `strings_catalog.xml` (en, ar); edited `PluginsFragment.java`,
`PluginsHost.java`, `fragment_plugins.xml`. `app`: new `CatalogController.java`; edited `MainActivity.java`,
`PluginsController.java`. `samples/hello-plugin/plugin/build.gradle.kts`. `.github/workflows/ci.yml`.
`docs/plugins.md`, `docs/adr/0049-plugin-system.md`, `tools/plugin_index.py`. For the events: `domain/common` `AppEvents`
(+ test), `EditorViewModel`, `BuildViewModel`, `feature/build/build.gradle.kts`, `PluginSupport`, `MainActivity`. Shared-memory files.
New repository `codirex/asm-plugins` (`README.md`, `index.json`, `packages/`, `.github/workflows/publish-sample.yml`).

## 4. Unfinished tasks

See `.ai/coordination/TASKS.md`: T-004, T-005, T-006 (blocked on the owner),
T-007 .. T-012 (planned, low priority), T-008 (the owner's device testing).

## 5. Problems and obstacles

- Plugin events reach only the editor's saves; the layout designer, drawable editor and resources manager
  do not report theirs (I-008). A project closed is reported when the person returns to the project list;
  after the activity is recreated (rotation) the close of the already open project is not reported.
- Docs are stale in places (`README.md`, `docs/adr/README.md`): `.ai/knowledge/known-issues.md`.
- The agent that wrote this could not run Android code; everything Android-side is proven only by CI.

## 6. Test results

- CI run 460 (`d14245e`), 456 and 455: all jobs success.
- Local (JDK, no Android): `PluginCatalogTest` 12/12, `PluginHostTest` 13/13, plus the earlier plugin
  tests (65 in `data/plugin`+`domain/plugin` at the time of the multi-dex change).
- `tools/check_layering.py` (51 modules) and `tools/check_policies.py` pass.
- Catalog repository: `publish-sample.yml` run 1 succeeded; the index and the package were downloaded
  from raw.githubusercontent.com and the SHA-256 and size match the index.
- Not tested on a device: the plugin events (needs a plugin that listens; the sample does not).

## 7. Git state

`main`, tracking `origin/main`, no other branches known. The owner merges his own branches, so pull
first. Relevant commits: `b69b28f`, `79a201d` (applier), `d9e614e` (bot commit), `cb75421`, `5472c9d`
(memory files), `aea0056`, `7b0cae4`, `d14245e` (events), and the commit that adds this update.

## 8. Changes not pushed to GitHub

None. (The agent's sandbox clone in `/tmp/w` is a scratch copy and is not a source of truth.)

## 9. Suggested next step

1. To publish another version or plugin to the catalog: run the workflow in `codirex/asm-plugins`, or add
   the package and run `python3 tools/plugin_index.py <file> --url <https url> --index index.json` there.
2. Then T-004 (languages, templates, themes) or another task the owner prefers; read ADR-0049 first.
   A sample plugin that listens to the events would let the owner test T-003.
3. Keep `TASKS.md`, this file and `STATUS.md` current; run both tools checks before every push.
