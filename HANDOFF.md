# Handoff

Rewritten at the end of every session (see `AGENTS.md` section 4). Written 2026-12-29 by Claude Sonnet
5.6.

## 1. State

- T-015 (plugin language servers) is on `feat/plugin-language-servers`, **not merged**. The owner asked
  for no merge before a successful test on a real Android device.
- Added: test server `samples/hello-lsp/`, Hello sample 1.4.0 with a server, security tests, a wider
  refused list. Test plan, results and findings: `docs/plugin-language-servers-testing.md`.
- CI and review of this commit: see the pull request of the branch.

## 2. Next

1. The owner runs the device table and reports results with `server.log`.
2. Fix findings F1 and F2; decide F4.
3. Update `TASKS.md` (T-015 still says Planned) and `.ai/history/CHANGELOG.md`.

## 3. Notes

- Only aarch64 has a bootstrap archive, so an x86_64 CI emulator cannot run the userland.
- Agents cannot run Android code.
