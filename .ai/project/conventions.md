# Conventions and standing constraints

## Build and verification

- **The project is built only by GitHub Actions** (`.github/workflows/ci.yml`; the owner cannot build
  on his phone and the agents' sandboxes have no Android SDK). Jobs: `layering` (layering and policy
  checks), `build` (debug APK, unit tests of Android and JVM modules, PTY JNI tests), `sample-plugin`
  (builds `samples/hello-plugin` and checks the package). Artifacts: `asm-debug-apk`,
  `hello-plugin-asmext`.
- A new domain module must be added to the `Unit tests` step list in `ci.yml` by hand.
- Pure-Java code can be compiled and tested locally with `javac` and JUnit 4.13.2 (a copy is in a
  Gradle install under `/opt/gradle-*/lib` in the usual agent sandbox); Android code cannot.
- Before pushing run `python3 tools/check_layering.py` and `python3 tools/check_policies.py`.

## Code rules (verified: `tools/`, ADRs)

- Layering as in `architecture.md`. Domain code has no Android imports.
- Views are bound through generated ViewBinding classes, never `findViewById` in screens
  ([ADR-0010](../../docs/adr/0010-ui-foundation.md)); the plugin sample and a few adapters use
  `findViewById` in view holders.
- Policy guard ([ADR-0048](../../docs/adr/0048-background-work-and-atomic-writes.md),
  `tools/policy-baseline.json`): no new `new Thread(`, `Executors.new*`, `new ThreadPoolExecutor(`,
  `.renameTo(` or `Files.write(` in files that are not already in the baseline; the baseline may only
  shrink (`tools/check_policies.py --update` after a deliberate change). Use Clotho/the existing
  background executors and `AtomicFiles` (`domain:common`) for writes.
- Strings: English in `values/`, Arabic in `values-ar/`. New screens need both.
- Add tests for domain and data logic; keep pure logic out of Android classes so it can be tested.
- Each ADR is numbered in order; a decision that changes an earlier one is a new ADR.

## Owner's standing constraints (owner-stated; they hold until the owner changes them)

- **No release, no signing workflow, no publishing.** The owner adds the signing secrets
  (`ASM_KEYSTORE_BASE64`, `ASM_KEYSTORE_PASSWORD`, `ASM_KEY_ALIAS`, optional `ASM_KEY_PASSWORD`) himself.
  Never ask for his keystore, passwords or tokens, and never handle them.
- On-device testing is the owner's job; agents report what CI proves and say what is untested.
- Do not ask the owner about `asm-packages` "Build packages" runs; he says when they finish. Never
  publish packages without `keep_existing`, or the published ones disappear.
- Stop polishing templates and the terminal; take the next step instead.
- Postponed: JDK 8/11 packages, arm/x86_64/i686 package builds, licence review before release.
- Rejected: building openjdk-25 in asm-packages.

## Working through tools with limits (how the last agent delivered; adapt to your tools)

- If your tool can only push whole files, push new files directly. To change an existing file you do
  not want to resend in full, the repository used a one-off workflow `apply-once.yml`
  (`workflow_dispatch`) that runs a `tools/edit_*.py` script with asserted anchors, deletes it, runs
  both checks and commits as `asm-bot`; the workflow is deleted afterwards so that push starts the
  real CI. A bot commit made with `GITHUB_TOKEN` does not start CI and **cannot change
  `.github/workflows/**`**; push workflow edits directly with a token that has the workflow scope.
- Do not push to `main` while such a workflow is running.
- A push to `main` starts CI; concurrent pushes cancel earlier runs of the same ref.

## Commits

Small, one purpose, message in the form `type(scope): summary` (`feat`, `fix`, `ci`, `chore`, `docs`).
Add the attribution lines your tool is configured to add.
