package org.codirex.asm.domain.javaassist;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.junit.Test;

public class OverrideCompleterTest {

  private static final ClassSource JDK =
      new ClassSource() {
        @Override
        public byte[] read(String internalName) throws IOException {
          try (InputStream in = ClassLoader.getSystemResourceAsStream(internalName + ".class")) {
            if (in == null) {
              return null;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) {
              out.write(buf, 0, n);
            }
            return out.toByteArray();
          }
        }
      };

  /** The proposals at the {@code |} of a source. */
  private static List<OverrideCompleter.Proposal> at(String marked) {
    int offset = marked.indexOf('|');
    String text = marked.substring(0, offset) + marked.substring(offset + 1);
    int line = 0;
    int column = 0;
    for (int i = 0; i < offset; i++) {
      if (text.charAt(i) == '\n') {
        line++;
        column = 0;
      } else {
        column++;
      }
    }
    return new OverrideCompleter(JDK).complete(text, line, column);
  }

  private static OverrideCompleter.Proposal named(List<OverrideCompleter.Proposal> list, String label) {
    for (OverrideCompleter.Proposal p : list) {
      if (p.label().equals(label)) {
        return p;
      }
    }
    return null;
  }

  @Test
  public void overridesWithSuperCallAndIndent() {
    List<OverrideCompleter.Proposal> list =
        at("package p;\n\nclass T extends Thread {\n    ru|\n}\n");
    OverrideCompleter.Proposal run = named(list, "run()");
    assertNotNull(run);
    assertEquals(
        "@Override\n    public void run() {\n        super.run();\n        \n    }", run.text());
    assertEquals("@Override\n    public void run() {\n        super.run();\n        ".length(), run.caret());
    assertEquals(3, run.startLine());
    assertEquals(4, run.startColumn());
    assertEquals(-1, run.importLine());
  }

  @Test
  public void abstractMethodGetsReturnValueThrowsAndImport() {
    List<OverrideCompleter.Proposal> list =
        at("package p;\n\nimport java.io.InputStream;\n\nclass S extends InputStream {\n  rea|\n}\n");
    OverrideCompleter.Proposal read = named(list, "read()");
    assertNotNull(read);
    assertEquals(
        "@Override\n  public int read() throws IOException {\n    \n    return 0;\n  }", read.text());
    assertEquals("@Override\n  public int read() throws IOException {\n    ".length(), read.caret());
    assertEquals(3, read.importLine() - 0);
    assertEquals("import java.io.IOException;\n", read.importText());
  }

  @Test
  public void typedOverrideIsNotRepeated() {
    List<OverrideCompleter.Proposal> list =
        at("class T extends Thread {\n    @Override\n    ru|\n}\n");
    OverrideCompleter.Proposal run = named(list, "run()");
    assertNotNull(run);
    assertTrue(run.text().startsWith("public void run() {"));
  }

  @Test
  public void objectMethodsAreOffered() {
    OverrideCompleter.Proposal p = named(at("class A {\n  toSt|\n}\n"), "toString()");
    assertNotNull(p);
    assertEquals(
        "@Override\n  public String toString() {\n    return super.toString();\n  }".length(),
        p.text().length() - 0);
  }

  @Test
  public void typeArgumentsOfTheExtendsClauseAreUsed() {
    List<OverrideCompleter.Proposal> list =
        at("class C implements Comparable<String> {\n  compa|\n}\n");
    OverrideCompleter.Proposal p = named(list, "compareTo(String)");
    assertNotNull(p);
    assertTrue(p.text(), p.text().contains("public int compareTo(String string) {"));
  }

  @Test
  public void nothingOutsideAClassBody() {
    assertTrue(at("class A {\n  void f() {\n    toSt|\n  }\n}\n").isEmpty());
    assertTrue(at("class A {\n  // toSt|\n}\n").isEmpty());
    assertTrue(at("class A {\n  String s = \"toSt|\";\n}\n").isEmpty());
    assertTrue(at("class A {\n  int x = toSt|\n}\n").isEmpty());
  }

  @Test
  public void declaredMethodsAreSkipped() {
    List<OverrideCompleter.Proposal> list =
        at("class A {\n  public String toString() { return \"\"; }\n  toSt|\n}\n");
    assertFalse(named(list, "toString()") != null);
  }

  @Test
  public void anonymousClassBody() {
    List<OverrideCompleter.Proposal> list =
        at("class A {\n  Thread t = new Thread() {\n    ru|\n  };\n}\n");
    assertNotNull(named(list, "run()"));
  }
}
