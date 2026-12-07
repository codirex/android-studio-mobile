# ADR-0043: First-run setup with one script

Status: Accepted

## Context

A new person had to open a terminal, install a JDK (17 and 21 were both offered), then Gradle, then the SDK, one screen at a time. The design of the first-run flow (Figma, "Onboarding 1-5") asks for permissions plus one setup that installs the whole toolchain with the versions the person picks.

## Decision

- `domain:setup` holds the model: `SetupOptions` (JDK 17 or 21, Gradle version, SDK platform and build tools, C/C++ tools, language servers, formatters), `SetupPlan` (the ordered steps and the ONE bash script that runs them) and `SetupProgress` (follows the marker lines the script prints: `@@ASM|<step>|start|done|fail`, `@@ASM|all|done`). Versions are checked to be plain, so an option cannot inject shell into the script.
- One JDK is enough: the recommended one is 21 (the Java language server needs it; Gradle and AGP run on 17 or newer). 17 stays selectable. The terminal's `JAVA_HOME` now prefers 21 and falls back to the newest installed.
- The terminal service gets `runSetup(script)`: it writes the script below the prefix's `tmp` folder and runs it with the terminal's environment through the same stdio socket bridge as `runGradle`. The UI reads the markers; closing the socket stops the script.
- Every step checks what is installed before it installs, so running the script again after a failure or a stopped app continues where it was.
- `feature:onboarding` shows the five pages. It first installs the userland if it is missing, then runs the script. The Android SDK licence is shown in a dialog before the install, and the install accepts it for the device.
- The permissions are the ones builds need: notifications, installing unknown apps, no battery restriction, and (optional) all files access. Each row opens the system screen that grants it.

## Consequences

- The Android command-line tools zip (the `sdkmanager` of Google) is downloaded by the script from dl.google.com; it is a zip of jars, so it runs on any architecture. The platform tools and the NDK of Google are x86-64 binaries and are not installed: native tools come from the userland (`clang`, `cmake`, `ninja`).
- `kotlin-ls` and `lemminx` still depend on `openjdk-17` in `asm-packages`; they must depend on `openjdk-21` for a single JDK to be true on disk (open item in asm-packages).
- The script runs in the terminal process; if Android kills the app the script stops, and the person runs it again.

## Open items

- Background installation as a foreground service with a notification.
- Setup wizard entry in the settings and the palette.
- clangd completion and the native analyzer as language-server features (separate ADRs).
