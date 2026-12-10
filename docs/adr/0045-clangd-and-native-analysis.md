# ADR-0045: C and C++ language support with clangd

Status: accepted (in progress)

## Context

Native code (JNI, CMake libraries) had highlighting only. The Native settings page already stores
the language standards, the build type, the ABIs, and switches for clangd and clang-tidy, but
nothing used them.

## Decision

- The server is the `clangd` of the userland. It comes with the `clang` package, which the first-run
  setup installs with the C and C++ tools, so no package of ours is needed. The editor offers to
  install `clang` when it is missing, like the other servers (ADR-0031, ADR-0033).
- One server serves C and C++: the language id is `cpp`, and `LanguageServerLauncher` maps it to
  `bin/clangd`. clangd is a program, not a script, so the launcher starts it through `sh -c 'exec "$@"'`
  like git (ADR-0044); termux-exec then runs it. Switches: `--background-index -j=2
  --pch-storage=disk --log=error`, kept low for a phone.
- clangd gets everything else from its user configuration, `~/.config/clangd/config.yaml`, written
  by the editor before the server starts (`ClangdSupport`, text from `domain:lsp` `ClangdConfig`),
  so the service API does not change:
  - the compilation database: the best `compile_commands.json` under the project (the build type
    and the ABI of the settings first; Gradle's `.cxx` and a plain `build` folder are found);
  - without a database: `-std` from the settings (C files get the C standard, headers and C++ files
    the C++ one), `-I` for `src/main/cpp` and `jni` folders, and the headers of an NDK if one is in
    `sdk/ndk`. With a database the standards are left to it, so the project's own flags win;
  - clang-tidy: off removes every check, on adds `bugprone`, `clang-analyzer` and `performance`
    without the noisy `easily-swappable-parameters`. The diagnostics reach the Problems list with
    the source name `C/C++`.
- The index lives in `.cache/clangd` of the project; the editor adds that line to
  `.git/info/exclude` so the changes screen does not list it.
- The "clangd" switch of the Native settings decides whether the server is used.

## Consequences

The configuration is global to the user and is rewritten for the project that is open; two projects
open at once would take turns. Changing a setting applies at the next start of the server.

## Whole-project analysis

The palette item "Check C and C++ (clang-tidy)" checks every `.c`, `.cc`, `.cpp` and `.cxx` file of
the project, not only the open ones:

- `ClangTidy` (`domain:editor`) finds the sources (build folders skipped), builds the runs in batches
  of 25 files and reads the output. With a compilation database it passes `-p`; without one, C and
  C++ files get their own `-std` and the `-I` folders. A `.clang-tidy` file of the project decides
  the checks, otherwise the same set as the clangd configuration is used.
- The terminal service gets `runNativeTool(projectDirectory, arguments)`. `NativeToolLauncher`
  allows only `clang-tidy`, only in a project directly inside the projects folder, and joins
  standard error to the output like `GitLauncher`.
- `NativeAnalyzer` (`feature:editor`) runs the batches one after another and can be cancelled. The
  result goes to `ProblemBoard.setAnalysis`, a bucket of its own, so the per-file reports of clangd do
  not replace it. The source name is `clang-tidy`.

Formatting needs no second path: clangd formats through LSP and reads the `.clang-format` file of the
project itself.

