import pathlib


def t(s):
    return s[1:] if s.startswith("\n") else s


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


edit(
    "domain/lsp/src/main/java/org/codirex/asm/domain/lsp/LanguageSession.java",
    [
        (
            "  /** Tells the server a document is closed. */\n",
            t('''
  /** Sends settings to the server, as {@code workspace/didChangeConfiguration}. */
  public void configure(Map<String, Object> settings) throws IOException {
    Map<String, Object> params = new LinkedHashMap<>();
    params.put("settings", settings);
    client.notify("workspace/didChangeConfiguration", params);
  }

  /** Tells the server a document is closed. */
'''),
        )
    ],
)

J = "feature/editor/src/main/java/org/codirex/asm/feature/editor/"
edit(
    J + "JavaLanguageServer.java",
    [
        (
            "  /** The edits that format the document, last position first; null if the server did not answer. */\n",
            t('''
  /** Sends settings to the running server; false if it is not ready or did not take them. */
  boolean configure(Map<String, Object> settings) {
    LanguageSession current;
    synchronized (lock) {
      if (state != State.READY || session == null) {
        return false;
      }
      current = session;
    }
    try {
      current.configure(settings);
      return true;
    } catch (java.io.IOException | RuntimeException e) {
      return false;
    }
  }

  /** The edits that format the document, last position first; null if the server did not answer. */
'''),
        )
    ],
)

# EditorFragment: replace formatDocument and applyFormatting as one block.
p = pathlib.Path(J + "EditorFragment.java")
s = p.read_text()
a = s.index("  /** Formats the shown Java file the way the server does. */")
b = s.index("  private static String identifierAt(")
assert s.count("  /** Formats the shown Java file the way the server does. */") == 1
assert s.count("  private static String identifierAt(") == 1
new_block = t('''
  /** Formats the shown file with the server of its language, after sending it the settings. */
  private void formatDocument() {
    formatDocument(false);
  }

  /** {@code quiet}: no messages, for the format on save. */
  private void formatDocument(boolean quiet) {
    final String path = currentPath;
    final JavaLanguageServer server = serverFor(path);
    if (binding == null || server == null) {
      return;
    }
    final android.content.Context context = requireContext().getApplicationContext();
    final String language = lspLanguage(path);
    final int tabSize = FormatSettings.tabSize(context, language);
    final String text = binding.editor.getText().toString();
    final String uri = uriOf(path);
    new Thread(
            () -> {
              FormatSettings.send(context, language, server);
              List<TextEdit> edits = server.format(uri, text, tabSize);
              handler.post(() -> applyFormatting(path, text, edits, quiet));
            },
            "java-format")
        .start();
  }

  private void applyFormatting(
      String path, String before, @Nullable List<TextEdit> edits, boolean quiet) {
    if (binding == null) {
      return;
    }
    if (edits == null) {
      if (!quiet) {
        say(R.string.editor_java_not_available);
      }
      return;
    }
    // The edits are for the text the server saw: if the person typed since, they do not fit.
    if (!path.equals(currentPath) || !before.equals(binding.editor.getText().toString())) {
      if (!quiet) {
        say(R.string.editor_java_text_changed);
      }
      return;
    }
    boolean changed = false;
    if (!edits.isEmpty()) {
      io.github.rosemoe.sora.text.Content content = binding.editor.getText();
      content.beginBatchEdit();
      for (TextEdit edit : edits) {
        int lastLine = content.getLineCount() - 1;
        int startLine = Math.min(edit.startLine(), lastLine);
        int endLine = Math.min(edit.endLine(), lastLine);
        content.replace(
            startLine,
            Math.min(edit.startCharacter(), content.getColumnCount(startLine)),
            endLine,
            Math.min(edit.endCharacter(), content.getColumnCount(endLine)),
            edit.newText());
      }
      content.endBatchEdit();
      changed = true;
    }
    changed |= orderAndroidAttributes(path);
    if (!changed && !quiet) {
      say(R.string.editor_java_already_formatted);
    }
    if (!quiet
        && "java".equals(lspLanguage(path))
        && AsmSettings.flag(
            binding.getRoot().getContext(), AsmSettings.FORMAT_JAVA_IMPORTS, true)) {
      runOrganizeImports();
    }
  }

  /** Puts the attributes of an Android XML file in Android Studio's order, if the setting asks. */
  private boolean orderAndroidAttributes(String path) {
    if (!AsmSettings.flag(
            binding.getRoot().getContext(), AsmSettings.FORMAT_XML_ANDROID_ORDER, true)
        || !AndroidAttributeOrder.appliesTo(path)) {
      return false;
    }
    io.github.rosemoe.sora.text.Content content = binding.editor.getText();
    String text = content.toString();
    String ordered = AndroidAttributeOrder.apply(text);
    if (ordered.equals(text)) {
      return false;
    }
    int lastLine = content.getLineCount() - 1;
    content.beginBatchEdit();
    content.replace(0, 0, lastLine, content.getColumnCount(lastLine), ordered);
    content.endBatchEdit();
    return true;
  }

''')
s = s[:a] + new_block + s[b:]
old = "  public void onPause() {\n    snapshotCurrent();\n"
assert s.count(old) == 1
s = s.replace(
    old,
    t('''
  public void onPause() {
    if (binding != null
        && currentPath != null
        && AsmSettings.flag(requireContext(), AsmSettings.FORMAT_ON_SAVE, false)) {
      formatDocument(true);
    }
    snapshotCurrent();
'''),
)
p.write_text(s)

edit(
    "feature/settings/src/main/res/values/arrays.xml",
    [
        (
            t('''
    <string-array name="settings_fmt_java_engine_entries" translatable="false">
        <item>Google Java Format</item>
        <item>Eclipse JDT</item>
    </string-array>
    <string-array name="settings_fmt_java_engine_values" translatable="false">
        <item>google-java-format</item>
        <item>eclipse</item>
    </string-array>
'''),
            t('''
    <string-array name="settings_fmt_java_engine_entries" translatable="false">
        <item>Eclipse JDT</item>
    </string-array>
    <string-array name="settings_fmt_java_engine_values" translatable="false">
        <item>eclipse</item>
    </string-array>
'''),
        ),
        (
            t('''
    <string-array name="settings_fmt_kotlin_engine_entries" translatable="false">
        <item>ktfmt</item>
        <item>ktlint</item>
    </string-array>
    <string-array name="settings_fmt_kotlin_engine_values" translatable="false">
        <item>ktfmt</item>
        <item>ktlint</item>
    </string-array>
'''),
            t('''
    <string-array name="settings_fmt_kotlin_engine_entries" translatable="false">
        <item>ktfmt</item>
    </string-array>
    <string-array name="settings_fmt_kotlin_engine_values" translatable="false">
        <item>ktfmt</item>
    </string-array>
'''),
        ),
    ],
)
edit(
    "feature/settings/src/main/res/xml/prefs_formatters.xml",
    [('app:defaultValue="google-java-format"', 'app:defaultValue="eclipse"')],
)
