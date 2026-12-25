# Hello plugin

A small plugin for the IDE (ADR-0049) that shows every part of the plugin system in one place:

- a **command** in the command palette ("Hello: say hello"),
- a **panel**, a `Fragment` whose layout comes from the plugin's **own resources**,
- a **settings page** drawn by the IDE from the `settings` list of `plugin.json`.

## Build

```
gradle -p samples/hello-plugin :plugin:asmext
```

The package is `samples/hello-plugin/plugin/build/asmext/hello.asmext`. CI builds it on every push
and keeps it as the artifact `hello-plugin-asmext`.

## Try it

1. In the IDE open the command palette, choose **Plugins**, and install `hello.asmext`.
2. Approve the permissions it asks for (`commands`, `panels`, `settings`).
3. Open the palette again: **Hello: say hello** shows a toast, **Hello plugin** opens the panel.
4. Plugins, tap **Hello**, then **Settings**: change the name or turn on "Shout".

## How it is put together

| Part | Where |
| --- | --- |
| What the plugin is, asks for and lets the person set | `plugin/plugin.json` |
| Code | `plugin/src/main/java/.../HelloPlugin.java` (the entry), `HelloFragment.java` |
| Resources | `plugin/src/main/res/` (layout, strings, the `PluginTheme` style) |
| The package | task `asmext` in `plugin/build.gradle.kts`: `plugin.json` + `classes.dex` + the APK as `res/plugin.apk` |

Things to know when writing a plugin:

- The API (`core/plugin-api`) is `compileOnly`: the IDE already has it.
- Inflate layouts with `LayoutInflater.from(context.pluginContext())`, not the IDE's inflater.
- Layouts use the platform's widgets. The IDE's Material and AppCompat are not part of the plugin's
  resources.
- Name a style `PluginTheme` (with a `values-night` twin) to give the plugin its look; without one it
  gets a plain light or dark platform theme.
- A panel's fragment is made again when the app restarts. Keep what must last in
  `context.preferences()`.
