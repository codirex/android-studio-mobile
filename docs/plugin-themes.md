# Editor themes from a plugin

A plugin can add colour schemes to the editor. The person picks one under Settings, Editor, Colour
scheme; it applies the next time the editor opens.

```json
{
  "permissions": ["themes"],
  "provides": { "themes": ["themes/night.json"] }
}
```

Each file is a TextMate theme in JSON (`settings`) or a VS Code theme (`tokenColors`, `colors`), in
UTF-8, at most 512 KiB. `include` is not followed. `name` is the label in the list. `type` (`dark` or
`light`) says which kind it is; without it the background colour decides. A damaged file is left
out. `samples/hello-plugin/plugin/themes/hello-dark.json` is an example.
