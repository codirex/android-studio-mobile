package org.codirex.asm.domain.filetree;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Tells what a file is from its name and, for Java and Kotlin sources, from its first lines. */
public final class FileKinds {

  private FileKinds() {}

  /** Whether the kind of a file with this name depends on what is written in it. */
  public static boolean needsContent(String name) {
    return name.endsWith(".java") || name.endsWith(".kt");
  }

  /** The kind by name alone; a source file is the plain class (Java) or file (Kotlin) kind. */
  public static FileKind byName(String name) {
    if (name.endsWith(".java")) {
      return FileKind.JAVA_CLASS;
    }
    if (name.endsWith(".kt")) {
      return FileKind.KOTLIN_FILE;
    }
    if (name.endsWith(".xml")) {
      return FileKind.XML;
    }
    if (name.endsWith(".gradle.kts")) {
      return FileKind.GRADLE_KTS;
    }
    if (name.endsWith(".gradle")) {
      return FileKind.GRADLE;
    }
    return FileKind.GENERIC;
  }

  /** The kind of a source file after reading its start; other files are told by name. */
  public static FileKind byContent(String name, String head) {
    FileKind byName = byName(name);
    if (byName != FileKind.JAVA_CLASS && byName != FileKind.KOTLIN_FILE) {
      return byName;
    }
    String base = name.substring(0, name.lastIndexOf('.'));
    String q = Pattern.quote(base);
    if (byName == FileKind.JAVA_CLASS) {
      Matcher m =
          Pattern.compile("(?m)^[^\\n/*\"]*?(@interface|interface|enum|record|class)\\s+" + q + "\\b")
              .matcher(head);
      if (m.find()) {
        switch (m.group(1)) {
          case "@interface":
            return FileKind.JAVA_ANNOTATION;
          case "interface":
            return FileKind.JAVA_INTERFACE;
          case "enum":
            return FileKind.JAVA_ENUM;
          case "record":
            return FileKind.JAVA_RECORD;
          default:
            return FileKind.JAVA_CLASS;
        }
      }
      return FileKind.JAVA_CLASS;
    }
    Matcher m =
        Pattern.compile("(?m)^[^\\n/*\"]*?(enum\\s+class|annotation\\s+class|interface|object|class)\\s+" + q + "\\b")
            .matcher(head);
    if (m.find()) {
      String word = m.group(1);
      if (word.startsWith("enum")) {
        return FileKind.KOTLIN_ENUM;
      }
      if (word.equals("interface")) {
        return FileKind.KOTLIN_INTERFACE;
      }
      if (word.equals("object")) {
        return FileKind.KOTLIN_OBJECT;
      }
      return FileKind.KOTLIN_CLASS;
    }
    return FileKind.KOTLIN_FILE;
  }
}
