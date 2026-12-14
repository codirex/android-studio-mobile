package org.codirex.asm.feature.settings;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.codirex.asm.core.preferences.AsmSettings;
import org.junit.Test;

/** The keys of {@link AsmSettings} are repeated in the XML of the pages; this keeps both in step. */
public final class SettingsKeysTest {

  private static String allPages() throws IOException {
    File xml = new File("src/main/res/xml");
    StringBuilder text = new StringBuilder();
    File[] files = xml.listFiles();
    assertTrue("the preference pages are missing: " + xml.getAbsolutePath(), files != null && files.length > 0);
    for (File file : files) {
      text.append(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
    }
    return text.toString();
  }

  @Test
  public void everySettingIsOnAPage() throws IOException {
    String pages = allPages();
    String[] keys = {
      AsmSettings.THEME,
      AsmSettings.LANGUAGE,
      AsmSettings.EDITOR_TEXT_SIZE,
      AsmSettings.EDITOR_TAB_WIDTH,
      AsmSettings.EDITOR_WORD_WRAP,
      AsmSettings.EDITOR_LINE_NUMBERS,
      AsmSettings.EDITOR_LINE_SPACING,
      AsmSettings.EDITOR_LIGATURES,
      AsmSettings.EDITOR_PIN_LINE_NUMBERS,
      AsmSettings.EDITOR_BLOCK_LINES,
      AsmSettings.EDITOR_HIGHLIGHT_BRACKETS,
      AsmSettings.EDITOR_STICKY_SCROLL,
      AsmSettings.EDITOR_PINCH_ZOOM,
      AsmSettings.EDITOR_AUTO_INDENT,
      AsmSettings.EDITOR_AUTO_PAIR,
      AsmSettings.EDITOR_FAST_DELETE,
      AsmSettings.EDITOR_FONT,
      AsmSettings.EDITOR_WHITESPACE,
      AsmSettings.EDITOR_RULER,
      AsmSettings.EDITOR_MINIMAP,
      AsmSettings.EDITOR_OVERSCROLL,
      AsmSettings.EDITOR_QUICK_KEYS,
      AsmSettings.BUILD_SYNC_AFTER_EDIT,
      AsmSettings.BUILD_PROJECT_TOOLCHAINS,
      AsmSettings.EDITOR_COMPLETION,
      AsmSettings.EDITOR_ENTER_ACCEPTS,
      AsmSettings.EDITOR_FORMAT_PASTE,
      AsmSettings.EDITOR_AUTOSAVE_DELAY,
      AsmSettings.EDITOR_REOPEN_TABS,
      AsmSettings.FORMAT_ON_SAVE,
      AsmSettings.FORMAT_FINAL_NEWLINE,
      AsmSettings.FORMAT_TRIM_TRAILING,
      AsmSettings.FORMAT_JAVA_ENGINE,
      AsmSettings.FORMAT_JAVA_STYLE,
      AsmSettings.FORMAT_JAVA_IMPORTS,
      AsmSettings.FORMAT_KOTLIN_ENGINE,
      AsmSettings.FORMAT_KOTLIN_STYLE,
      AsmSettings.FORMAT_KOTLIN_IMPORTS,
      AsmSettings.FORMAT_XML_INDENT,
      AsmSettings.FORMAT_XML_WIDTH,
      AsmSettings.FORMAT_XML_ATTRIBUTES,
      AsmSettings.FORMAT_XML_ANDROID_ORDER,
      AsmSettings.FORMAT_XML_SPACE_CLOSE,
      AsmSettings.FORMAT_XML_KEEP_BLANK,
      AsmSettings.BUILD_JDK,
      AsmSettings.BUILD_GRADLE_DAEMON,
      AsmSettings.BUILD_GRADLE_PARALLEL,
      AsmSettings.BUILD_GRADLE_OFFLINE,
      AsmSettings.BUILD_GRADLE_HEAP,
      AsmSettings.NATIVE_C_STD,
      AsmSettings.NATIVE_CPP_STD,
      AsmSettings.NATIVE_CLANGD,
      AsmSettings.NATIVE_CLANG_TIDY,
      AsmSettings.NATIVE_CLANG_FORMAT,
      AsmSettings.NATIVE_CMAKE_TYPE,
      AsmSettings.NATIVE_ABIS,
      AsmSettings.NATIVE_EXCEPTIONS,
      AsmSettings.NATIVE_BACKGROUND_INDEX,
      AsmSettings.NATIVE_HEADER_INSERTION,
      AsmSettings.BUILD_SYNC_ON_OPEN,
      AsmSettings.PROJECTS_EXPORT_BUILD
    };
    for (String key : keys) {
      assertTrue(key + " is not in any page", pages.contains("app:key=\"" + key + "\""));
    }
  }

  @Test
  public void everyHomeEntryOpensAPage() throws IOException {
    String home = allPages();
    for (String key : new String[] {"home_appearance", "home_editor", "home_terminal", "home_build", "home_formatters", "home_native", "home_projects", "home_about"}) {
      assertTrue(key, home.contains("app:key=\"" + key + "\""));
    }
  }
}
