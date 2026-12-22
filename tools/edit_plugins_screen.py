import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


edit("settings.gradle.kts", [
    ('include(":feature:git")\n', 'include(":feature:git")\ninclude(":feature:plugins")\n'),
])

edit("app/build.gradle.kts", [
    ('    implementation(project(":feature:git"))\n',
     '    implementation(project(":feature:git"))\n    implementation(project(":feature:plugins"))\n'),
])

edit("data/plugin/src/main/java/org/codirex/asm/data/plugin/PluginStore.java", [
    ("  /**\n   * Installs the package. {@code approved} is what the person agreed to;",
     "  /** Reads and checks a package without installing it, so the person can see what it asks for. */\n"
     "  public PluginManifest inspect(File file) throws PluginException, IOException {\n"
     "    return PluginPackage.inspect(file, limits).manifest();\n"
     "  }\n\n"
     "  /**\n   * Installs the package. {@code approved} is what the person agreed to;"),
])

M = "app/src/main/java/org/codirex/asm/MainActivity.java"
edit(M, [
    ("import org.codirex.asm.feature.environment.EnvironmentFragment;\n",
     "import org.codirex.asm.feature.environment.EnvironmentFragment;\nimport org.codirex.asm.feature.plugins.PluginsFragment;\n"),
    ("        CommandPaletteFragment.Host {\n",
     "        CommandPaletteFragment.Host,\n        PluginsFragment.Host {\n"),
    ("  private PluginSupport plugins;\n",
     "  private PluginSupport plugins;\n\n  private PluginsController pluginsController;\n"),
    ("  @Override\n  public void showEnvironment() {\n",
     "  /** The plugins screen: install, switch off and remove plugins (ADR-0049). */\n"
     "  void showPlugins() {\n"
     "    getSupportFragmentManager()\n"
     "        .beginTransaction()\n"
     "        .replace(R.id.container, new PluginsFragment())\n"
     "        .addToBackStack(null)\n"
     "        .commit();\n"
     "  }\n\n"
     "  @Override\n"
     "  public org.codirex.asm.feature.plugins.PluginsHost pluginsHost() {\n"
     "    if (pluginsController == null) {\n"
     "      pluginsController = new PluginsController(this, plugins);\n"
     "    }\n"
     "    return pluginsController;\n"
     "  }\n\n"
     "  @Override\n  public void showEnvironment() {\n"),
    ("            getString(R.string.palette_settings), \"\", R.drawable.ic_dock_build, this::showSettings));\n",
     "            getString(R.string.palette_settings), \"\", R.drawable.ic_dock_build, this::showSettings));\n"
     "    items.add(\n"
     "        new PaletteItem(\n"
     "            getString(R.string.palette_plugins), \"\", R.drawable.ic_palette_run, this::showPlugins));\n"),
])

edit("docs/adr/0049-plugin-system.md", [
    ("`onLoad(PluginContext)` runs once on the main thread with a time\nlimit; `onUnload()` when",
     "`onLoad(PluginContext)` runs once on the main thread (nothing can\ninterrupt a slow one, so it is only logged); `onUnload()` when"),
])
