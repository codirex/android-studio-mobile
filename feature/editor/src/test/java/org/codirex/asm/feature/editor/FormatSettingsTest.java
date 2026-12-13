package org.codirex.asm.feature.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import org.junit.Test;

public final class FormatSettingsTest {

  @SuppressWarnings("unchecked")
  private static Map<String, Object> at(Map<String, Object> map, String... path) {
    Map<String, Object> current = map;
    for (String key : path) {
      current = (Map<String, Object>) current.get(key);
    }
    return current;
  }

  @Test
  public void javaStylesDifferInIndentation() {
    assertEquals(2, FormatSettings.javaIndent("google"));
    assertEquals(4, FormatSettings.javaIndent("aosp"));
    assertTrue(FormatSettings.javaProfile("aosp").contains("tabulation.size\" value=\"4\""));
    assertTrue(FormatSettings.javaProfile("google").contains("indentation.size\" value=\"2\""));
    assertTrue(FormatSettings.javaProfile("google").contains("lineSplit\" value=\"100\""));
    assertTrue(FormatSettings.javaProfile("google").contains("tabulation.char\" value=\"space\""));
  }

  @Test
  public void javaSettingsPointAtTheProfile() {
    Map<String, Object> settings = at(FormatSettings.javaSettings("file:///x.xml"), "java", "format", "settings");
    assertEquals("file:///x.xml", settings.get("url"));
    assertEquals(FormatSettings.JAVA_PROFILE, settings.get("profile"));
  }

  @Test
  public void kotlinStylesMapToKtfmt() {
    assertEquals("dropbox", FormatSettings.kotlinStyle("kotlinlang"));
    assertEquals("google", FormatSettings.kotlinStyle("google"));
    assertEquals("facebook", FormatSettings.kotlinStyle("meta"));
    assertEquals(4, FormatSettings.kotlinIndent("kotlinlang"));
    assertEquals(2, FormatSettings.kotlinIndent("meta"));
    assertEquals(2, FormatSettings.kotlinContinuation("google"));
    assertEquals(4, FormatSettings.kotlinContinuation("meta"));
  }

  @Test
  public void kotlinSettingsCarryTheImportsChoice() {
    Map<String, Object> ktfmt = at(FormatSettings.kotlinSettings("google", false), "kotlin", "formatting", "ktfmt");
    assertEquals("google", ktfmt.get("style"));
    assertEquals(false, ktfmt.get("removeUnusedImports"));
    assertEquals(2L, ktfmt.get("indent"));
    assertEquals(100L, ktfmt.get("maxWidth"));
  }

  @Test
  public void xmlSettingsFollowTheChoices() {
    Map<String, Object> one = at(FormatSettings.xmlSettings(140, "one_per_line", false, false), "xml", "format");
    assertEquals(true, one.get("splitAttributes"));
    assertEquals(false, one.get("spaceBeforeEmptyCloseTag"));
    assertEquals(1L, one.get("preservedNewlines"));
    assertEquals(140L, one.get("maxLineWidth"));
    Map<String, Object> wrap = at(FormatSettings.xmlSettings(100, "wrap", true, true), "xml", "format");
    assertEquals(false, wrap.get("splitAttributes"));
    assertEquals(2L, wrap.get("preservedNewlines"));
  }
}
