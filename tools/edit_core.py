import re
p='core/preferences/src/main/java/org/codirex/asm/core/preferences/AsmSettings.java'
t=open(p).read()
keys=''
for k,v in [('EDITOR_LINE_SPACING','editor_line_spacing'),('EDITOR_LIGATURES','editor_ligatures'),('EDITOR_PIN_LINE_NUMBERS','editor_pin_line_numbers'),('EDITOR_BLOCK_LINES','editor_block_lines'),('EDITOR_HIGHLIGHT_BRACKETS','editor_highlight_brackets'),('EDITOR_STICKY_SCROLL','editor_sticky_scroll'),('EDITOR_PINCH_ZOOM','editor_pinch_zoom'),('EDITOR_AUTO_INDENT','editor_auto_indent'),('EDITOR_AUTO_PAIR','editor_auto_pair'),('EDITOR_FAST_DELETE','editor_fast_delete'),('FORMAT_ON_SAVE','format_on_save'),('FORMAT_FINAL_NEWLINE','format_final_newline'),('FORMAT_TRIM_TRAILING','format_trim_trailing'),('FORMAT_JAVA_ENGINE','format_java_engine'),('FORMAT_JAVA_STYLE','format_java_style'),('FORMAT_JAVA_IMPORTS','format_java_imports'),('FORMAT_KOTLIN_ENGINE','format_kotlin_engine'),('FORMAT_KOTLIN_STYLE','format_kotlin_style'),('FORMAT_KOTLIN_IMPORTS','format_kotlin_imports'),('FORMAT_XML_INDENT','format_xml_indent'),('FORMAT_XML_WIDTH','format_xml_width'),('FORMAT_XML_ATTRIBUTES','format_xml_attributes'),('FORMAT_XML_ANDROID_ORDER','format_xml_android_order'),('FORMAT_XML_SPACE_CLOSE','format_xml_space_close'),('FORMAT_XML_KEEP_BLANK','format_xml_keep_blank'),('BUILD_JDK','build_jdk'),('BUILD_GRADLE_DAEMON','build_gradle_daemon'),('BUILD_GRADLE_PARALLEL','build_gradle_parallel'),('BUILD_GRADLE_OFFLINE','build_gradle_offline'),('BUILD_GRADLE_HEAP','build_gradle_heap'),('NATIVE_C_STD','native_c_std'),('NATIVE_CPP_STD','native_cpp_std'),('NATIVE_CLANGD','native_clangd'),('NATIVE_CLANG_TIDY','native_clang_tidy'),('NATIVE_CLANG_FORMAT','native_clang_format'),('NATIVE_CMAKE_TYPE','native_cmake_type'),('NATIVE_ABIS','native_abis')]:
    keys+='  public static final String %s = "%s";\n' % (k,v)
t=t.replace('  public static final String BUILD_SYNC_ON_OPEN',keys+'  public static final String BUILD_SYNC_ON_OPEN',1)
getters='''
  /** Line height as a multiple of the text size: 1.0, 1.2, 1.4 or 1.6. */
  public static float editorLineSpacing(Context context) {
    return lineSpacing(preferences(context).getString(EDITOR_LINE_SPACING, null));
  }

  public static boolean flag(Context context, String key, boolean fallback) {
    return preferences(context).getBoolean(key, fallback);
  }

  /** The stored choice of a list setting if it is one of {@code allowed}, otherwise {@code fallback}. */
  public static String choice(Context context, String key, String fallback, String... allowed) {
    return pick(preferences(context).getString(key, null), fallback, allowed);
  }

  /** The Java formatter: {@code google-java-format} or {@code eclipse}. */
  public static String javaFormatter(Context context) {
    return choice(context, FORMAT_JAVA_ENGINE, "google-java-format", "google-java-format", "eclipse");
  }

  /** The Kotlin formatter: {@code ktfmt} or {@code ktlint}. */
  public static String kotlinFormatter(Context context) {
    return choice(context, FORMAT_KOTLIN_ENGINE, "ktfmt", "ktfmt", "ktlint");
  }

  /** The JDK the build runs on: 21 or 17. */
  public static int buildJdk(Context context) {
    return "17".equals(preferences(context).getString(BUILD_JDK, null)) ? 17 : 21;
  }

  /** The Gradle daemon heap in megabytes: 512, 1024, 2048 or 3072. */
  public static int gradleHeapMb(Context context) {
    return heapMb(preferences(context).getString(BUILD_GRADLE_HEAP, null));
  }

  /** Parses a line spacing; anything but the offered values is 1.0. */
  static float lineSpacing(String stored) {
    if ("1.2".equals(stored)) {
      return 1.2f;
    }
    if ("1.4".equals(stored)) {
      return 1.4f;
    }
    if ("1.6".equals(stored)) {
      return 1.6f;
    }
    return 1.0f;
  }

  static int heapMb(String stored) {
    if ("512".equals(stored)) {
      return 512;
    }
    if ("2048".equals(stored)) {
      return 2048;
    }
    if ("3072".equals(stored)) {
      return 3072;
    }
    return 1024;
  }

  static String pick(String stored, String fallback, String... allowed) {
    for (String value : allowed) {
      if (value.equals(stored)) {
        return value;
      }
    }
    return fallback;
  }
'''
assert '\n  /** Whether opening a project syncs' in t
t=t.replace('\n  /** Whether opening a project syncs',getters+'\n  /** Whether opening a project syncs',1)
open(p,'w').write(t)

p='feature/editor/src/main/java/org/codirex/asm/feature/editor/EditorFragment.java'
t=open(p).read()
old='''    binding.editor.setLineNumberEnabled(AsmSettings.editorLineNumbers(context));
  }'''
assert old in t
t=t.replace(old,'''    binding.editor.setLineNumberEnabled(AsmSettings.editorLineNumbers(context));
    binding.editor.setLineSpacing(0f, AsmSettings.editorLineSpacing(context));
    binding.editor.setLigatureEnabled(AsmSettings.flag(context, AsmSettings.EDITOR_LIGATURES, false));
    binding.editor.setPinLineNumber(AsmSettings.flag(context, AsmSettings.EDITOR_PIN_LINE_NUMBERS, false));
    binding.editor.setBlockLineEnabled(AsmSettings.flag(context, AsmSettings.EDITOR_BLOCK_LINES, true));
    binding.editor.setHighlightBracketPair(AsmSettings.flag(context, AsmSettings.EDITOR_HIGHLIGHT_BRACKETS, true));
    binding.editor.setScalable(AsmSettings.flag(context, AsmSettings.EDITOR_PINCH_ZOOM, true));
    binding.editor.getProps().stickyScroll = AsmSettings.flag(context, AsmSettings.EDITOR_STICKY_SCROLL, false);
    binding.editor.getProps().autoIndent = AsmSettings.flag(context, AsmSettings.EDITOR_AUTO_INDENT, true);
    binding.editor.getProps().symbolPairAutoCompletion = AsmSettings.flag(context, AsmSettings.EDITOR_AUTO_PAIR, true);
    binding.editor.getProps().deleteEmptyLineFast = AsmSettings.flag(context, AsmSettings.EDITOR_FAST_DELETE, true);
  }''',1)
open(p,'w').write(t)

p='core/preferences/src/test/java/org/codirex/asm/core/preferences/AsmSettingsTest.java'
t=open(p).read().rstrip()
t=t[:-1]+'''
  @Test
  public void lineSpacingOffersFourValues() {
    assertEquals(1.2f, AsmSettings.lineSpacing("1.2"), 0f);
    assertEquals(1.6f, AsmSettings.lineSpacing("1.6"), 0f);
    assertEquals(1.0f, AsmSettings.lineSpacing("9"), 0f);
    assertEquals(1.0f, AsmSettings.lineSpacing(null), 0f);
  }

  @Test
  public void gradleHeapDefaultsToOneGigabyte() {
    assertEquals(512, AsmSettings.heapMb("512"));
    assertEquals(3072, AsmSettings.heapMb("3072"));
    assertEquals(1024, AsmSettings.heapMb("abc"));
    assertEquals(1024, AsmSettings.heapMb(null));
  }

  @Test
  public void aChoiceOutsideTheOfferedOnesFallsBack() {
    assertEquals("ktlint", AsmSettings.pick("ktlint", "ktfmt", "ktfmt", "ktlint"));
    assertEquals("ktfmt", AsmSettings.pick("spotless", "ktfmt", "ktfmt", "ktlint"));
    assertEquals("ktfmt", AsmSettings.pick(null, "ktfmt", "ktfmt", "ktlint"));
  }
}
'''
open(p,'w').write(t)

p='feature/settings/src/test/java/org/codirex/asm/feature/settings/SettingsKeysTest.java'
t=open(p).read()
src=open('core/preferences/src/main/java/org/codirex/asm/core/preferences/AsmSettings.java').read()
names=[n for n,v in re.findall(r'public static final String ([A-Z_]+) = "([a-z_]+)";',src) if n!='ONBOARDING_DONE' and not n.startswith(('THEME_','LANGUAGE_SYSTEM'))]
body=',\n      '.join('AsmSettings.'+n for n in names)
t=re.sub(r'String\[\] keys = \{.*?\};',lambda m:'String[] keys = {\n      '+body+'\n    };',t,flags=re.S)
t=t.replace('"home_terminal", "home_build"','"home_terminal", "home_build", "home_formatters", "home_native"')
open(p,'w').write(t)
