import pathlib

p = pathlib.Path("app/src/main/java/org/codirex/asm/WorkspaceFragment.java")
s = p.read_text()
dup = (
    "  /** The shown file's path, for plugins; null when no tab is open. */\n"
    "  String shownFile() {\n"
    "    EditorFragment editor = editor();\n"
    "    return editor == null ? null : editor.shownFile();\n"
    "  }\n\n"
)
assert s.count(dup) == 1, s.count(dup)
p.write_text(s.replace(dup, ""))
