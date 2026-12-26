# Technical risks and things not to change without a reason

## Risks

- **Plugins are code that runs inside the app** with the app's rights (ADR-0049). Permissions are
  checked at each API call, but a plugin can still crash or block the main thread; three failures
  switch it off, a blocked main thread cannot be stopped. A catalog's owner writes the checksums, so
  the checksum only guards against damage or swapping, not against a hostile catalog. Packages and
  indexes are not signed yet.
- targetSdk 28 is required for executing files from the data directory (ADR-0002); do not raise it.
- The terminal, Gradle and language servers depend on the userland built by `asm-packages`, which is
  aarch64 only; other ABIs are not built.
- Most features have never run on a device under an agent's eyes; regressions can sit behind green CI.

## Do not change without a clear reason

- Module layering and the "domain has no Android" rule (checked in CI).
- `AtomicFiles` for user-content writes; the policy baseline can only shrink.
- `PluginClassFilter`'s allow-list and the read-only dex files (Android refuses writable dex files).
- `minApi`/`API_VERSION` of the plugin API (`PluginManifest.API_VERSION`): plugins compiled against
  version 1 must keep loading.
- The `keep_existing` rule when publishing in `asm-packages`.
- No release or signing workflow (owner decision).
