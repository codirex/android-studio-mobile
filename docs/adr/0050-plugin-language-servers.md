# ADR-0050: Language servers from plugins

Status: accepted (2026-12-29, the owner approved the design with its recommended answers: no bundled
binaries; catalog and file installs; Node and Python servers need a launcher in their package)

## Context

ADR-0031 keeps the launch of language servers closed: the UI names a language, never a program, and
`LanguageServerLauncher` in the terminal service lists what can run. A plugin that brings a language
(T-014) may want a server for it, which means data from a plugin decides what process starts.

A plugin with code already runs with every permission of the app (ADR-0049). The new risk is a
plugin **without** code, which looks harmless, getting a command run in the userland.

## Decision

- **Permission** `language-servers`, separate from `languages`, risky: listed first and highlighted
  in the install prompt. Without it, a manifest that names a server is refused.
- **Descriptor** in `provides.languageServers`:
  `{ "id": "hello", "scope": "source.hello", "program": "hello-ls", "args": ["--stdio"] }`.
  The scope must be one the same plugin adds. A built-in language keeps its built-in server.
- **Program**: a bare name (`[a-z0-9][a-z0-9._+-]{0,63}`), resolved only in `$PREFIX/bin`. Shells and
  general interpreters are refused (`sh`, `bash`, `env`, `python*`, `perl`, `node`, `java`, `busybox`
  and the like). No binary is run from the plugin's own folder: servers are userland packages.
- **Arguments**: at most 16 fixed strings of at most 200 characters, no control characters. They
  are passed as a list, never built into a shell line.
- **Consent**: the install prompt shows the whole command line. An update that changes it asks again.
- **Launch**: the binder call carries only the plugin id and server id. The terminal service reads
  the installed manifest and the plugin's state itself, checks that it is enabled and approved, and
  validates the descriptor again. No command crosses the process boundary.
- **Protocol**: LSP over standard input and output only. Environment and working folder are the same
  as for built-in servers.

## Limits

The refusal of interpreters stops the obvious abuse, not every one: a program in `$PREFIX/bin` may
itself run commands, and a userland package is trusted as much as its repository. The prompt says so.
This does not make a hostile plugin harmless.

## Open questions for the owner

1. Bundled server binaries inside `.asmext`: this design says no.
2. Should the permission be allowed only for plugins installed from the catalog, or also from a file?
   This design allows both.
3. Servers written in Node or Python need a launcher script in their package, because the
   interpreter itself is refused. Acceptable?
