package org.codirex.asm.domain.filetree;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FileKindsTest {

  @Test
  public void namesDecideForNonSources() {
    assertEquals(FileKind.XML, FileKinds.byName("activity_main.xml"));
    assertEquals(FileKind.GRADLE, FileKinds.byName("build.gradle"));
    assertEquals(FileKind.GRADLE_KTS, FileKinds.byName("build.gradle.kts"));
    assertEquals(FileKind.GRADLE_KTS, FileKinds.byName("settings.gradle.kts"));
    assertEquals(FileKind.GENERIC, FileKinds.byName("README.md"));
    assertTrue(FileKinds.needsContent("Main.java"));
    assertFalse(FileKinds.needsContent("a.xml"));
  }

  @Test
  public void javaDeclarations() {
    assertEquals(FileKind.JAVA_CLASS, FileKinds.byContent("Main.java", "package a;\n\npublic class Main extends B {}"));
    assertEquals(FileKind.JAVA_INTERFACE, FileKinds.byContent("Api.java", "package a;\npublic interface Api {}"));
    assertEquals(FileKind.JAVA_ENUM, FileKinds.byContent("Mode.java", "enum Mode { A }"));
    assertEquals(FileKind.JAVA_ANNOTATION, FileKinds.byContent("Tag.java", "public @interface Tag {}"));
    assertEquals(FileKind.JAVA_RECORD, FileKinds.byContent("P.java", "public record P(int x) {}"));
  }

  @Test
  public void commentsAndOtherClassesDoNotCount() {
    String head = "/**\n * This class Api is nice.\n */\npublic final class Api {}";
    assertEquals(FileKind.JAVA_CLASS, FileKinds.byContent("Api.java", head));
    assertEquals(FileKind.JAVA_CLASS, FileKinds.byContent("Other.java", "interface Api {}"));
  }

  @Test
  public void kotlinDeclarations() {
    assertEquals(FileKind.KOTLIN_CLASS, FileKinds.byContent("A.kt", "data class A(val x: Int)"));
    assertEquals(FileKind.KOTLIN_INTERFACE, FileKinds.byContent("A.kt", "fun interface A { fun f() }"));
    assertEquals(FileKind.KOTLIN_OBJECT, FileKinds.byContent("A.kt", "object A"));
    assertEquals(FileKind.KOTLIN_ENUM, FileKinds.byContent("A.kt", "enum class A { X }"));
    assertEquals(FileKind.KOTLIN_FILE, FileKinds.byContent("Utils.kt", "fun helper() {}"));
  }
}
