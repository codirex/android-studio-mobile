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
    ("  private final String icon;\n", "  private final String icon;\n  private final String resources;\n"),
    ("      String icon,\n      Set<PluginPermission> permissions,",
     "      String icon,\n      String resources,\n      Set<PluginPermission> permissions,"),
    ("    this.icon = icon;\n", "    this.icon = icon;\n    this.resources = resources;\n"),
    ("    Set<PluginPermission> permissions = EnumSet.noneOf(PluginPermission.class);\n",
     """    String resources = text(map, "resources", false, 200);
    if (!resources.isEmpty()
        && (!isSafeRelativePath(resources)
            || resources.endsWith("/")
            || !resources.toLowerCase(java.util.Locale.ROOT).endsWith(".apk"))) {
      throw new PluginException("resources is not an .apk file inside the plugin: " + resources);
    }

    Set<PluginPermission> permissions = EnumSet.noneOf(PluginPermission.class);
"""),
    ("        entry,\n        icon,\n        permissions,", "        entry,\n        icon,\n        resources,\n        permissions,"),
    ("  public String icon() {\n    return icon;\n  }\n",
     """  public String icon() {
    return icon;
  }

  /**
   * The plugin's own resources (layouts, drawables, strings), an APK inside the package, or empty
   * when it has none.
   */
  public String resources() {
    return resources;
  }
"""),
])

D = "data/plugin/src/main/java/org/codirex/asm/data/plugin/"
edit(D + "PluginPackage.java", [
    ("      return new PluginPackage(manifest, hasDex);",
     """      if (!manifest.resources().isEmpty()) {
        ZipEntry resources = zip.getEntry(manifest.resources());
        if (resources == null || resources.isDirectory()) {
          throw new PluginException(
              "the manifest names the resources " + manifest.resources() + " but they are not in the plugin file");
        }
      }
      return new PluginPackage(manifest, hasDex);"""),
    ("""    if (dex.isFile() && !dex.setReadOnly()) {
      throw new IOException("cannot make " + DEX + " read-only");
    }
""",
     """    if (dex.isFile() && !dex.setReadOnly()) {
      throw new IOException("cannot make " + DEX + " read-only");
    }
    if (!manifest.resources().isEmpty()) {
      File resources = new File(target, manifest.resources());
      if (resources.isFile() && !resources.setReadOnly()) {
        throw new IOException("cannot make " + manifest.resources() + " read-only");
      }
    }
"""),
])
edit(D + "InstalledPlugin.java", [
    ("  public boolean allows(PluginPermission permission) {",
     """  /** The plugin's resources APK, or null when it has none. */
  public File resourcesFile() {
    if (manifest.resources().isEmpty()) {
      return null;
    }
    File resources = new File(directory, manifest.resources());
    return resources.isFile() ? resources : null;
  }

  public boolean allows(PluginPermission permission) {"""),
])
edit(D + "HostServices.java", [
    ("  /** A plugin was switched off by the host (it crashed too often); tell the person. */",
     """  /**
   * A context that reads the plugin's own resources from {@code resourcesApk} and loads classes
   * (custom views) through {@code loader}.
   */
  Context resourceContext(String pluginId, File resourcesApk, ClassLoader loader) throws IOException;

  /** A plugin was switched off by the host (it crashed too often); tell the person. */"""),
])
edit(D + "GuardedContext.java", [
    ("import android.view.View;\n", "import androidx.fragment.app.Fragment;\n"),
    ("  private final List<Registration> registrations = new ArrayList<>();\n",
     "  private final List<Registration> registrations = new ArrayList<>();\n  private ClassLoader loader = GuardedContext.class.getClassLoader();\n  private Context resourceContext;\n"),
    ("  private String id() {",
     """  /** The loader of the plugin's code, for the views its layouts name. Set before {@code onLoad}. */
  void setClassLoader(ClassLoader loader) {
    this.loader = loader;
  }

  @Override
  public synchronized Context pluginContext() {
    if (resourceContext == null) {
      java.io.File apk = plugin.resourcesFile();
      if (apk == null) {
        throw new IllegalStateException(id() + " has no resources; add 'resources' to plugin.json");
      }
      try {
        resourceContext = host.resourceContext(id(), apk, loader);
      } catch (IOException | RuntimeException e) {
        throw new IllegalStateException("cannot load the resources of " + id() + ": " + e.getMessage(), e);
      }
    }
    return resourceContext;
  }

  private String id() {"""),
    ("""      PanelFactory guarded =
          context -> {
            try {
              View view = factory.create(context);
              if (view == null) {
                throw new IllegalStateException("the panel " + panelId + " made no view");
              }
              return view;
            } catch (Throwable t) {
              failures.failed("panel " + panelId, t);
              return new View(context);
            }
          };
""",
     """      PanelFactory guarded =
          () -> {
            try {
              Fragment fragment = factory.create();
              if (fragment == null) {
                throw new IllegalStateException("the panel " + panelId + " made no fragment");
              }
              return fragment;
            } catch (Throwable t) {
              failures.failed("panel " + panelId, t);
              return null;
            }
          };
"""),
])
edit(D + "PluginHost.java", [
    ("      instance = instantiate(plugin, dex);", "      instance = instantiate(plugin, dex, context);"),
    ("  private AsmPlugin instantiate(InstalledPlugin plugin, File dex) throws PluginException {",
     "  private AsmPlugin instantiate(InstalledPlugin plugin, File dex, GuardedContext context)\n      throws PluginException {"),
    ("      Class<?> type = Class.forName(entry, true, loader);",
     "      context.setClassLoader(loader);\n      Class<?> type = Class.forName(entry, true, loader);"),
])
edit("core/plugin-api/src/main/java/org/codirex/asm/plugin/api/PluginContext.java", [
    ("  /** Where to run anything slow.",
     """  /**
   * A context that reads the plugin's own resources (the APK named by {@code resources} in
   * plugin.json): layouts, drawables, strings, dimensions and its theme {@code PluginTheme}. Inflate
   * with {@code LayoutInflater.from(pluginContext())}. Use the framework's widgets in layouts;
   * the IDE's own libraries (Material, AppCompat) are not part of the plugin's resources. Throws
   * {@link IllegalStateException} when the plugin has none.
   */
  Context pluginContext();

  /** Where to run anything slow."""),
])

T = "data/plugin/src/test/java/org/codirex/asm/data/plugin/PluginHostTest.java"
edit(T, [
    ("    String text = \"text\";\n", "    String text = \"text\";\n    File lastResources;\n    ClassLoader lastLoader;\n    boolean resourcesFail;\n"),
    ("    @Override\n    public void pluginDisabled(String pluginId, String reason) {",
     """    @Override
    public Context resourceContext(String pluginId, File resourcesApk, ClassLoader loader)
        throws IOException {
      if (resourcesFail) {
        throw new IOException("not an APK");
      }
      lastResources = resourcesApk;
      lastLoader = loader;
      return null;
    }

    @Override
    public void pluginDisabled(String pluginId, String reason) {"""),
    ("""  public void aPanelThatFailsGivesAnEmptyViewInsteadOfCrashing() throws Exception {
    onLoadBody = c -> c.panels().add("p", "Panel", context -> {
      throw new IllegalStateException("view");
    });""",
     """  public void aPanelThatFailsGivesNothingInsteadOfCrashing() throws Exception {
    onLoadBody = c -> c.panels().add("p", "Panel", () -> {
      throw new IllegalStateException("fragment");
    });"""),
    ("    assertNotNull(factory.create(null));\n", "    assertNull(factory.create());\n"),
])

# ---- the app
APP = "app/src/main/java/org/codirex/asm/"
edit(APP + "PluginSupport.java", [
    (" * project. Panels and the build and save events are not shown yet; a plugin that asks for them is\n * told in the log, nothing more.",
     " * project, and a plugin's panels open from the palette. The build and save events are not\n * delivered yet; a plugin that asks for them is told in the log, nothing more."),
    ("    void changed();\n  }",
     "    void changed();\n\n    /** Opens a panel of a plugin. */\n    void showPanel(String pluginId, String panelId, String title);\n  }"),
    ("  private final Map<String, Command> commands = new LinkedHashMap<>();\n",
     "  private final Map<String, Command> commands = new LinkedHashMap<>();\n  private final Map<String, Panel> panels = new LinkedHashMap<>();\n"),
    ("  private final Context context;\n  private final Screen screen;",
     """  /** A panel a plugin added. */
  static final class Panel {
    final String pluginId;
    final String panelId;
    final String title;
    final PanelFactory factory;

    Panel(String pluginId, String panelId, String title, PanelFactory factory) {
      this.pluginId = pluginId;
      this.panelId = panelId;
      this.title = title;
      this.factory = factory;
    }
  }

  private final Context context;
  private final Screen screen;"""),
    ("    return items;\n  }\n\n  void projectOpened(File directory) {",
     """    for (final Panel panel : panels.values()) {
      items.add(
          new PaletteItem(
              panel.title,
              panel.pluginId,
              icon,
              () -> screen.showPanel(panel.pluginId, panel.panelId, panel.title)));
    }
    return items;
  }

  /** A new fragment of the panel, or null when the plugin is not running or its factory failed. */
  Fragment createPanel(String pluginId, String panelId) {
    Panel panel = panels.get(pluginId + "/" + panelId);
    return panel == null ? null : panel.factory.create();
  }

  void projectOpened(File directory) {"""),
    ("""  public Registration addPanel(String pluginId, String panelId, String title, PanelFactory factory) {
    Log.i(TAG, pluginId + ": panels are not shown yet (" + panelId + ")");
    return () -> {};
  }
""",
     """  public Registration addPanel(String pluginId, String panelId, String title, PanelFactory factory) {
    final String key = pluginId + "/" + panelId;
    panels.put(key, new Panel(pluginId, panelId, title, factory));
    screen.changed();
    return () -> {
      panels.remove(key);
      screen.changed();
    };
  }

  @Override
  public Context resourceContext(String pluginId, File resourcesApk, ClassLoader loader)
      throws IOException {
    return PluginResources.create(context, resourcesApk, loader);
  }
"""),
    ("import org.codirex.asm.plugin.api.PanelFactory;\n",
     "import org.codirex.asm.plugin.api.PanelFactory;\nimport androidx.fragment.app.Fragment;\n"),
])
edit(APP + "MainActivity.java", [
    ("              @Override\n              public void changed() {}\n            });",
     """              @Override
              public void changed() {}

              @Override
              public void showPanel(String pluginId, String panelId, String title) {
                getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.container, PluginPanelFragment.of(pluginId, panelId, title))
                    .addToBackStack(null)
                    .commit();
              }
            });"""),
    ("  @Override\n  public void showPluginSettings(String pluginId) {",
     "  /** The plugins, for a panel to ask for its fragment. */\n  PluginSupport pluginSupport() {\n    return plugins;\n  }\n\n  @Override\n  public void showPluginSettings(String pluginId) {"),
])
edit("app/src/main/res/values/strings_plugins.xml", [
    ("</resources>", "    <string name=\"plugin_panel_missing\">This panel is not available. Is its plugin switched on?</string>\n</resources>"),
])
edit("app/src/main/res/values-ar/strings_plugins.xml", [
    ("</resources>", "    <string name=\"plugin_panel_missing\">هذه الشاشة غير متاحة. هل الإضافة مفعّلة؟</string>\n</resources>"),
])
edit("docs/adr/0049-plugin-system.md", [
    ("\n### Settings page\n", '''
### Resources and panels

A plugin may carry its own resources: `resources` in `plugin.json` names an APK inside the package
(built with aapt2 or taken from a Gradle module). `PluginContext.pluginContext()` is a context over
that APK, so layouts, drawables and strings work as in any app. The resources stay **separate** from
the IDE's: the plugin's theme is `PluginTheme` when the APK defines one, else a plain platform theme
of the IDE's light or dark mode, and the IDE's libraries (Material, AppCompat) are not in the
plugin's resource table, so layouts use the framework's widgets and the plugin's own views.

A panel is a `Fragment` made by the plugin's `PanelFactory` and shown full screen from the command
palette. The fragment's class lives in the plugin's code, which the IDE cannot reload after the app
was killed, so then the IDE makes a fresh one. Its callbacks run on the IDE's main thread without a
guard: a failure while the panel opens is caught and counted against the plugin, a later one is not.

### Settings page
'''),
])
