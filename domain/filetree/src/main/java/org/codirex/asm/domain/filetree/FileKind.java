package org.codirex.asm.domain.filetree;

/** What a file of a project is, for the icon of the file tree. */
public enum FileKind {
  GENERIC,
  JAVA_CLASS,
  JAVA_INTERFACE,
  JAVA_ENUM,
  JAVA_ANNOTATION,
  JAVA_RECORD,
  KOTLIN_FILE,
  KOTLIN_CLASS,
  KOTLIN_INTERFACE,
  KOTLIN_OBJECT,
  KOTLIN_ENUM,
  XML,
  GRADLE,
  GRADLE_KTS
}
