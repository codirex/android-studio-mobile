# ADR-0044: Git support with its own screens

Status: accepted (in progress)

## Context

Git was only reachable from the terminal. People expect to clone, see changes, commit, push and read
a diff without typing commands, and to import a private repository with a token.

## Decision

- The engine is the `git` of the userland (installed by the first-run setup, ADR-0043). It is
  complete (rebase, submodules, LFS, ssh) and the same one the terminal uses, so both always agree.
- `:domain:git` is pure Java: it builds every argument list (`GitCommands`, names checked, paths after
  `--`) and parses the output (`GitStatus`, `GitCommit`, `GitBranch`, `GitDiff`, `GitRemote`).
- `ITerminalService.runGit` runs one command in the projects folder or a project inside it and
  returns a socket (output with standard error joined, a last line `@@ASM|exit|N`). The service
  allows only the commands of the screens. A patch for staging a hunk goes to standard input.
- A token never appears in an address or an argument: it goes through `GIT_ASKPASS` and the
  environment of that one run. Tokens are kept encrypted (Keystore) by the accounts screen.
- The screens come in steps: Changes and Commit, History, Branches and remotes, Clone from the home
  page, Accounts, and the Git settings page. Features do not depend on each other; the app wires them.
