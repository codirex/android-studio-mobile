package org.codirex.asm.domain.javaassist;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Writes the members that an IDE generates on request: getters and setters, a constructor,
 * toString, equals and hashCode. Each function answers insertions (a position and the text to put
 * there, zero based) that the caller applies in the editor; an empty list means nothing to do.
 */
public final class CodeGenerator {

  static final Set<String> PRIMITIVES =
      new HashSet<>(
          Arrays.asList("int", "long", "short", "byte", "char", "boolean", "float", "double"));

  /** Text to put at a position (zero based line and column). */
  public static final class Insert {
    private final int line;
    private final int column;
    private final String text;

    Insert(int line, int column, String text) {
      this.line = line;
      this.column = column;
      this.text = text;
    }

    public int line() {
      return line;
    }

    public int column() {
      return column;
    }

    public String text() {
      return text;
    }
  }

  private CodeGenerator() {}

  private static List<ClassOutline.Field> pick(ClassOutline outline, List<String> names) {
    List<ClassOutline.Field> picked = new ArrayList<>();
    for (ClassOutline.Field f : outline.fields()) {
      if (names.contains(f.name())) {
        picked.add(f);
      }
    }
    return picked;
  }

  private static List<Insert> result(ClassOutline outline, String code, String... imports) {
    List<Insert> out = new ArrayList<>();
    out.add(outline.members(code));
    for (String qualified : imports) {
      Insert i = outline.importOf(qualified);
      if (i != null) {
        out.add(i);
      }
    }
    return out;
  }

  /** The name of the property a field stands for: {@code mName} and {@code _name} give Name. */
  static String property(String field) {
    String n = field;
    if (n.length() > 1 && n.charAt(0) == 'm' && Character.isUpperCase(n.charAt(1))) {
      n = n.substring(1);
    } else if (n.length() > 1 && (n.charAt(0) == '_' || n.charAt(0) == '$')) {
      n = n.substring(1);
    }
    return n.substring(0, 1).toUpperCase(Locale.ROOT) + n.substring(1);
  }

  static String getterName(ClassOutline.Field f) {
    String p = property(f.name());
    if (f.type().equals("boolean")) {
      if (f.name().startsWith("is") && f.name().length() > 2 && Character.isUpperCase(f.name().charAt(2))) {
        return f.name();
      }
      return "is" + p;
    }
    return "get" + p;
  }

  static String setterName(ClassOutline.Field f) {
    String p = property(f.name());
    if (f.type().equals("boolean")
        && f.name().startsWith("is")
        && f.name().length() > 2
        && Character.isUpperCase(f.name().charAt(2))) {
      p = f.name().substring(2);
    }
    return "set" + p;
  }

  /**
   * Getters for {@code getters} and setters for {@code setters} (field names). A method that exists
   * is not written again, and a final field gets no setter.
   */
  public static List<Insert> accessors(
      ClassOutline outline, List<String> getters, List<String> setters) {
    String in = outline.memberIndent();
    String u = outline.unit();
    StringBuilder sb = new StringBuilder();
    boolean first = true;
    for (ClassOutline.Field f : outline.fields()) {
      boolean wantGet = getters.contains(f.name()) && !outline.hasMethod(getterName(f), 0);
      boolean wantSet =
          setters.contains(f.name()) && !f.isFinal() && !outline.hasMethod(setterName(f), 1);
      String stat = f.isStatic() ? "static " : "";
      if (wantGet) {
        sb.append(first ? "" : "\n");
        first = false;
        sb.append(in).append("public ").append(stat).append(f.type()).append(' ')
            .append(getterName(f)).append("() {\n")
            .append(in).append(u).append("return ").append(f.name()).append(";\n")
            .append(in).append("}\n");
      }
      if (wantSet) {
        sb.append(first ? "" : "\n");
        first = false;
        String target = f.isStatic() ? outline.name() + "." + f.name() : "this." + f.name();
        sb.append(in).append("public ").append(stat).append("void ").append(setterName(f))
            .append('(').append(f.type()).append(' ').append(f.name()).append(") {\n")
            .append(in).append(u).append(target).append(" = ").append(f.name()).append(";\n")
            .append(in).append("}\n");
      }
    }
    return first ? Collections.<Insert>emptyList() : result(outline, sb.toString());
  }

  /** The fields that make sense as constructor parameters: not static, not already given a value. */
  public static List<ClassOutline.Field> constructorFields(ClassOutline outline) {
    List<ClassOutline.Field> list = new ArrayList<>();
    for (ClassOutline.Field f : outline.fields()) {
      if (!f.isStatic() && !(f.isFinal() && f.initialized())) {
        list.add(f);
      }
    }
    return list;
  }

  /** A constructor with the given fields as parameters (none: the default constructor). */
  public static List<Insert> constructor(ClassOutline outline, List<String> names) {
    if (!outline.kind().equals("class") && !outline.kind().equals("enum")) {
      return Collections.emptyList();
    }
    List<ClassOutline.Field> fields = pick(outline, names);
    if (outline.hasMethod(outline.name(), fields.size())) {
      return Collections.emptyList();
    }
    String in = outline.memberIndent();
    String u = outline.unit();
    StringBuilder sb = new StringBuilder();
    sb.append(in).append(outline.kind().equals("enum") ? "" : "public ").append(outline.name()).append('(');
    for (int i = 0; i < fields.size(); i++) {
      sb.append(i == 0 ? "" : ", ").append(fields.get(i).type()).append(' ').append(fields.get(i).name());
    }
    sb.append(") {\n");
    for (ClassOutline.Field f : fields) {
      sb.append(in).append(u).append("this.").append(f.name()).append(" = ").append(f.name()).append(";\n");
    }
    sb.append(in).append("}\n");
    return result(outline, sb.toString());
  }

  /** {@code toString()} that lists the given fields. */
  public static List<Insert> toStringMethod(ClassOutline outline, List<String> names) {
    if (outline.hasMethod("toString", 0)) {
      return Collections.emptyList();
    }
    List<ClassOutline.Field> fields = pick(outline, names);
    String in = outline.memberIndent();
    String u = outline.unit();
    StringBuilder sb = new StringBuilder();
    sb.append(in).append("@Override\n")
        .append(in).append("public String toString() {\n")
        .append(in).append(u).append("return \"").append(outline.name()).append('{').append('"');
    for (int i = 0; i < fields.size(); i++) {
      ClassOutline.Field f = fields.get(i);
      sb.append(" +\n").append(in).append(u).append(u).append(u).append('"')
          .append(i == 0 ? "" : ", ").append(f.name()).append('=');
      String value = f.isArray() ? "java.util.Arrays.toString(" + f.name() + ")" : f.name();
      if (f.type().equals("String")) {
        sb.append("'\" + ").append(value).append(" + '\\''");
      } else {
        sb.append("\" + ").append(value);
      }
    }
    sb.append(" +\n").append(in).append(u).append(u).append(u).append("'}';\n")
        .append(in).append("}\n");
    return result(outline, sb.toString());
  }

  /** {@code equals} and {@code hashCode} over the given fields. */
  public static List<Insert> equalsAndHashCode(ClassOutline outline, List<String> names) {
    return equalsOrHashCode(outline, names, true, true);
  }

  /** Only {@code equals} over the given fields. */
  public static List<Insert> equalsMethod(ClassOutline outline, List<String> names) {
    return equalsOrHashCode(outline, names, true, false);
  }

  /** Only {@code hashCode} over the given fields. */
  public static List<Insert> hashCodeMethod(ClassOutline outline, List<String> names) {
    return equalsOrHashCode(outline, names, false, true);
  }

  private static List<Insert> equalsOrHashCode(
      ClassOutline outline, List<String> names, boolean withEquals, boolean withHash) {
    if (!outline.kind().equals("class")
        || (withEquals && outline.hasMethod("equals", 1))
        || (withHash && outline.hasMethod("hashCode", 0))) {
      return Collections.emptyList();
    }
    List<ClassOutline.Field> fields = pick(outline, names);
    String in = outline.memberIndent();
    String u = outline.unit();
    String n = outline.name();
    StringBuilder sb = new StringBuilder();
    boolean usesObjects = withHash;
    if (withEquals) {
      sb.append(in).append("@Override\n")
          .append(in).append("public boolean equals(Object o) {\n")
          .append(in).append(u).append("if (this == o) {\n")
          .append(in).append(u).append(u).append("return true;\n")
          .append(in).append(u).append("}\n")
          .append(in).append(u).append("if (o == null || getClass() != o.getClass()) {\n")
          .append(in).append(u).append(u).append("return false;\n")
          .append(in).append(u).append("}\n");
      if (fields.isEmpty()) {
        sb.append(in).append(u).append("return true;\n");
      } else {
        sb.append(in).append(u).append(n).append(" that = (").append(n).append(") o;\n")
            .append(in).append(u).append("return ");
        for (int i = 0; i < fields.size(); i++) {
          ClassOutline.Field f = fields.get(i);
          if (i > 0) {
            sb.append(" &&\n").append(in).append(u).append(u).append(u);
          }
          if (f.type().equals("double") || f.type().equals("float")) {
            String box = f.type().equals("double") ? "Double" : "Float";
            sb.append(box).append(".compare(").append(f.name()).append(", that.").append(f.name()).append(") == 0");
          } else if (f.isPrimitive()) {
            sb.append(f.name()).append(" == that.").append(f.name());
          } else if (f.isArray()) {
            sb.append("java.util.Arrays.equals(").append(f.name()).append(", that.").append(f.name()).append(')');
          } else {
            usesObjects = true;
            sb.append("Objects.equals(").append(f.name()).append(", that.").append(f.name()).append(')');
          }
        }
        sb.append(";\n");
      }
      sb.append(in).append("}\n");
    }
    if (withHash) {
      sb.append(withEquals ? "\n" : "")
          .append(in).append("@Override\n")
          .append(in).append("public int hashCode() {\n");
      List<String> plain = new ArrayList<>();
      List<String> arrays = new ArrayList<>();
      for (ClassOutline.Field f : fields) {
        (f.isArray() ? arrays : plain).add(f.name());
      }
      if (arrays.isEmpty()) {
        sb.append(in).append(u).append("return Objects.hash(").append(join(plain)).append(");\n");
      } else {
        sb.append(in).append(u).append("int result = Objects.hash(").append(join(plain)).append(");\n");
        for (String a : arrays) {
          sb.append(in).append(u).append("result = 31 * result + java.util.Arrays.hashCode(").append(a).append(");\n");
        }
        sb.append(in).append(u).append("return result;\n");
      }
      sb.append(in).append("}\n");
    }
    return usesObjects
        ? result(outline, sb.toString(), "java.util.Objects")
        : result(outline, sb.toString());
  }

  /**
   * The chosen overrides (from {@link OverrideCompleter#overridable}) as members of the class,
   * with the imports they need.
   */
  public static List<Insert> overrides(
      ClassOutline outline, List<OverrideCompleter.Proposal> chosen) {
    if (chosen.isEmpty()) {
      return Collections.emptyList();
    }
    StringBuilder sb = new StringBuilder();
    List<String> imports = new ArrayList<>();
    for (int i = 0; i < chosen.size(); i++) {
      OverrideCompleter.Proposal p = chosen.get(i);
      sb.append(i == 0 ? "" : "\n").append(outline.memberIndent()).append(p.text()).append('\n');
      for (String line : p.importText().split("\n")) {
        String t = line.trim();
        if (t.startsWith("import ") && t.endsWith(";")) {
          imports.add(t.substring("import ".length(), t.length() - 1).trim());
        }
      }
    }
    List<Insert> out = new ArrayList<>();
    out.add(outline.members(sb.toString()));
    Insert importInsert = outline.importsOf(imports);
    if (importInsert != null) {
      out.add(importInsert);
    }
    return out;
  }

  private static String join(List<String> names) {
    StringBuilder sb = new StringBuilder();
    for (String n : names) {
      sb.append(sb.length() == 0 ? "" : ", ").append(n);
    }
    return sb.toString();
  }

  /**
   * The lines {@code startLine..endLine} (zero based) wrapped in {@code try { ... } catch
   * (Exception e) { ... }}. Returns the replacement for those whole lines, or null if they are
   * blank.
   */
  public static String surroundWithTryCatch(String text, int startLine, int endLine, String unit) {
    String[] lines = text.split("\n", -1);
    if (startLine < 0 || endLine >= lines.length || startLine > endLine) {
      return null;
    }
    String indent = null;
    for (int i = startLine; i <= endLine; i++) {
      String line = lines[i];
      if (line.trim().isEmpty()) {
        continue;
      }
      String lead = line.substring(0, line.length() - line.replaceAll("^[ \\t]+", "").length());
      if (indent == null || lead.length() < indent.length()) {
        indent = lead;
      }
    }
    if (indent == null) {
      return null;
    }
    StringBuilder sb = new StringBuilder();
    sb.append(indent).append("try {\n");
    for (int i = startLine; i <= endLine; i++) {
      String line = lines[i];
      sb.append(line.trim().isEmpty() ? "" : unit + line).append('\n');
    }
    sb.append(indent).append("} catch (Exception e) {\n")
        .append(indent).append(unit).append("e.printStackTrace();\n")
        .append(indent).append("}\n");
    return sb.toString();
  }
}
