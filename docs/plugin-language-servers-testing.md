# Testing plugin language servers (T-015, ADR-0050)

The test server is only a test file now: `domain/lsp/src/test/resources/hello-ls`. The Hello sample
no longer declares a server, and there is no test package.

Automated (CI, on Linux, not Android): `HelloLsTest` runs the IDE's LSP client against the test
server for its whole life; `PluginServersTest`, `PluginServerRulesTest` and
`PluginLanguageServerTest` cover the security rules.

On a device: the owner stated on 2026-12-30 that he tried everything. Per-step results were not
recorded.
