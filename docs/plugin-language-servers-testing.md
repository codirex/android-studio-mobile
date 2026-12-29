# Testing plugin language servers (T-015, ADR-0050)

Status: **not run on Android yet. Do not merge into `main` until the device table passes.**

## Device test (aarch64 phone, userland installed)

Install the `asm-debug-apk` and `hello-plugin-asmext` artifacts of CI run 476. Then, in the app's
terminal:

    cd ~
    base=https://raw.githubusercontent.com/codirex/android-studio-mobile/feat/plugin-language-servers/samples/hello-lsp
    curl -fLO $base/hello-ls -fLO $base/build-deb.sh
    bash build-deb.sh
    apt install ./asm-hello-ls_1.0_all.deb

The install prompt of the plugin must show `hello-ls --stdio` and the highlighted permission. Create
`test.hello` with the line `say oops`. The server's log is `~/.cache/plugin-servers/server.log`.

| # | Step | Expected | Result |
|---|---|---|---|
| 1 | Open `test.hello` | log: `started`, `initialize`, `initialized`, `didOpen` | not run |
| 2 | Look at `oops` | error mark on it | not run |
| 3 | Type `asm` on a new line | `asmHello`, `asmWorld` offered | not run |
| 4 | Delete `oops` | mark goes away (`didChange`) | not run |
| 5 | Close the tab | log: `didClose`; the process stays (by design) | not run |
| 6 | Close the project | log: `shutdown`, `exit`, `bye`; `pgrep -af hello-ls` is empty | not run |
| 7 | Reopen, then turn the phone | same process id, no second server | not run |
| 8 | Force stop the app, then open the terminal | no `hello-ls` left | not run |
| 9 | `apt remove asm-hello-ls`, open the file | message: server not installed; no crash | not run |
| 10 | `ln -s $PREFIX/bin/bash $PREFIX/bin/hello-ls` (package removed), open the file | refused; remove the link after | not run |
| 11 | Disable the plugin while the project is open | server stops (see finding F1) | not run |

## Automated (CI, on Linux, not Android)

CI run 476 on `ad7f6c7`: green.

- `HelloLsTest`: the IDE's LSP client with `hello-ls`: initialize, diagnostics, change, completion,
  close, shutdown, exit code 0. The job log shows each step from the server.
- `PluginServersTest`, `PluginLanguageServerTest`: disabled plugin, missing permission, changed
  manifest, paths, links to a shell or git, refused names.

These do not cover the binder call, the socket bridge, termux-exec or the editor UI.

## Review

No CodeRabbit or other review yet: the pull request has not been created.

## Findings

| Id | Finding | State |
|---|---|---|
| F1 | By code reading: disabling or removing a plugin does not stop its running server; it stops when the project is closed. | open |
| F2 | By code reading: `shutdown` has no time limit; a server that ignores it is not aborted. | open |
| F3 | The refused list allowed programs that run any command from arguments (`git -c alias...`, `make`, `apt`, `vim`, `tar` and others), and the manifest check lacked `coreutils`. | list widened, tested |
| F4 | A deny list cannot be complete, and only names are checked: a renamed copy of a shell passes. Proposed for the owner: allow only names ending in `-ls`, `-lsp`, `-language-server` plus a short list (needs a new ADR). | open |
