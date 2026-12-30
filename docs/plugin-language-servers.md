# Plugin language servers

A plugin with the `languages` and `language-servers` permissions can name a server for a language it
adds (ADR-0050):

    "provides": {
      "grammars": ["languages/hello.json"],
      "languageServers": [
        { "id": "hello", "scope": "source.hello", "program": "hello-ls", "args": ["--stdio"] }
      ]
    }

The program is a userland package in `$PREFIX/bin` that speaks LSP over standard input and output.
Shells and interpreters are refused. The id is also the LSP language id. Completion and error marks
come from the server; other editor actions depend on what it supports.
