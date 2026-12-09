import pathlib
def edit(path, pairs):
    p = pathlib.Path(path); s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)
edit("terminal/service/src/main/java/org/codirex/asm/terminal/service/LanguageServerLauncher.java", [
('  private static final String TAG = "LanguageServer";',
 '  private static final String TAG = "LanguageServer";\n\n  /** clangd on a phone: few jobs, the precompiled headers on disk, quiet. */\n  private static final List<String> CLANGD_SWITCHES =\n      java.util.Arrays.asList("--background-index", "-j=2", "--pch-storage=disk", "--log=error");'),
('    if ("kotlin".equals(language)) {\n      return "kotlin-ls";\n    }\n    return null;',
 '    if ("kotlin".equals(language)) {\n      return "kotlin-ls";\n    }\n    if ("cpp".equals(language)) {\n      return "clangd";\n    }\n    return null;'),
('    command.add(new File(prefix, "bin/sh").getPath());\n    command.add(script.getPath());',
 '    command.add(new File(prefix, "bin/sh").getPath());\n    if ("cpp".equals(language)) {\n      // clangd is a program, not a script: the shell starts it so that termux-exec can run it.\n      command.add("-c");\n      command.add("exec \\"$@\\"");\n      command.add("asm-clangd");\n    }\n    command.add(script.getPath());\n    if ("cpp".equals(language)) {\n      command.addAll(CLANGD_SWITCHES);\n    }')])
E = "feature/editor/src/main/java/org/codirex/asm/feature/editor/"
edit(E + "JavaLanguageServer.java", [
("  private final String workspaceKey;", "  private final String workspaceKey;\n  private final File projectDirectory;"),
("    this.rootUri = uriOf(projectDirectory);", "    this.rootUri = uriOf(projectDirectory);\n    this.projectDirectory = projectDirectory;"),
("    ParcelFileDescriptor descriptor;\n    try {\n      descriptor = service.openLanguageServer(language, workspaceKey);",
 "    ParcelFileDescriptor descriptor;\n    if (\"cpp\".equals(language)) {\n      ClangdSupport.prepare(context, projectDirectory);\n    }\n    try {\n      descriptor = service.openLanguageServer(language, workspaceKey);")])
edit(E + "EditorFragment.java", [
('{"java", "xml", "kotlin"};', '{"java", "xml", "kotlin", "cpp"};'),
('    return "xml".equals(language) ? "XML" : "kotlin".equals(language) ? "Kotlin" : "Java";',
 '    return "xml".equals(language)\n        ? "XML"\n        : "kotlin".equals(language) ? "Kotlin" : "cpp".equals(language) ? "C/C++" : "Java";'),
("  private static String lspLanguage(@Nullable String path) {", "  private String lspLanguage(@Nullable String path) {"),
('    if (language == SourceLanguage.JAVA) {\n      return "java";\n    }',
 '    if (language == SourceLanguage.JAVA) {\n      return "java";\n    }\n    android.content.Context context = getContext();\n    if ((language == SourceLanguage.C || language == SourceLanguage.CPP)\n        && context != null\n        && AsmSettings.flag(context, AsmSettings.NATIVE_CLANGD, true)) {\n      return "cpp";\n    }'),
('          "xml".equals(language) ? "lemminx" : "kotlin".equals(language) ? "kotlin-ls" : "jdtls";',
 '          "xml".equals(language)\n              ? "lemminx"\n              : "cpp".equals(language) ? "clang" : "kotlin".equals(language) ? "kotlin-ls" : "jdtls";'),
('                  : "kotlin".equals(language)\n                      ? R.string.editor_kotlin_server_missing\n                      : R.string.editor_java_server_missing,',
 '                  : "cpp".equals(language)\n                      ? R.string.editor_cpp_server_missing\n                      : "kotlin".equals(language)\n                          ? R.string.editor_kotlin_server_missing\n                          : R.string.editor_java_server_missing,'),
('                : relative.endsWith(".kt") || relative.endsWith(".kts") ? "Kotlin" : "Java";',
 '                : relative.endsWith(".kt") || relative.endsWith(".kts")\n                    ? "Kotlin"\n                    : isNative(relative) ? "C/C++" : "Java";'),
("  /** Tells the host about the problems of a file, wherever it is shown (or not shown at all). */",
 "  private static boolean isNative(String path) {\n    SourceLanguage language = SourceLanguage.forPath(path);\n    return language == SourceLanguage.C || language == SourceLanguage.CPP;\n  }\n\n  /** Tells the host about the problems of a file, wherever it is shown (or not shown at all). */"),
("            && language != SourceLanguage.GROOVY\n            && language != SourceLanguage.KOTLIN)) {",
 "            && language != SourceLanguage.GROOVY\n            && language != SourceLanguage.C\n            && language != SourceLanguage.CPP\n            && language != SourceLanguage.KOTLIN)) {")])
