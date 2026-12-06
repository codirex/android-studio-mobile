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
    for (String key : new String[] {"home_appearance", "home_editor", "home_terminal", "home_build", "home_projects", "home_about"}) {
      assertTrue(key, home.contains("app:key=\"" + key + "\""));
    }
  }
}
