import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


edit("domain/plugin/src/main/java/org/codirex/asm/domain/plugin/PluginManifest.java", [
    ("  private final String author;\n  private final String entry;\n",
     "  private final String author;\n  private final String entry;\n  private final String icon;\n"),
    ("      String entry,\n      Set<PluginPermission> permissions,",
     "      String entry,\n      String icon,\n      Set<PluginPermission> permissions,"),
    ("    this.entry = entry;\n", "    this.entry = entry;\n    this.icon = icon;\n"),
    ("    Set<PluginPermission> permissions = EnumSet.noneOf(PluginPermission.class);\n    for (String name2",
     "    String icon = text(map, \"icon\", false, 200);\n"
     "    if (!icon.isEmpty()) {\n"
     "      String lower = icon.toLowerCase(java.util.Locale.ROOT);\n"
     "      if (!isSafeRelativePath(icon) || icon.endsWith(\"/\")) {\n"
     "        throw new PluginException(\"icon is not a file inside the plugin: \" + icon);\n"
     "      }\n"
     "      if (!(lower.endsWith(\".png\") || lower.endsWith(\".webp\") || lower.endsWith(\".jpg\")\n"
     "          || lower.endsWith(\".jpeg\"))) {\n"
     "        throw new PluginException(\"icon must be a PNG, WebP or JPEG file: \" + icon);\n"
     "      }\n"
     "    }\n\n"
     "    Set<PluginPermission> permissions = EnumSet.noneOf(PluginPermission.class);\n    for (String name2"),
    ("        text(map, \"author\", false, 120),\n        entry,\n        permissions,",
     "        text(map, \"author\", false, 120),\n        entry,\n        icon,\n        permissions,"),
    ("  public Set<PluginPermission> permissions() {\n",
     "  /** The icon's path inside the package, or empty when the plugin has none. */\n"
     "  public String icon() {\n    return icon;\n  }\n\n"
     "  public Set<PluginPermission> permissions() {\n"),
])

edit("data/plugin/src/main/java/org/codirex/asm/data/plugin/PluginPackage.java", [
    ("  static final String DEX = \"classes.dex\";\n",
     "  static final String DEX = \"classes.dex\";\n\n  /** An icon bigger than this is refused: it is a 96 dp picture, not a photograph. */\n  static final long MAX_ICON_BYTES = 256 * 1024;\n"),
    ("      return new PluginPackage(manifest, hasDex);\n",
     "      if (!manifest.icon().isEmpty()) {\n"
     "        ZipEntry icon = zip.getEntry(manifest.icon());\n"
     "        if (icon == null || icon.isDirectory()) {\n"
     "          throw new PluginException(\n"
     "              \"the manifest names the icon \" + manifest.icon() + \" but it is not in the plugin file\");\n"
     "        }\n"
     "        long iconSize = icon.getSize() < 0 ? measure(zip, icon, MAX_ICON_BYTES + 1) : icon.getSize();\n"
     "        if (iconSize > MAX_ICON_BYTES) {\n"
     "          throw new PluginException(\"the icon is larger than \" + (MAX_ICON_BYTES >> 10) + \" KB\");\n"
     "        }\n"
     "      }\n"
     "      return new PluginPackage(manifest, hasDex);\n"),
    ("  private static void requirePresent(Set<String> names, String path) throws PluginException {\n",
     "  /** The icon's bytes, or null when the plugin has none. The package was checked by {@link #inspect}. */\n"
     "  static byte[] readIcon(File file, PluginManifest manifest) throws IOException {\n"
     "    if (manifest.icon().isEmpty()) {\n      return null;\n    }\n"
     "    try (ZipFile zip = new ZipFile(file)) {\n"
     "      ZipEntry entry = zip.getEntry(manifest.icon());\n"
     "      if (entry == null || entry.isDirectory()) {\n        return null;\n      }\n"
     "      try (InputStream in = zip.getInputStream(entry)) {\n"
     "        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();\n"
     "        byte[] buffer = new byte[8 * 1024];\n"
     "        long total = 0;\n"
     "        int n;\n"
     "        while ((n = in.read(buffer)) > 0) {\n"
     "          total += n;\n"
     "          if (total > MAX_ICON_BYTES) {\n            return null;\n          }\n"
     "          out.write(buffer, 0, n);\n"
     "        }\n"
     "        return out.toByteArray();\n"
     "      }\n"
     "    }\n"
     "  }\n\n"
     "  private static void requirePresent(Set<String> names, String path) throws PluginException {\n"),
])

edit("data/plugin/src/main/java/org/codirex/asm/data/plugin/PluginStore.java", [
    ("    return PluginPackage.inspect(file, limits).manifest();\n  }\n",
     "    return PluginPackage.inspect(file, limits).manifest();\n  }\n\n"
     "  /** The plugin's icon from a package that {@link #inspect} accepted, or null when it has none. */\n"
     "  public byte[] iconOf(File file, PluginManifest manifest) throws IOException {\n"
     "    return PluginPackage.readIcon(file, manifest);\n  }\n"),
])

edit("data/plugin/src/main/java/org/codirex/asm/data/plugin/InstalledPlugin.java", [
    ("  public boolean allows(PluginPermission permission) {",
     "  /** The icon file, or null when the plugin has none. */\n"
     "  public File iconFile() {\n"
     "    if (manifest.icon().isEmpty()) {\n      return null;\n    }\n"
     "    File icon = new File(directory, manifest.icon());\n"
     "    return icon.isFile() ? icon : null;\n  }\n\n"
     "  public boolean allows(PluginPermission permission) {"),
])

edit("app/src/main/java/org/codirex/asm/MainActivity.java", [
    ("getString(R.string.palette_plugins), \"\", R.drawable.ic_palette_run, this::showPlugins));",
     "getString(R.string.palette_plugins), \"\", R.drawable.ic_palette_plugins, this::showPlugins));"),
])

edit("docs/adr/0049-plugin-system.md", [
    ("template folders). A path that is",
     "template folders). An optional `icon` in the manifest names a PNG, WebP or JPEG of at most\n256 KB in the package; it is shown in the plugin list and the install prompt (a default puzzle-piece icon when\nabsent). A path that is"),
])


# ---- the plugins screen: the icon in the list and in the install prompt

FP = "feature/plugins/src/main/java/org/codirex/asm/feature/plugins/PluginsFragment.java"
edit(FP, [
    ("import android.net.Uri;", "import android.graphics.Bitmap;\nimport android.net.Uri;"),
    ("import org.codirex.asm.feature.plugins.databinding.FragmentPluginsBinding;",
     "import org.codirex.asm.feature.plugins.databinding.DialogInstallBinding;\n"
     "import org.codirex.asm.feature.plugins.databinding.FragmentPluginsBinding;"),
    ("        (manifest, error) -> {\n          if (binding == null) {\n            return;\n          }\n"
     "          binding.progress.setVisibility(View.GONE);\n          if (manifest == null) {\n"
     "            say(getString(R.string.plugins_error_package, error));\n          } else {\n"
     "            confirm(file, manifest);\n          }\n        });",
     "        (preview, error) -> {\n          if (binding == null) {\n            return;\n          }\n"
     "          binding.progress.setVisibility(View.GONE);\n          if (preview == null) {\n"
     "            say(getString(R.string.plugins_error_package, error));\n          } else {\n"
     "            confirm(file, preview);\n          }\n        });"),
    ("  private void confirm(final Uri file, PluginManifest manifest) {\n",
     "  private void confirm(final Uri file, PluginPreview preview) {\n    PluginManifest manifest = preview.manifest;\n"),
    ("    String author = manifest.author() == null || manifest.author().isEmpty() ? manifest.id() : manifest.author();\n"
     "    new MaterialAlertDialogBuilder(requireContext())\n"
     "        .setTitle(getString(R.string.plugins_confirm_title, manifest.name(), manifest.version().toString()))\n"
     "        .setMessage(getString(R.string.plugins_confirm_by, author) + \"\\n\\n\" + text)\n",
     "    String author =\n        manifest.author() == null || manifest.author().isEmpty() ? manifest.id() : manifest.author();\n\n"
     "    DialogInstallBinding dialog = DialogInstallBinding.inflate(LayoutInflater.from(requireContext()));\n"
     "    dialog.title.setText(getString(R.string.plugins_item_title, manifest.name(), manifest.version().toString()));\n"
     "    dialog.by.setText(getString(R.string.plugins_confirm_by, author));\n"
     "    dialog.details.setText(text.toString().trim());\n"
     "    int sizePx = Math.round(56 * getResources().getDisplayMetrics().density);\n"
     "    Bitmap icon = PluginIcons.fromBytes(preview.icon, sizePx);\n"
     "    if (icon != null) {\n      dialog.icon.setImageBitmap(icon);\n    } else {\n"
     "      dialog.icon.setImageResource(R.drawable.ic_plugin);\n"
     "      int pad = Math.round(14 * getResources().getDisplayMetrics().density);\n"
     "      dialog.icon.setPadding(pad, pad, pad, pad);\n    }\n"
     "    new MaterialAlertDialogBuilder(requireContext())\n"
     "        .setView(dialog.getRoot())\n"),
])

CP = "app/src/main/java/org/codirex/asm/PluginsController.java"
edit(CP, [
    ("import org.codirex.asm.feature.plugins.PluginInfo;\n",
     "import org.codirex.asm.feature.plugins.PluginInfo;\nimport org.codirex.asm.feature.plugins.PluginPreview;\n"),
    ("    List<String> permissions = new ArrayList<>();\n    for (PluginPermission permission : plugin.approved()) {\n"
     "      permissions.add(permission.id());\n    }\n",
     "    List<String> permissions = new ArrayList<>();\n    int risky = 0;\n"
     "    for (PluginPermission permission : plugin.approved()) {\n      permissions.add(permission.id());\n"
     "      if (permission.risky()) {\n        risky++;\n      }\n    }\n"
     "    File iconFile = plugin.iconFile();\n"),
    ("        plugin.crashes(),\n        permissions);",
     "        plugin.crashes(),\n        permissions,\n        risky,\n        iconFile == null ? null : iconFile.getPath());"),
    ("public void inspect(final Uri file, final Result<PluginManifest> result) {",
     "public void inspect(final Uri file, final Result<PluginPreview> result) {"),
    ("              PluginManifest manifest = null;\n              String error = null;\n              File copy = null;\n"
     "              try {\n                copy = copyOf(file);\n                manifest = support.store().inspect(copy);\n",
     "              PluginPreview preview = null;\n              String error = null;\n              File copy = null;\n"
     "              try {\n                copy = copyOf(file);\n"
     "                PluginManifest manifest = support.store().inspect(copy);\n"
     "                preview = new PluginPreview(manifest, support.store().iconOf(copy, manifest));\n"),
    ("              deliver(result, manifest, error);", "              deliver(result, preview, error);"),
    ("private void deliver(final Result<PluginManifest> result, final PluginManifest value, final String error) {",
     "private void deliver(final Result<PluginPreview> result, final PluginPreview value, final String error) {"),
])

edit("feature/plugins/src/main/res/values/strings.xml", [
    ("</resources>",
     '    <string name="plugins_perm_summary">%1$d permissions \u00b7 %2$d risky</string>\n'
     '    <string name="plugins_perm_summary_none">No permissions</string>\n</resources>'),
])
edit("feature/plugins/src/main/res/values-ar/strings.xml", [
    ("</resources>",
     '    <string name="plugins_perm_summary">%1$d \u0623\u0630\u0648\u0646\u0627\u062a \u00b7 %2$d \u062e\u0637\u0631\u0629</string>\n'
     '    <string name="plugins_perm_summary_none">\u0628\u062f\u0648\u0646 \u0623\u0630\u0648\u0646\u0627\u062a</string>\n</resources>'),
])
