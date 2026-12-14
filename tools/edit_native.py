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
            '  public static final String NATIVE_ABIS = "native_abis";\n',
            t('''
  public static final String NATIVE_ABIS = "native_abis";
  public static final String NATIVE_EXCEPTIONS = "native_exceptions";
  public static final String NATIVE_BACKGROUND_INDEX = "native_background_index";
  public static final String NATIVE_HEADER_INSERTION = "native_header_insertion";
'''),
        )
    ],
)
edit(
    "feature/settings/src/test/java/org/codirex/asm/feature/settings/SettingsKeysTest.java",
    [
        (
            "      AsmSettings.NATIVE_ABIS,\n",
            t('''
      AsmSettings.NATIVE_ABIS,
      AsmSettings.NATIVE_EXCEPTIONS,
      AsmSettings.NATIVE_BACKGROUND_INDEX,
      AsmSettings.NATIVE_HEADER_INSERTION,
'''),
        )
    ],
)
edit(
    "domain/lsp/src/main/java/org/codirex/asm/domain/lsp/ClangdConfig.java",
    [
        (
            "  private boolean tidy;\n",
            t('''
  private boolean tidy;
  private boolean backgroundIndex = true;
  private boolean headerInsertion = true;
  private boolean exceptionsAndRtti = true;
'''),
        ),
        (
            "  public ClangdConfig include(String folder) {\n",
            t('''
  /** Whether clangd indexes the whole project in the background, not only the open files. */
  public ClangdConfig backgroundIndex(boolean on) {
    this.backgroundIndex = on;
    return this;
  }

  /** Whether a completion that needs a header adds its #include. */
  public ClangdConfig headerInsertion(boolean on) {
    this.headerInsertion = on;
    return this;
  }

  /** Off: C++ files are analysed with -fno-exceptions and -fno-rtti. */
  public ClangdConfig exceptionsAndRtti(boolean on) {
    this.exceptionsAndRtti = on;
    return this;
  }

  public ClangdConfig include(String folder) {
'''),
        ),
        (
            '    out.append("Diagnostics:\\n  ClangTidy:\\n");\n',
            t('''
    out.append("Index:\\n  Background: ").append(backgroundIndex ? "Build" : "Skip").append('\\n');
    out.append("Completion:\\n  HeaderInsertion: ")
        .append(headerInsertion ? "IWYU" : "Never")
        .append('\\n');
    out.append("Diagnostics:\\n  ClangTidy:\\n");
'''),
        ),
        (
            "    return out.toString();\n  }\n\n  /** A string that may hold anything",
            t('''
    if (!exceptionsAndRtti) {
      out.append("---\\nIf:\\n  PathMatch: ")
          .append(quote(regex(project) + "/.*\\\\.(h|cc|cpp|cxx|hpp|hh|hxx)"))
          .append("\\nCompileFlags:\\n  Add: ")
          .append(list(Arrays.asList("-fno-exceptions", "-fno-rtti")))
          .append('\\n');
    }
    return out.toString();
  }

  /** A string that may hold anything'''),
        ),
    ],
)

J = "feature/editor/src/main/java/org/codirex/asm/feature/editor/"
c_old = 'AsmSettings.choice(context, AsmSettings.NATIVE_C_STD, "c17", "c11", "c17", "gnu17");'
c_new = 'AsmSettings.choice(context, AsmSettings.NATIVE_C_STD, "c17", "c11", "c17", "gnu17", "c23");'
edit(
    J + "ClangdSupport.java",
    [
        (c_old, c_new),
        (
            "            .tidy(AsmSettings.flag(context, AsmSettings.NATIVE_CLANG_TIDY, false))\n",
            t('''
            .tidy(AsmSettings.flag(context, AsmSettings.NATIVE_CLANG_TIDY, false))
            .backgroundIndex(AsmSettings.flag(context, AsmSettings.NATIVE_BACKGROUND_INDEX, true))
            .headerInsertion(AsmSettings.flag(context, AsmSettings.NATIVE_HEADER_INSERTION, true))
            .exceptionsAndRtti(AsmSettings.flag(context, AsmSettings.NATIVE_EXCEPTIONS, true))
'''),
        ),
    ],
)
edit(J + "NativeAnalyzer.java", [(c_old, c_new)])
edit(
    J + "EditorFragment.java",
    [
        (
            "    final int tabSize = FormatSettings.tabSize(context, language);\n",
            t('''
    if ("cpp".equals(language) && !AsmSettings.flag(context, AsmSettings.NATIVE_CLANG_FORMAT, true)) {
      if (!quiet) {
        say(R.string.editor_clang_format_off);
      }
      return;
    }
    final int tabSize = FormatSettings.tabSize(context, language);
'''),
        )
    ],
)
edit(
    "feature/settings/src/main/res/values/arrays.xml",
    [
        ("        <item>GNU17</item>\n", "        <item>GNU17</item>\n        <item>C23</item>\n"),
        ("        <item>gnu17</item>\n", "        <item>gnu17</item>\n        <item>c23</item>\n"),
    ],
)


def switch(key, default, title, summary):
    return (
        "        <SwitchPreferenceCompat\n"
        '            app:defaultValue="%s"\n'
        '            app:iconSpaceReserved="false"\n'
        '            app:key="%s"\n'
        '            app:summary="@string/%s"\n'
        '            app:title="@string/%s" />\n' % (default, key, summary, title)
    )


edit(
    "feature/settings/src/main/res/xml/prefs_native.xml",
    [
        (
            t('''
            app:title="@string/settings_native_cpp_std"
            app:useSimpleSummaryProvider="true" />
'''),
            t('''
            app:title="@string/settings_native_cpp_std"
            app:useSimpleSummaryProvider="true" />
''')
            + switch("native_exceptions", "true", "settings_native_exceptions", "settings_native_exceptions_summary"),
        ),
        (
            '            app:title="@string/settings_native_clangd" />\n',
            '            app:title="@string/settings_native_clangd" />\n'
            + switch("native_background_index", "true", "settings_native_background_index", "settings_native_background_index_summary")
            + switch("native_header_insertion", "true", "settings_native_header_insertion", "settings_native_header_insertion_summary"),
        ),
    ],
)
