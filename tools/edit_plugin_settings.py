import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        n = s.count(old)
        assert n == 1, (path, n, old[:70])
        s = s.replace(old, new)
    p.write_text(s)


M = "domain/plugin/src/main/java/org/codirex/asm/domain/plugin/PluginManifest.java"
edit(M, [
    ("  private final List<String> templates;\n",
     "  private final List<String> templates;\n  private final List<PluginSetting> settings;\n"),
    ("      List<String> templates) {\n    this.id = id;",
     "      List<String> templates,\n      List<PluginSetting> settings) {\n    this.id = id;"),
    ("    this.templates = Collections.unmodifiableList(templates);\n",
     "    this.templates = Collections.unmodifiableList(templates);\n    this.settings = Collections.unmodifiableList(settings);\n"),
    ("    return new PluginManifest(\n        id,",
     """    List<PluginSetting> settings = new ArrayList<>();
    Object rawSettings = map.get("settings");
    if (rawSettings != null) {
      if (!(rawSettings instanceof List)) {
        throw new PluginException("settings must be a list");
      }
      List<?> list = (List<?>) rawSettings;
      if (list.size() > PluginSetting.MAX_COUNT) {
        throw new PluginException("settings has more than " + PluginSetting.MAX_COUNT + " entries");
      }
      Set<String> keys = new java.util.HashSet<>();
      for (Object item : list) {
        if (!(item instanceof Map)) {
          throw new PluginException("each setting must be an object");
        }
        PluginSetting setting = PluginSetting.parse((Map<?, ?>) item);
        if (!keys.add(setting.key())) {
          throw new PluginException("two settings share the key " + setting.key());
        }
        settings.add(setting);
      }
      if (!settings.isEmpty() && !permissions.contains(PluginPermission.SETTINGS)) {
        throw new PluginException("settings need the 'settings' permission");
      }
    }
    return new PluginManifest(
        id,"""),
    ("        themes,\n        templates);\n  }",
     "        themes,\n        templates,\n        settings);\n  }"),
    ("  public List<String> templates() {\n    return templates;\n  }\n",
     "  public List<String> templates() {\n    return templates;\n  }\n\n  /** The lines of the plugin's settings page, or none. */\n  public List<PluginSetting> settings() {\n    return settings;\n  }\n"),
])

F = "feature/plugins/src/main/java/org/codirex/asm/feature/plugins/"
edit(F + "PluginInfo.java", [
    ("  public final String iconPath;\n",
     "  public final String iconPath;\n\n  /** Whether the plugin declares a settings page. */\n  public final boolean hasSettings;\n"),
    ("      String iconPath) {", "      String iconPath,\n      boolean hasSettings) {"),
    ("    this.iconPath = iconPath;\n", "    this.iconPath = iconPath;\n    this.hasSettings = hasSettings;\n"),
])
edit(F + "PluginsHost.java", [
    ("  void uninstall(String pluginId, Result<Void> result);\n}",
     """  void uninstall(String pluginId, Result<Void> result);

  /** The lines of the plugin's settings page, from its manifest. */
  List<org.codirex.asm.domain.plugin.PluginSetting> settings(String pluginId);

  /** Where the plugin's settings are kept: the same preferences the plugin reads. */
  android.content.SharedPreferences preferences(String pluginId);
}"""),
])
edit(F + "PluginsFragment.java", [
    ("    PluginsHost pluginsHost();\n  }",
     "    PluginsHost pluginsHost();\n\n    /** Shows the settings page of one plugin. */\n    void showPluginSettings(String pluginId);\n  }"),
    ("        .setNegativeButton(android.R.string.cancel, null)\n        .show();\n  }\n\n  private void confirmRemove",
     """        .setNegativeButton(
            plugin.hasSettings ? R.string.plugins_settings : android.R.string.cancel,
            (d, w) -> {
              if (plugin.hasSettings) {
                ((Host) requireActivity()).showPluginSettings(plugin.id);
              }
            })
        .show();
  }

  private void confirmRemove"""),
])
edit("app/src/main/java/org/codirex/asm/PluginsController.java", [
    ("        iconFile == null ? null : iconFile.getPath());",
     "        iconFile == null ? null : iconFile.getPath(),\n        !manifest.settings().isEmpty());"),
    ("  @Override\n  public void inspect(final Uri file, final Result<PluginPreview> result) {",
     """  @Override
  public List<org.codirex.asm.domain.plugin.PluginSetting> settings(String pluginId) {
    for (InstalledPlugin plugin : support.store().installed()) {
      if (plugin.manifest().id().equals(pluginId)) {
        return plugin.manifest().settings();
      }
    }
    return new ArrayList<>();
  }

  @Override
  public android.content.SharedPreferences preferences(String pluginId) {
    return support.preferences(pluginId);
  }

  @Override
  public void inspect(final Uri file, final Result<PluginPreview> result) {"""),
])
edit("app/src/main/java/org/codirex/asm/MainActivity.java", [
    ("  @Override\n  public org.codirex.asm.feature.plugins.PluginsHost pluginsHost() {",
     """  @Override
  public void showPluginSettings(String pluginId) {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, org.codirex.asm.feature.plugins.PluginSettingsFragment.of(pluginId))
        .addToBackStack(null)
        .commit();
  }

  @Override
  public org.codirex.asm.feature.plugins.PluginsHost pluginsHost() {"""),
])
edit("feature/plugins/src/main/res/values/strings.xml", [
    ("</resources>", '''    <string name="plugins_settings">Settings</string>
</resources>'''),
])
edit("feature/plugins/src/main/res/values-ar/strings.xml", [
    ("</resources>", '''    <string name="plugins_settings">الإعدادات</string>
</resources>'''),
])
edit("docs/adr/0049-plugin-system.md", [
    ("\n## Consequences", '''
### Settings page

A plugin with the `settings` permission may list `settings` in `plugin.json`: a `key`, a
`type` (`boolean`, `string` or `choice`), a `title`, an optional `summary`, a `default` and, for a
choice, its `choices`. The IDE draws the page (from the plugins screen: tap the plugin, then
Settings) and keeps each value in the plugin's own preferences under its key, so the plugin reads
it with `PluginContext.preferences()`. The page is data, not code: it works while the plugin is off.

## Consequences'''),
])
