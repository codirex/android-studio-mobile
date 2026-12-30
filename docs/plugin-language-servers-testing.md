# Testing plugin language servers (T-015, ADR-0050)

Status: **merged into `main` (PR #5, `9783273`).** Owner-stated 2026-12-30: he tried and tested
everything. Results per step were not recorded.

## Device test (aarch64 phone, userland installed)

Install the `asm-debug-apk` and `hello-plugin-asmext` artifacts of a CI run on `main`. Then, in the
app's terminal:

    cd ~
    base=https://raw.githubusercontent.com/codirex/android-studio-mobile/main/samples/hello-lsp
    curl -fLO $base/hello-ls -fLO $base/build-deb.sh
    bash build-deb.sh
    apt install ./asm-hello-ls_1.0_all.deb

The install prompt of the plugin must show `hello-ls --stdio` and the highlighted permission. Create
`test.hello` with the line `say oops`. The server's log is `~/.cache/plugin-servers/server.log`.

| # | Step | Expected | Result |
|---|---|---|---|
| 1 | Open `test.hello` | log: `started`, `initialize`, `initialized`, `didOpen` | not recorded |
| 2 | Look at `oops` | error mark on it | not recorded |
| 3 | Type `asm` on a new line | `asmHello`, `asmWorld` offered | not recorded |
| 4 | Delete `oops` | mark goes away (`didChange`) | not recorded |
| 5 | Close the tab | log: `didClose`; the process stays (by design) | not recorded |
| 6 | Close the project | log: `shutdown`, `exit`, `bye`; `pgrep -af hello-ls` is empty | not recorded |
| 7 | Reopen, then turn the phone | same process id, no second server | not recorded |
| 8 | Force stop the app, then open the terminal | no `hello-ls` left | not recorded |
| 9 | `apt remove asm-hello-ls`, open the file | message: server not installed; no crash | not recorded |
| 10 | `ln -s $PREFIX/bin/bash $PREFIX/bin/hello-ls` (package removed), open the file | refused; remove the link after | not recorded |
| 11 | Disable the plugin while the project is open | server stops | not recorded |

## Automated (CI, on Linux, not Android)

CI run 476 on `ad7f6c7`: green.

- `HelloLsTest`: the IDE's LSP client with `hello-ls`: initialize, diagnostics, change, completion,
  close, shutdown, exit code 0. The job log shows each step from the server.
- `PluginServersTest`, `PluginLanguageServerTest`: disabled plugin, missing permission, changed
  manifest, paths, links to a shell or git, refused names.

These do not cover the binder call, the socket bridge, termux-exec or the editor UI.

## Findings

| Id | Finding | State |
|---|---|---|
| F1 | Disabling or removing a plugin did not stop its running server. | fixed in `40151c3` |
| F2 | `shutdown` had no time limit. | fixed in `40151c3` |
| F3 | The refused list allowed programs that run any command from arguments, and the manifest check lacked `coreutils`. | list widened, tested |
| F4 | A deny list cannot be complete, and only names are checked: a renamed copy of a shell passes. | name rule added in `40151c3` (ADR-0051); a renamed copy with an allowed name is still recognised by name only |
