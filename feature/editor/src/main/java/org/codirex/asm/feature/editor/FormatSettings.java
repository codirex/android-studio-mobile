package org.codirex.asm.feature.editor;

import android.content.Context;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;
import org.codirex.asm.core.preferences.AsmSettings;

/**
 * What the formatter settings mean for each language server (ADR-0047). Java is formatted by jdt.ls
 * with a profile written from the chosen style, Kotlin by ktfmt inside kotlin-ls, XML by lemminx.
 * The settings are sent to the server just before it formats, so a change applies at once.
 */
final class FormatSettings {

  static final String JAVA_PROFILE = "ASM";

  private FormatSettings() {}

  static int javaIndent(String style) {
    return "aosp".equals(style) ? 4 : 2;
  }

  /** The Eclipse formatter profile for a style: indentation by spaces and a 100 column limit. */
  static String javaProfile(String style) {
    int indent = javaIndent(style);
    StringBuilder xml = new StringBuilder();
    xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>\n");
    xml.append("<profiles version=\"21\">\n");
    xml.append("<profile kind=\"CodeFormatterProfile\" name=\"").append(JAVA_PROFILE);
    xml.append("\" version=\"21\">\n");
    setting(xml, "tabulation.char", "space");
    setting(xml, "tabulation.size", String.valueOf(indent));
    setting(xml, "indentation.size", String.valueOf(indent));
    // The continuation is counted in indentation units: two of them are 4 or 8 spaces.
    setting(xml, "continuation_indentation", "2");
    setting(xml, "continuation_indentation_for_array_initializer", "2");
    setting(xml, "lineSplit", "100");
    setting(xml, "comment.line_length", "100");
    xml.append("</profile>\n</profiles>\n");
    return xml.toString();
  }

  private static void setting(StringBuilder xml, String id, String value) {
    xml.append("<setting id=\"org.eclipse.jdt.core.formatter.")
        .append(id)
        .append("\" value=\"")
        .append(value)
        .append("\"/>\n");
  }

  static Map<String, Object> javaSettings(String profileUri) {
    Map<String, Object> format = new LinkedHashMap<>();
    format.put("settings", map("url", profileUri, "profile", JAVA_PROFILE));
    return map("java", map("format", format));
  }

  /** ktfmt's own style names: Kotlin lang is the 4 space one (ktfmt calls it dropbox). */
  static String kotlinStyle(String style) {
    if ("meta".equals(style)) {
      return "facebook";
    }
    return "google".equals(style) ? "google" : "dropbox";
  }

  static int kotlinIndent(String style) {
    return "kotlinlang".equals(style) || style == null ? 4 : 2;
  }

  static int kotlinContinuation(String style) {
    return "google".equals(style) ? 2 : 4;
  }

  static Map<String, Object> kotlinSettings(String style, boolean removeUnusedImports) {
    Map<String, Object> ktfmt = new LinkedHashMap<>();
    ktfmt.put("style", kotlinStyle(style));
    ktfmt.put("indent", (long) kotlinIndent(style));
    ktfmt.put("maxWidth", 100L);
    ktfmt.put("continuationIndent", (long) kotlinContinuation(style));
    ktfmt.put("removeUnusedImports", removeUnusedImports);
    Map<String, Object> formatting = new LinkedHashMap<>();
    formatting.put("formatter", "ktfmt");
    formatting.put("ktfmt", ktfmt);
    return map("kotlin", map("formatting", formatting));
  }

  /**
   * One attribute per line, or the attributes left on the lines they are on; a blank line between
   * tags is kept or cut.
   */
  static Map<String, Object> xmlSettings(
      int width, String attributes, boolean spaceBeforeClose, boolean keepBlankLines) {
    Map<String, Object> format = new LinkedHashMap<>();
    format.put("splitAttributes", "one_per_line".equals(attributes));
    format.put("spaceBeforeEmptyCloseTag", spaceBeforeClose);
    format.put("preservedNewlines", keepBlankLines ? 2L : 1L);
    format.put("maxLineWidth", (long) width);
    return map("xml", map("format", format));
  }

  private static Map<String, Object> map(String key, Object value) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put(key, value);
    return result;
  }

  private static Map<String, Object> map(String k1, Object v1, String k2, Object v2) {
    Map<String, Object> result = new LinkedHashMap<>();
    result.put(k1, v1);
    result.put(k2, v2);
    return result;
  }

  /** The indentation the language's formatter is asked for. */
  static int tabSize(Context context, String language) {
    if ("java".equals(language)) {
      return javaIndent(AsmSettings.choice(context, AsmSettings.FORMAT_JAVA_STYLE, "google", "google", "aosp"));
    }
    if ("kotlin".equals(language)) {
      return kotlinIndent(kotlinStyleOf(context));
    }
    if ("xml".equals(language)) {
      return Integer.parseInt(AsmSettings.choice(context, AsmSettings.FORMAT_XML_INDENT, "4", "2", "4", "8"));
    }
    return AsmSettings.editorTabWidth(context);
  }

  private static String kotlinStyleOf(Context context) {
    return AsmSettings.choice(context, AsmSettings.FORMAT_KOTLIN_STYLE, "kotlinlang", "kotlinlang", "google", "meta");
  }

  /** Sends the settings of {@code language} to its server; the Java profile is written first. */
  static void send(Context context, String language, JavaLanguageServer server) {
    Map<String, Object> settings = null;
    if ("java".equals(language)) {
      String style = AsmSettings.choice(context, AsmSettings.FORMAT_JAVA_STYLE, "google", "google", "aosp");
      File file = new File(new File(context.getFilesDir(), "formatter"), "java-" + style + ".xml");
      try {
        File folder = file.getParentFile();
        if (folder != null && !folder.isDirectory() && !folder.mkdirs()) {
          return;
        }
        Files.write(file.toPath(), javaProfile(style).getBytes(StandardCharsets.UTF_8));
      } catch (IOException e) {
        return;
      }
      settings = javaSettings(file.toURI().toString());
    } else if ("kotlin".equals(language)) {
      settings =
          kotlinSettings(
              kotlinStyleOf(context),
              AsmSettings.flag(context, AsmSettings.FORMAT_KOTLIN_IMPORTS, true));
    } else if ("xml".equals(language)) {
      settings =
          xmlSettings(
              Integer.parseInt(AsmSettings.choice(context, AsmSettings.FORMAT_XML_WIDTH, "120", "100", "120", "140")),
              AsmSettings.choice(context, AsmSettings.FORMAT_XML_ATTRIBUTES, "wrap", "wrap", "one_per_line", "keep"),
              AsmSettings.flag(context, AsmSettings.FORMAT_XML_SPACE_CLOSE, true),
              AsmSettings.flag(context, AsmSettings.FORMAT_XML_KEEP_BLANK, true));
    }
    if (settings != null) {
      server.configure(settings);
    }
  }
}
