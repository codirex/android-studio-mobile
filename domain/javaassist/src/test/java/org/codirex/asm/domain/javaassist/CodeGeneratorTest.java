package org.codirex.asm.domain.javaassist;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

public final class CodeGeneratorTest {

  private static final String PERSON =
      "package app;\n"
          + "\n"
          + "import java.util.List;\n"
          + "\n"
          + "public class Person {\n"
          + "  private final String name;\n"
          + "  private int age;\n"
          + "  private boolean active;\n"
          + "  static int count = 0;\n"
          + "  private List<String> tags, aliases;\n"
          + "  private int[] scores = {1, 2};\n"
          + "\n"
          + "  public Person(String name) {\n"
          + "    this.name = name;\n"
          + "  }\n"
          + "}\n";

  private static ClassOutline outline(String text, int line) {
    ClassOutline o = ClassOutline.at(text, line, 2);
    assertNotNull(o);
    return o;
  }

  /** Applies insertions the way the editor does: last position first. */
  private static String apply(String text, List<CodeGenerator.Insert> inserts) {
    List<CodeGenerator.Insert> sorted = new ArrayList<>(inserts);
    Collections.sort(
        sorted,
        (a, b) -> a.line() != b.line() ? b.line() - a.line() : b.column() - a.column());
    String[] lines = text.split("\n", -1);
    StringBuilder out = new StringBuilder(text);
    for (CodeGenerator.Insert i : sorted) {
      int offset = 0;
      for (int l = 0; l < i.line(); l++) {
        offset += lines[l].length() + 1;
      }
      out.insert(Math.min(offset + i.column(), out.length()), i.text());
    }
    return out.toString();
  }

  @Test
  public void theOutlineReadsFieldsAndMethods() {
    ClassOutline o = outline(PERSON, 6);
    assertEquals("Person", o.name());
    assertEquals("class", o.kind());
    List<String> names = new ArrayList<>();
    for (ClassOutline.Field f : o.fields()) {
      names.add(f.type() + " " + f.name());
    }
    assertEquals(
        Arrays.asList(
            "String name",
            "int age",
            "boolean active",
            "int count",
            "List<String> tags",
            "List<String> aliases",
            "int[] scores"),
        names);
    assertTrue(o.fields().get(0).isFinal());
    assertTrue(o.fields().get(3).isStatic());
    assertTrue(o.hasMethod("Person", 1));
    assertFalse(o.hasMethod("Person", 0));
  }

  @Test
  public void aPositionOutsideAClassGivesNothing() {
    assertNull(ClassOutline.at(PERSON, 2, 3));
  }

  @Test
  public void theInnermostClassIsChosen() {
    String text = "class A {\n  int a;\n  class B {\n    int b;\n    \n  }\n}\n";
    assertEquals("B", ClassOutline.at(text, 4, 4).name());
    assertEquals("A", ClassOutline.at(text, 1, 2).name());
  }

  @Test
  public void gettersAndSettersAreWrittenOnceAndFinalFieldsHaveNoSetter() {
    ClassOutline o = outline(PERSON, 6);
    String result =
        apply(
            PERSON,
            CodeGenerator.accessors(
                o, Arrays.asList("name", "age", "active"), Arrays.asList("name", "age", "active")));
    assertTrue(result.contains("  public String getName() {\n    return name;\n  }\n"));
    assertFalse(result.contains("setName"));
    assertTrue(result.contains("  public void setAge(int age) {\n    this.age = age;\n  }\n"));
    assertTrue(result.contains("public boolean isActive() {"));
    assertTrue(result.contains("public void setActive(boolean active) {"));
    // The new code sits before the closing brace, after a blank line.
    assertTrue(result.contains("  }\n\n  public String getName()"));
    assertTrue(result.endsWith("  }\n}\n"));
  }

  @Test
  public void existingAccessorsAreNotRepeated() {
    String text = "class A {\n  int x;\n  int getX() { return x; }\n}\n";
    ClassOutline o = outline(text, 1);
    assertTrue(CodeGenerator.accessors(o, Arrays.asList("x"), Collections.<String>emptyList()).isEmpty());
  }

  @Test
  public void prefixesOfFieldNamesAreDropped() {
    String text = "class A {\n  private String mTitle;\n  private int _size;\n}\n";
    String result =
        apply(
            text,
            CodeGenerator.accessors(
                outline(text, 1), Arrays.asList("mTitle", "_size"), Collections.<String>emptyList()));
    assertTrue(result.contains("getTitle()"));
    assertTrue(result.contains("getSize()"));
  }

  @Test
  public void aConstructorTakesTheChosenFields() {
    String text = "public class A {\n  private final int id;\n  private String label;\n}\n";
    String result =
        apply(text, CodeGenerator.constructor(outline(text, 1), Arrays.asList("id", "label")));
    assertTrue(
        result.contains(
            "  public A(int id, String label) {\n    this.id = id;\n    this.label = label;\n  }\n"));
  }

  @Test
  public void aConstructorOfTheSameSizeIsNotWrittenTwice() {
    ClassOutline o = outline(PERSON, 6);
    assertTrue(CodeGenerator.constructor(o, Arrays.asList("name")).isEmpty());
    assertFalse(CodeGenerator.constructor(o, Arrays.asList("name", "age")).isEmpty());
  }

  @Test
  public void constructorFieldsLeaveOutStaticAndInitializedFinals() {
    String text = "class A {\n  static int s;\n  final int k = 1;\n  final int f;\n  int v;\n}\n";
    List<String> names = new ArrayList<>();
    for (ClassOutline.Field f : CodeGenerator.constructorFields(outline(text, 1))) {
      names.add(f.name());
    }
    assertEquals(Arrays.asList("f", "v"), names);
  }

  @Test
  public void toStringListsTheFields() {
    String text = "class P {\n  String name;\n  int age;\n  int[] xs;\n}\n";
    String result =
        apply(text, CodeGenerator.toStringMethod(outline(text, 1), Arrays.asList("name", "age", "xs")));
    assertTrue(result.contains("public String toString() {"));
    assertTrue(result.contains("return \"P{\" +"));
    assertTrue(result.contains("\"name='\" + name + '\\'' +"));
    assertTrue(result.contains("\", age=\" + age +"));
    assertTrue(result.contains("\", xs=\" + java.util.Arrays.toString(xs) +"));
    assertTrue(result.contains("'}';"));
  }

  @Test
  public void equalsAndHashCodeUseObjectsAndAddTheImport() {
    String text =
        "package p;\n\nimport java.util.List;\n\nclass P {\n  String name;\n  int age;\n  double w;\n}\n";
    List<CodeGenerator.Insert> inserts =
        CodeGenerator.equalsAndHashCode(outline(text, 5), Arrays.asList("name", "age", "w"));
    String result = apply(text, inserts);
    assertTrue(result.contains("import java.util.List;\nimport java.util.Objects;\n"));
    assertTrue(result.contains("P that = (P) o;"));
    assertTrue(result.contains("Objects.equals(name, that.name)"));
    assertTrue(result.contains("age == that.age"));
    assertTrue(result.contains("Double.compare(w, that.w) == 0"));
    assertTrue(result.contains("return Objects.hash(name, age, w);"));
  }

  @Test
  public void anImportThatIsThereIsNotAddedAgain() {
    String text = "import java.util.Objects;\n\nclass P {\n  int a;\n}\n";
    List<CodeGenerator.Insert> inserts =
        CodeGenerator.equalsAndHashCode(outline(text, 3), Arrays.asList("a"));
    assertEquals(1, inserts.size());
  }

  @Test
  public void anEmptyClassGetsItsMemberWithoutABlankLineFirst() {
    String text = "class A {\n}\n";
    String result = apply(text, CodeGenerator.constructor(ClassOutline.at(text, 0, 9), Collections.<String>emptyList()));
    assertEquals("class A {\n  public A() {\n  }\n}\n", result);
  }

  @Test
  public void aClosingBraceOnTheSameLineIsHandled() {
    String text = "class A { int a; }\n";
    String result = apply(text, CodeGenerator.accessors(ClassOutline.at(text, 0, 10), Arrays.asList("a"), Collections.<String>emptyList()));
    assertTrue(result.contains("getA()"));
    assertTrue(result.trim().endsWith("}"));
  }

  @Test
  public void tryCatchWrapsTheLines() {
    String text = "void f() {\n    int a = 1;\n\n    run(a);\n}\n";
    String out = CodeGenerator.surroundWithTryCatch(text, 1, 3, "  ");
    assertEquals(
        "    try {\n      int a = 1;\n\n      run(a);\n    } catch (Exception e) {\n      e.printStackTrace();\n    }\n",
        out);
    assertNull(CodeGenerator.surroundWithTryCatch("\n\n", 0, 1, "  "));
  }

  @Test
  public void commentsAndStringsDoNotConfuseTheOutline() {
    String text =
        "class A {\n  String s = \"}{;\";\n  // int fake;\n  /* int fake2; */\n  int real;\n  void m() { String t = \"{\"; }\n}\n";
    ClassOutline o = outline(text, 1);
    List<String> names = new ArrayList<>();
    for (ClassOutline.Field f : o.fields()) {
      names.add(f.name());
    }
    assertEquals(Arrays.asList("s", "real"), names);
    assertTrue(o.hasMethod("m", 0));
  }

  private static final ClassSource JDK =
      new ClassSource() {
        @Override
        public byte[] read(String internalName) throws java.io.IOException {
          try (java.io.InputStream in =
              ClassLoader.getSystemResourceAsStream(internalName + ".class")) {
            if (in == null) {
              return null;
            }
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) {
              out.write(buf, 0, n);
            }
            return out.toByteArray();
          }
        }
      };

  @Test
  public void everyOverridableMethodIsListedAndCanBeWritten() {
    String text = "package p;\n\nimport java.io.InputStream;\n\nclass S extends InputStream {\n  int a;\n}\n";
    ClassOutline o = ClassOutline.at(text, 5, 2);
    List<OverrideCompleter.Proposal> all = new OverrideCompleter(JDK).overridable(text, o);
    List<String> labels = new ArrayList<>();
    OverrideCompleter.Proposal read = null;
    for (OverrideCompleter.Proposal p : all) {
      labels.add(p.label());
      if (p.label().equals("read()")) {
        read = p;
      }
    }
    assertTrue(labels.contains("close()"));
    assertTrue(labels.contains("toString()"));
    assertNotNull(read);
    String result = apply(text, CodeGenerator.overrides(o, Arrays.asList(read)));
    assertTrue(result.contains("  int a;\n\n  @Override\n  public int read() throws IOException {"));
    assertTrue(result.endsWith("  }\n}\n"));
  }

  @Test
  public void equalsAndHashCodeCanBeWrittenApart() {
    String text = "class P {\n  int a;\n}\n";
    String onlyEquals = apply(text, CodeGenerator.equalsMethod(outline(text, 1), Arrays.asList("a")));
    assertTrue(onlyEquals.contains("public boolean equals(Object o)"));
    assertFalse(onlyEquals.contains("hashCode"));
    assertFalse(onlyEquals.contains("import"));
    String onlyHash = apply(text, CodeGenerator.hashCodeMethod(outline(text, 1), Arrays.asList("a")));
    assertTrue(onlyHash.contains("public int hashCode()"));
    assertFalse(onlyHash.contains("equals"));
    assertTrue(onlyHash.contains("import java.util.Objects;"));
  }
}
