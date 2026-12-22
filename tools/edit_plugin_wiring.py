import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:60], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


edit("app/build.gradle.kts", [
    ('    implementation(project(":data:sdk"))\n',
     '    implementation(project(":data:sdk"))\n    implementation(project(":data:plugin"))\n'),
])

edit("feature/editor/src/main/java/org/codirex/asm/feature/editor/EditorFragment.java", [
    ("  public String shownFile() {\n    return currentPath;\n  }\n",
     "  public String shownFile() {\n    return currentPath;\n  }\n\n"
     "  /** The text on the screen for the shown file, or null when no tab is open. */\n"
     "  @Nullable\n"
     "  public String shownText() {\n"
     "    return binding != null && currentPath != null ? binding.editor.getText().toString() : null;\n"
     "  }\n\n"
     "  /** Replaces the whole text of the shown file (one undo step); nothing happens with no tab open. */\n"
     "  public void replaceShownText(String text) {\n"
     "    if (binding != null && currentPath != null && text != null) {\n"
     "      io.github.rosemoe.sora.text.Content content = binding.editor.getText();\n"
     "      int last = content.getLineCount() - 1;\n"
     "      content.replace(0, 0, last, content.getColumnCount(last), text);\n"
     "    }\n"
     "  }\n"),
])

edit("app/src/main/java/org/codirex/asm/WorkspaceFragment.java", [
    ("  private EditorFragment editor() {\n",
     "  /** The shown file's path, for plugins; null when no tab is open. */\n"
     "  String shownFile() {\n"
     "    EditorFragment editor = editor();\n"
     "    return editor == null ? null : editor.shownFile();\n"
     "  }\n\n"
     "  String shownText() {\n"
     "    EditorFragment editor = editor();\n"
     "    return editor == null ? null : editor.shownText();\n"
     "  }\n\n"
     "  void replaceShownText(String text) {\n"
     "    EditorFragment editor = editor();\n"
     "    if (editor != null) {\n"
     "      editor.replaceShownText(text);\n"
     "    }\n"
     "  }\n\n"
     "  /** A plugin wrote this file: the editor reads it again if it is open. */\n"
     "  void pathChangedOnDisk(String relativePath) {\n"
     "    EditorFragment editor = editor();\n"
     "    if (editor != null) {\n"
     "      editor.reloadFromDisk(relativePath);\n"
     "    }\n"
     "  }\n\n"
     "  private EditorFragment editor() {\n"),
])

M = "app/src/main/java/org/codirex/asm/MainActivity.java"
edit(M, [
    ("  private String problemsProject;\n",
     "  private String problemsProject;\n\n  /** The plugins (ADR-0049): their commands show in the palette. */\n  private PluginSupport plugins;\n"),
    ("          .commit();\n    }\n    updateUpButton();\n  }\n",
     "          .commit();\n    }\n    updateUpButton();\n"
     "    plugins =\n"
     "        new PluginSupport(\n"
     "            this,\n"
     "            new PluginSupport.Screen() {\n"
     "              @Override\n"
     "              public WorkspaceFragment workspace() {\n"
     "                return MainActivity.this.workspace();\n"
     "              }\n\n"
     "              @Override\n"
     "              public File projectDirectory() {\n"
     "                return problemsProject == null\n"
     "                    ? null\n"
     "                    : new File(getFilesDir(), \"projects/\" + problemsProject);\n"
     "              }\n\n"
     "              @Override\n"
     "              public void changed() {}\n"
     "            });\n"
     "    plugins.start();\n"
     "  }\n\n"
     "  @Override\n"
     "  protected void onDestroy() {\n"
     "    if (plugins != null) {\n"
     "      plugins.stop();\n"
     "    }\n"
     "    super.onDestroy();\n"
     "  }\n"),
    ("        .replace(R.id.container, WorkspaceFragment.newInstance(name))\n        .addToBackStack(null)\n        .commit();\n  }\n",
     "        .replace(R.id.container, WorkspaceFragment.newInstance(name))\n        .addToBackStack(null)\n        .commit();\n"
     "    if (plugins != null) {\n"
     "      plugins.projectOpened(new File(getFilesDir(), \"projects/\" + name.value()));\n"
     "    }\n  }\n"),
    ("    return items;\n  }\n\n  /** The open project's workspace",
     "    if (plugins != null) {\n      items.addAll(plugins.paletteItems(R.drawable.ic_palette_run));\n    }\n"
     "    return items;\n  }\n\n  /** The open project's workspace"),
])
