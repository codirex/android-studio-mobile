# Plugin languages

A plugin with the `languages` permission lists descriptor files in `provides.grammars`:

    { "scope": "source.hello", "extensions": ["hello"], "grammar": "languages/hello.tmLanguage.json" }

The grammar is a TextMate grammar in JSON whose `scopeName` equals `scope`. Extensions are lower
case. Files stay under 512 KB. A plugin cannot replace a built-in language or scope. Highlighting
only: completion and diagnostics need a language server ([plugin-language-servers.md](plugin-language-servers.md)).
