# Plugins: catalog and packages

How the IDE finds plugins on GitHub, and how to publish one. The design and its limits are in
[ADR-0049](adr/0049-plugin-system.md); a working plugin to copy is in `samples/hello-plugin`.

## The catalog

The plugins screen has **Browse the catalog**. It reads an `index.json` from an **https** address.
The standard address is `PluginCatalog.DEFAULT_ADDRESS`
(`https://raw.githubusercontent.com/codirex/asm-plugins/main/index.json`); the person can type
another one with **Change**. Whoever runs a catalog decides what is in it, so add only catalogs you
trust: a plugin is code that runs inside the app.

### index.json

```json
{
  "plugins": [
    {
      "id": "com.example.hello",
      "name": "Hello",
      "version": "1.2.0",
      "minApi": 1,
      "description": "Says hello.",
      "author": "Example",
      "url": "https://github.com/example/asm-plugins/releases/download/hello-1.2.0/hello.asmext",
      "sha256": "<64 lower-case hex digits>",
      "size": 123456
    }
  ]
}
```

- `id`, `name`, `version`, `url` and `sha256` are required. `url` must be https (it may redirect to
  another https address, never to http). `size` is checked when present.
- Several versions of one `id` may be listed; the IDE offers the newest. A plugin that is installed
  at an older version shows **Update**; one with `minApi` above the IDE's plugin API shows that it
  needs a newer IDE.
- Limits: the index is at most 1 MB and 2000 entries; a package at most 32 MB.

### Publishing a version

1. Build the package (`gradle -p samples/hello-plugin :plugin:asmext` for the sample).
2. Put `hello.asmext` where the `url` will point (a GitHub release asset or a file in the repository).
3. Run `python3 tools/plugin_index.py hello.asmext --url <that url> --index index.json`. It reads
   `plugin.json` from the package, computes the SHA-256 and size, and adds or replaces the entry.
4. Commit `index.json`.

### What the checksum does and does not do

A download whose size or SHA-256 differs from the entry is deleted and never installed. That protects
against a damaged or swapped package. It does **not** protect against a catalog whose owner is
hostile, because the owner writes the checksum. Installing therefore always shows what the plugin
asks for, risky permissions first, and needs a yes. Packages and indexes are not signed yet.

## Editor themes and project templates

See [plugin-languages.md](plugin-languages.md), [plugin-themes.md](plugin-themes.md) and [plugin-templates.md](plugin-templates.md).

## Events

A plugin with the `events` permission can listen through `PluginContext.events()`. The listeners run on
the main thread, and each call is guarded like every other call into a plugin (three failures switch
the plugin off).

| Listener | When | Argument |
|---|---|---|
| `onProjectOpened` | a project was opened from the list | the project's folder |
| `onProjectClosed` | the person went back to the project list | none |
| `onFileSaved` | the editor wrote a file (also an auto-save) | the path relative to the project |
| `onBuildFinished` | a Gradle build of the build screen ran to its end; a build the person stopped is not reported | `true` when it succeeded |

A file the plugin itself writes with `writeProjectFile` is not reported as saved, so a plugin cannot
trigger itself. Saves from the layout designer, the drawable editor and the resources manager are not
reported yet; only the editor's.
