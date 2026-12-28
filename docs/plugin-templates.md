# Plugin templates

A plugin with the `templates` permission can add project templates (ADR-0049). Name each template
folder in `plugin.json`, **with a trailing slash**:

```json
{ "permissions": ["templates"], "provides": { "templates": ["templates/my-app/"] } }
```

Each folder holds:

- `template.json`: `name`, `type` (a project type id, see `ProjectType`) and optional `defaults`
  (the template's own variables, text values).
- `files/`: the tree a new project gets. Paths and contents may use the same placeholders as custom
  templates (`TemplateRenderer`).

Text files only (UTF-8). A template that is damaged or breaks `TemplateValidator` is not listed. The
templates disappear when the plugin is off. In the template list they cannot be edited or deleted,
but can be duplicated.
