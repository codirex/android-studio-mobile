# Lessons learned

Append new lessons at the top. Format: what happened, the cause, what to do.

## 2026-12-25: "entry class not found" for a plugin whose class was in the package

An Android APK can hold several dex files; the sample's code was in `classes3.dex` while only
`classes.dex` (2.4 MB of the Kotlin stdlib) was packed. **ART reports a class it failed to define as a
plain `ClassNotFoundException` and keeps the real reason in the suppressed exceptions.** Fixed:
the packer keeps all `classes*.dex`, `DexCodeLoader` loads `classes2.dex ...`, and the plugin host
error now includes the suppressed reasons (`PluginHost.reasons`).

## 2026-12-25: `grep -q` in a CI pipeline fails the step

GitHub's default shell uses `pipefail`; `producer | grep -q` makes `grep` exit at the first match, the
producer dies of SIGPIPE, and the step fails even though the pattern was found. Use `grep -c` (reads
everything) and compare the number.

## 2026-12-25: the bot commit of an apply-once workflow cannot change workflow files

`GITHUB_TOKEN` pushes are rejected for `.github/workflows/**`. Push workflow changes with a token that
has the workflow scope. A bot push also does not start CI; the next normal push does.

## 2026-12-23: `colorError` is in AppCompat's R, not Material's

`com.google.android.material.R.attr.colorError` does not exist; use `androidx.appcompat.R.attr.colorError`.
It broke the build once (CI run 440).

## 2026-12-21: concurrency and writes need guard rails

Raw threads and in-place file writes had spread. `tools/check_policies.py` now freezes them against a
baseline (ADR-0048), and `AtomicFiles` is the way to write user content.

## ART warning "Unsupported class loader: PluginClassFilter" is harmless

Logged each time a plugin loads, because its parent loader is a custom `ClassLoader`. It does not stop
loading; do not chase it.

## Building on the device (arm64): Google's x86-64 build tools do not run

`HostToolLinker` replaces x86-64 SDK/NDK programs with symlinks to userland ones (ADR-0030 notes).
The userland packages come from `asm-packages`.
