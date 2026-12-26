# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-26 by Claude Sonnet
5.5. A new agent can continue from this file without the earlier conversation.

## 1. Last confirmed state

- Branch `main` of `codirex/android-studio-mobile`. Last code commit `d9e614e`
  ("feat(plugins): browse the catalog from the plugins screen"); `cb75421` removed the one-off applier.
  This session's final commit adds the shared-memory files (`AGENTS.md`, `.ai/`, `HANDOFF.md`, `IDEAS.md`).
- **CI run 455 on `cb75421` is green** (layering and policies, build with all unit tests, sample
  plugin). Verified by reading the run's jobs.
- The owner reported on 2026-12-26 that the plugin system works on his device (owner-stated). The
  catalog screen has not been run by anyone yet.

## 2. Done this session (verified)

- Found and fixed why the sample plugin reported "entry class not found": its APK had four dex files and
  only `classes.dex` was packed. Fixed in the packer, the loader and the error message; CI now checks it
  (`e81d501`, `90c9f50`, `4b8075a`; CI run 452 green).
- Built the plugin catalog client end to end (T-001): `PluginCatalog` with 12 passing local unit tests,
  the catalog screen, `CatalogController`, wiring into the plugins screen, docs and the index tool
  (`b69b28f`, `d9e614e`).
- Added this shared-memory system.

## 3. Files changed this session

`data/plugin`: `PluginHost.java`, `DexCodeLoader.java`, new `PluginCatalog.java`, `HttpSource.java`,
`UrlSource.java`, test `PluginCatalogTest.java`. `feature/plugins`: new `Catalog*.java`, layouts
`fragment_catalog.xml`, `item_catalog.xml`, `strings_catalog.xml` (en, ar); edited `PluginsFragment.java`,
`PluginsHost.java`, `fragment_plugins.xml`. `app`: new `CatalogController.java`; edited `MainActivity.java`,
`PluginsController.java`. `samples/hello-plugin/plugin/build.gradle.kts`. `.github/workflows/ci.yml`.
`docs/plugins.md`, `docs/adr/0049-plugin-system.md`, `tools/plugin_index.py`. Shared-memory files.

## 4. Unfinished tasks

See `.ai/coordination/TASKS.md`: T-002 (blocked on the owner), T-003, T-004, T-005, T-006 (blocked on the
owner), T-007 .. T-012 (planned, low priority), T-008 (the owner's device testing).

## 5. Problems and obstacles

- The default catalog address `https://raw.githubusercontent.com/codirex/asm-plugins/main/index.json`
  points to a repository that does not exist; the catalog screen shows "not found on the server (404)".
  The owner has to decide to create it (T-002); he said no releases, so a release asset for packages
  needs his OK.
- Docs are stale in places (`README.md`, `docs/adr/README.md`): `.ai/knowledge/known-issues.md`.
- The agent that wrote this could not run Android code; everything Android-side is proven only by CI.

## 6. Test results

- CI run 455 (`cb75421`): all three jobs success.
- Local (JDK, no Android): `PluginCatalogTest` 12/12, `PluginHostTest` 13/13, plus the earlier plugin
  tests (65 in `data/plugin`+`domain/plugin` at the time of the multi-dex change).
- `tools/check_layering.py` (51 modules) and `tools/check_policies.py` pass.
- Not tested: the catalog screens on a device, real downloads over the network.

## 7. Git state

`main`, tracking `origin/main`, no other branches known. The owner merges his own branches, so pull
first. Relevant commits: `b69b28f`, `79a201d` (applier), `d9e614e` (bot commit), `cb75421`, and the
commit that adds these memory files.

## 8. Changes not pushed to GitHub

None. (The agent's sandbox clone in `/tmp/w` is a scratch copy and is not a source of truth.)

## 9. Suggested next step

1. Ask the owner whether to create `codirex/asm-plugins` (T-002). If yes: create it, build the sample
   with `gradle -p samples/hello-plugin :plugin:asmext` (CI uploads it as the artifact
   `hello-plugin-asmext`), host the package, run
   `python3 tools/plugin_index.py hello.asmext --url <https url> --index index.json`, commit
   `index.json`, then try **Browse the catalog** on a device.
2. Then pick T-003 (plugin events) or T-004 (languages, templates, themes) as the owner prefers; read
   ADR-0049 first.
3. Keep `TASKS.md`, this file and `STATUS.md` current; run both tools checks before every push.
