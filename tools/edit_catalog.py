import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


P = "feature/plugins/src/main/java/org/codirex/asm/feature/plugins/"

edit(P + "PluginsHost.java", [
    ("  void install(Uri file, Set<PluginPermission> approved, Result<PluginInfo> result);",
     "  void install(Uri file, Set<PluginPermission> approved, String source, Result<PluginInfo> result);"),
    ("   * value is set; if it was installed but could not start, {@code error} says why as well.",
     "   * value is set; if it was installed but could not start, {@code error} says why as well.\n"
     "   * {@code source} is {@code file} or {@code catalog}."),
])

edit(P + "PluginsFragment.java", [
    ("    void showPluginSettings(String pluginId);\n  }",
     "    void showPluginSettings(String pluginId);\n\n"
     "    /** Shows the plugin catalog. */\n    void showCatalog();\n\n"
     "    /** What the catalog screen needs from the app. */\n    CatalogHost catalogHost();\n  }"),
    ("  @Nullable\n  @Override\n  public View onCreateView(",
     "  @Override\n  public void onCreate(@Nullable Bundle savedInstanceState) {\n"
     "    super.onCreate(savedInstanceState);\n"
     "    // The catalog hands back a downloaded, checked file; it goes through the same install prompt.\n"
     "    getParentFragmentManager()\n"
     "        .setFragmentResultListener(\n"
     "            CatalogFragment.RESULT,\n"
     "            this,\n"
     "            (key, result) -> {\n"
     "              String file = result.getString(CatalogFragment.FILE);\n"
     "              if (file != null) {\n"
     "                picked(Uri.parse(file), \"catalog\");\n"
     "              }\n"
     "            });\n"
     "  }\n\n"
     "  @Nullable\n  @Override\n  public View onCreateView("),
    ("    binding.install.setOnClickListener(v -> picker.launch(new String[] {\"*/*\"}));",
     "    binding.install.setOnClickListener(v -> picker.launch(new String[] {\"*/*\"}));\n"
     "    binding.catalog.setOnClickListener(v -> ((Host) requireActivity()).showCatalog());"),
    ("  private void picked(@Nullable final Uri file) {\n    if (file == null) {\n      return;\n    }\n",
     "  private void picked(@Nullable final Uri file) {\n    picked(file, \"file\");\n  }\n\n"
     "  private void picked(@Nullable final Uri file, final String source) {\n    if (file == null) {\n      return;\n    }\n"),
    ("            confirm(file, preview);", "            confirm(file, preview, source);"),
    ("  private void confirm(final Uri file, PluginPreview preview) {",
     "  private void confirm(final Uri file, PluginPreview preview, final String source) {"),
    ("(d, w) -> install(file, approved))", "(d, w) -> install(file, approved, source))"),
    ("  private void install(Uri file, Set<PluginPermission> approved) {",
     "  private void install(Uri file, Set<PluginPermission> approved, String source) {"),
    ("    host.install(\n        file,\n        approved,\n        (plugin, error) -> {",
     "    host.install(\n        file,\n        approved,\n        source,\n        (plugin, error) -> {"),
])

edit("feature/plugins/src/main/res/layout/fragment_plugins.xml", [
    ('''    <com.google.android.material.button.MaterialButton
        android:id="@+id/install"
        style="@style/Widget.Material3.Button.TonalButton"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginHorizontal="16dp"
        android:layout_marginVertical="12dp"
        android:text="@string/plugins_install_from_file" />
''',
     '''    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginHorizontal="16dp"
        android:layout_marginVertical="12dp"
        android:orientation="horizontal">

        <com.google.android.material.button.MaterialButton
            android:id="@+id/install"
            style="@style/Widget.Material3.Button.TonalButton"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_marginEnd="8dp"
            android:text="@string/plugins_install_from_file" />

        <com.google.android.material.button.MaterialButton
            android:id="@+id/catalog"
            style="@style/Widget.Material3.Button.OutlinedButton"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:text="@string/plugins_browse_catalog" />
    </LinearLayout>
'''),
])

edit("app/src/main/java/org/codirex/asm/PluginsController.java", [
    ("  public void install(\n      final Uri file, final Set<PluginPermission> approved, final Result<PluginInfo> result) {",
     "  public void install(\n      final Uri file,\n      final Set<PluginPermission> approved,\n      final String source,\n      final Result<PluginInfo> result) {"),
    ('installed = support.store().install(copy, approved, "file");',
     "installed = support.store().install(copy, approved, source);"),
])

edit("app/src/main/java/org/codirex/asm/MainActivity.java", [
    ("  private PluginsController pluginsController;\n",
     "  private PluginsController pluginsController;\n  private CatalogController catalogController;\n"),
    ("  @Override\n  public org.codirex.asm.feature.plugins.PluginsHost pluginsHost() {",
     "  @Override\n  public void showCatalog() {\n    getSupportFragmentManager()\n        .beginTransaction()\n"
     "        .replace(R.id.container, new org.codirex.asm.feature.plugins.CatalogFragment())\n"
     "        .addToBackStack(null)\n        .commit();\n  }\n\n"
     "  @Override\n  public org.codirex.asm.feature.plugins.CatalogHost catalogHost() {\n"
     "    if (catalogController == null) {\n      catalogController = new CatalogController(this, plugins);\n    }\n"
     "    return catalogController;\n  }\n\n"
     "  @Override\n  public org.codirex.asm.feature.plugins.PluginsHost pluginsHost() {"),
])

edit("docs/adr/0049-plugin-system.md", [
    ("## Consequences\n",
     "## The catalog client\n\n"
     "The plugins screen has a **Browse the catalog** button. `PluginCatalog` (in `data:plugin`) reads an\n"
     "`index.json` ([`PluginIndex`]) from an https address, by default `PluginCatalog.DEFAULT_ADDRESS`\n"
     "(a repository `codirex/asm-plugins`); the person can change the address in the catalog screen.\n"
     "A tap downloads the package of the newest version of that plugin into the cache, refuses it unless\n"
     "its size and SHA-256 match the entry, and hands the file to the normal install prompt, which shows\n"
     "what the plugin asks for. Plain http is refused, also after a redirect; an index is limited to\n"
     "1 MB and a package to 32 MB. The screen marks a plugin as installed, as having an update (a newer\n"
     "version than the installed one) or as needing a newer IDE. The checksum protects against a damaged\n"
     "or swapped package, not against a catalog whose owner is hostile; that is why the install prompt\n"
     "stays and why signing is still an open item. Index format and publishing: `docs/plugins.md`.\n\n"
     "## Consequences\n"),
    ("- Signing of packages and of the catalog index.\n",
     "- Signing of packages and of the catalog index.\n- The default catalog repository `codirex/asm-plugins` has to be created and filled by the owner.\n"),
])
print("ok")
