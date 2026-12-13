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
    "core/preferences/src/main/java/org/codirex/asm/core/preferences/AsmSettings.java",
    [
        (
            '  public static final String FORMAT_ON_SAVE = "format_on_save";\n',
            t('''
  public static final String EDITOR_FONT = "editor_font";
  public static final String EDITOR_WHITESPACE = "editor_whitespace";
  public static final String EDITOR_RULER = "editor_ruler";
  public static final String EDITOR_MINIMAP = "editor_minimap";
  public static final String EDITOR_OVERSCROLL = "editor_overscroll";
  public static final String EDITOR_QUICK_KEYS = "editor_quick_keys";
  public static final String EDITOR_COMPLETION = "editor_completion";
  public static final String EDITOR_ENTER_ACCEPTS = "editor_enter_accepts";
  public static final String EDITOR_FORMAT_PASTE = "editor_format_paste";
  public static final String EDITOR_AUTOSAVE_DELAY = "editor_autosave_delay";
  public static final String EDITOR_REOPEN_TABS = "editor_reopen_tabs";
  public static final String FORMAT_ON_SAVE = "format_on_save";
'''),
        ),
        (
            "  public static boolean flag(Context context, String key, boolean fallback) {\n",
            t('''
  /** {@code jetbrains} (the bundled font) or {@code system} (the device's monospace font). */
  public static String editorFont(Context context) {
    return choice(context, EDITOR_FONT, "jetbrains", "jetbrains", "system");
  }

  /** {@code none}, {@code leading} or {@code all}: which spaces and tabs the editor draws. */
  public static String editorWhitespace(Context context) {
    return choice(context, EDITOR_WHITESPACE, "none", "none", "leading", "all");
  }

  /** The column of the ruler line, or 0 for none. */
  public static int editorRulerColumn(Context context) {
    String value = choice(context, EDITOR_RULER, "off", "off", "80", "100", "120");
    return "off".equals(value) ? 0 : Integer.parseInt(value);
  }

  /** How long after the last change the open file is saved, in milliseconds. */
  public static long editorAutoSaveDelayMs(Context context) {
    return Long.parseLong(choice(context, EDITOR_AUTOSAVE_DELAY, "1000", "500", "1000", "2000", "5000"));
  }

  public static boolean flag(Context context, String key, boolean fallback) {
'''),
        ),
    ],
)

edit(
    "feature/settings/src/test/java/org/codirex/asm/feature/settings/SettingsKeysTest.java",
    [
        (
            "      AsmSettings.EDITOR_FAST_DELETE,\n",
            t('''
      AsmSettings.EDITOR_FAST_DELETE,
      AsmSettings.EDITOR_FONT,
      AsmSettings.EDITOR_WHITESPACE,
      AsmSettings.EDITOR_RULER,
      AsmSettings.EDITOR_MINIMAP,
      AsmSettings.EDITOR_OVERSCROLL,
      AsmSettings.EDITOR_QUICK_KEYS,
      AsmSettings.EDITOR_COMPLETION,
      AsmSettings.EDITOR_ENTER_ACCEPTS,
      AsmSettings.EDITOR_FORMAT_PASTE,
      AsmSettings.EDITOR_AUTOSAVE_DELAY,
      AsmSettings.EDITOR_REOPEN_TABS,
'''),
        )
    ],
)


def switch(key, default, title, summary=None):
    lines = [
        "        <SwitchPreferenceCompat",
        '            app:defaultValue="%s"' % default,
        '            app:iconSpaceReserved="false"',
        '            app:key="%s"' % key,
    ]
    if summary:
        lines.append('            app:summary="@string/%s"' % summary)
    lines.append('            app:title="@string/%s" />' % title)
    return "\n".join(lines) + "\n"


def listing(key, default, entries, values, title, summary=None):
    lines = [
        "        <ListPreference",
        '            app:defaultValue="%s"' % default,
        '            app:entries="@array/%s"' % entries,
        '            app:entryValues="@array/%s"' % values,
        '            app:iconSpaceReserved="false"',
        '            app:key="%s"' % key,
    ]
    lines.append('            app:title="@string/%s"' % title)
    lines.append('            app:useSimpleSummaryProvider="true" />')
    return "\n".join(lines) + "\n"


font = listing("editor_font", "jetbrains", "settings_font_entries", "settings_font_values", "settings_editor_font")
ruler = listing("editor_ruler", "off", "settings_ruler_entries", "settings_ruler_values", "settings_editor_ruler")
white = listing("editor_whitespace", "none", "settings_whitespace_entries", "settings_whitespace_values", "settings_editor_whitespace")
autosave = listing("editor_autosave_delay", "1000", "settings_autosave_entries", "settings_autosave_values", "settings_editor_autosave")

display_more = (
    white
    + switch("editor_minimap", "false", "settings_editor_minimap", "settings_editor_minimap_summary")
    + switch("editor_overscroll", "true", "settings_editor_overscroll", "settings_editor_overscroll_summary")
    + switch("editor_quick_keys", "true", "settings_editor_quick_keys", "settings_editor_quick_keys_summary")
)
typing_more = (
    switch("editor_completion", "true", "settings_editor_completion", "settings_editor_completion_summary")
    + switch("editor_enter_accepts", "false", "settings_editor_enter_accepts", "settings_editor_enter_accepts_summary")
    + switch("editor_format_paste", "false", "settings_editor_format_paste", "settings_editor_format_paste_summary")
)
saving = (
    "\n    <PreferenceCategory\n"
    '        app:iconSpaceReserved="false"\n'
    '        app:title="@string/settings_editor_saving">\n'
    + autosave
    + switch("editor_reopen_tabs", "true", "settings_editor_reopen", "settings_editor_reopen_summary")
    + "    </PreferenceCategory>\n"
)

edit(
    "feature/settings/src/main/res/xml/prefs_editor.xml",
    [
        (
            t('''
            app:key="editor_line_spacing"
            app:title="@string/settings_editor_line_spacing"
            app:useSimpleSummaryProvider="true" />
'''),
            t('''
            app:key="editor_line_spacing"
            app:title="@string/settings_editor_line_spacing"
            app:useSimpleSummaryProvider="true" />
''')
            + font
            + ruler,
        ),
        (
            t('''
            app:title="@string/settings_editor_pinch" />
    </PreferenceCategory>
'''),
            '            app:title="@string/settings_editor_pinch" />\n' + display_more + "    </PreferenceCategory>\n",
        ),
        (
            t('''
            app:title="@string/settings_editor_fast_delete" />
    </PreferenceCategory>
'''),
            '            app:title="@string/settings_editor_fast_delete" />\n' + typing_more + "    </PreferenceCategory>\n" + saving,
        ),
    ],
)

F = "feature/editor/src/main/java/org/codirex/asm/feature/editor/EditorFragment.java"
edit(
    F,
    [
        ("  private static final long AUTO_SAVE_DELAY_MS = 1000;\n", ""),
        (
            "    handler.postDelayed(autoSave, AUTO_SAVE_DELAY_MS);\n",
            "    handler.postDelayed(autoSave, AsmSettings.editorAutoSaveDelayMs(requireContext()));\n",
        ),
        (
            "    binding.quickKeysScroll.setVisibility(visibility);\n",
            t('''
    boolean quickKeys =
        shown && AsmSettings.flag(requireContext(), AsmSettings.EDITOR_QUICK_KEYS, true);
    binding.quickKeysScroll.setVisibility(quickKeys ? View.VISIBLE : View.GONE);
'''),
        ),
        (
            "      viewModel.snapshot(currentPath, binding.editor.getText().toString());\n",
            t('''
      android.content.Context context = getContext();
      boolean trim = context != null && AsmSettings.flag(context, AsmSettings.FORMAT_TRIM_TRAILING, true);
      boolean newline = context != null && AsmSettings.flag(context, AsmSettings.FORMAT_FINAL_NEWLINE, true);
      viewModel.snapshot(
          currentPath, TextTidy.apply(binding.editor.getText().toString(), trim, newline));
'''),
        ),
        (
            "    binding.editor.getProps().deleteEmptyLineFast = AsmSettings.flag(context, AsmSettings.EDITOR_FAST_DELETE, true);\n  }\n",
            t('''
    binding.editor.getProps().deleteEmptyLineFast = AsmSettings.flag(context, AsmSettings.EDITOR_FAST_DELETE, true);
    applyMoreEditorSettings(context);
  }

  /** The font, whitespace, ruler, minimap, scrolling and completion settings. */
  private void applyMoreEditorSettings(android.content.Context context) {
    android.graphics.Typeface face = android.graphics.Typeface.MONOSPACE;
    if ("jetbrains".equals(AsmSettings.editorFont(context))) {
      android.graphics.Typeface mono =
          androidx.core.content.res.ResourcesCompat.getFont(
              context, org.codirex.asm.core.ui.R.font.jetbrains_mono_regular);
      if (mono != null) {
        face = mono;
      }
    }
    binding.editor.setTypefaceText(face);

    String whitespace = AsmSettings.editorWhitespace(context);
    int flags = 0;
    if (!"none".equals(whitespace)) {
      flags |=
          io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_LEADING
              | io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_FOR_EMPTY_LINE;
    }
    if ("all".equals(whitespace)) {
      flags |=
          io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_INNER
              | io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_TRAILING;
    }
    binding.editor.setNonPrintablePaintingFlags(flags);

    binding.editor.getProps().hardwrapColumn = AsmSettings.editorRulerColumn(context);
    binding.editor.getProps().showMinimap = AsmSettings.flag(context, AsmSettings.EDITOR_MINIMAP, false);
    binding.editor.getProps().overScrollEnabled = AsmSettings.flag(context, AsmSettings.EDITOR_OVERSCROLL, true);
    binding.editor.getProps().formatPastedText = AsmSettings.flag(context, AsmSettings.EDITOR_FORMAT_PASTE, false);
    binding.editor.getProps().selectCompletionItemOnEnterForSoftKbd =
        AsmSettings.flag(context, AsmSettings.EDITOR_ENTER_ACCEPTS, false);
    binding.editor
        .getComponent(io.github.rosemoe.sora.widget.component.EditorAutoCompletion.class)
        .setEnabled(AsmSettings.flag(context, AsmSettings.EDITOR_COMPLETION, true));
  }
'''),
        ),
    ],
)

V = "feature/editor/src/main/java/org/codirex/asm/feature/editor/EditorViewModel.java"
edit(
    V,
    [
        ("import androidx.lifecycle.LiveData;\n", "import android.content.Context;\nimport androidx.lifecycle.LiveData;\n"),
        (
            "import dagger.hilt.android.lifecycle.HiltViewModel;\n",
            "import dagger.hilt.android.lifecycle.HiltViewModel;\nimport dagger.hilt.android.qualifiers.ApplicationContext;\n",
        ),
        (
            "import org.codirex.asm.core.concurrency.UiStateHolder;\n",
            "import org.codirex.asm.core.concurrency.UiStateHolder;\nimport org.codirex.asm.core.preferences.AsmSettings;\n",
        ),
        ("  private EditorTabs queuedTabs;\n", "  private EditorTabs queuedTabs;\n\n  /** Whether the tabs of the last session are opened again with the project. */\n  private final boolean reopenTabs;\n"),
        (
            "      SavedStateHandle arguments) {\n    super(factory);\n",
            "      SavedStateHandle arguments,\n      @ApplicationContext Context context) {\n    super(factory);\n    this.reopenTabs = AsmSettings.flag(context, AsmSettings.EDITOR_REOPEN_TABS, true);\n",
        ),
        (
            "          if (saved == null || saved.paths().isEmpty() || !s.tabs().paths().isEmpty()) {\n",
            "          if (!reopenTabs\n              || saved == null\n              || saved.paths().isEmpty()\n              || !s.tabs().paths().isEmpty()) {\n",
        ),
    ],
)
