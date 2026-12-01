package org.codirex.asm.domain.javaassist;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the code generators need to know about the class the caret is in: its name, its fields, the
 * methods it already has, and where new members go. Read from the text alone (no compiler), so it
 * works while the code is half written. Immutable.
 */
public final class ClassOutline {

  /** A field of the class. */
  public static final class Field {
    private final String name;
    private final String type;
    private final boolean isStatic;
    private final boolean isFinal;
    private final boolean initialized;

    Field(String name, String type, boolean isStatic, boolean isFinal, boolean initialized) {
      this.name = name;
      this.type = type;
      this.isStatic = isStatic;
      this.isFinal = isFinal;
      this.initialized = initialized;
    }

    public String name() {
      return name;
    }

    /** The type as written, such as {@code List<String>} or {@code int[]}. */
    public String type() {
      return type;
    }

    public boolean isStatic() {
      return isStatic;
    }

    public boolean isFinal() {
      return isFinal;
    }

    /** Whether the declaration gives it a value ({@code = ...}). */
    public boolean initialized() {
      return initialized;
    }

    boolean isPrimitive() {
      return CodeGenerator.PRIMITIVES.contains(type);
    }

    boolean isArray() {
      return type.endsWith("]");
    }
  }

  private static final Pattern CLASS_HEADER =
      Pattern.compile("(?:^|[\\s)>])(class|interface|enum|record)\\s+([A-Za-z_$][\\w$]*)");
  private static final Pattern MODIFIERS =
      Pattern.compile("^(?:(?:public|private|protected|static|final|transient|volatile)\\s+)*");
  private static final Pattern ANNOTATION = Pattern.compile("@[\\w.]+(?:\\s*\\([^)]*\\))?");

  private final String name;
  private final String kind;
  private final List<Field> fields;
  private final Set<String> methods;
  private final int closeLine;
  private final int closeColumn;
  private final boolean closeAloneOnLine;
  private final boolean hasMembers;
  private final String memberIndent;
  private final String unit;
  private final int importLine;
  private final boolean importAfterPackage;
  private final String text;

  private ClassOutline(
      String text,
      String name,
      String kind,
      List<Field> fields,
      Set<String> methods,
      int closeLine,
      int closeColumn,
      boolean closeAloneOnLine,
      boolean hasMembers,
      String memberIndent,
      String unit,
      int importLine,
      boolean importAfterPackage) {
    this.text = text;
    this.name = name;
    this.kind = kind;
    this.fields = Collections.unmodifiableList(fields);
    this.methods = methods;
    this.closeLine = closeLine;
    this.closeColumn = closeColumn;
    this.closeAloneOnLine = closeAloneOnLine;
    this.hasMembers = hasMembers;
    this.memberIndent = memberIndent;
    this.unit = unit;
    this.importLine = importLine;
    this.importAfterPackage = importAfterPackage;
  }

  public String name() {
    return name;
  }

  /** class, interface, enum or record. */
  public String kind() {
    return kind;
  }

  public List<Field> fields() {
    return fields;
  }

  /** Whether the class has a method (or constructor) of this name with this many parameters. */
  public boolean hasMethod(String methodName, int parameters) {
    return methods.contains(methodName + "/" + parameters);
  }

  int closeLine() {
    return closeLine;
  }

  int closeColumn() {
    return closeColumn;
  }

  String memberIndent() {
    return memberIndent;
  }

  public String unit() {
    return unit;
  }

  /** The place for new members (an insertion) and what to put around them. */
  CodeGenerator.Insert members(String code) {
    // The code starts and ends with a line break; a blank line separates it from what is there.
    String body = (hasMembers ? "\n" : "") + code;
    if (closeAloneOnLine) {
      return new CodeGenerator.Insert(closeLine, 0, body);
    }
    return new CodeGenerator.Insert(closeLine, closeColumn, "\n" + body);
  }

  /** The insertion of an import, or null when the file has it. */
  CodeGenerator.Insert importOf(String qualified) {
    if (Pattern.compile("(?m)^\\s*import\\s+" + Pattern.quote(qualified) + "\\s*;").matcher(text).find()) {
      return null;
    }
    String pkg = qualified.substring(0, qualified.lastIndexOf('.'));
    if (Pattern.compile("(?m)^\\s*import\\s+" + Pattern.quote(pkg) + "\\.\\*\\s*;").matcher(text).find()) {
      return null;
    }
    String line = "import " + qualified + ";\n";
    if (importLine < 0) {
      return new CodeGenerator.Insert(0, 0, line + "\n");
    }
    return new CodeGenerator.Insert(importLine + 1, 0, importAfterPackage ? "\n" + line : line);
  }

  /** One insertion for all the imports (qualified names) the file does not have yet, or null. */
  CodeGenerator.Insert importsOf(List<String> qualified) {
    CodeGenerator.Insert position = null;
    StringBuilder lines = new StringBuilder();
    Set<String> seen = new HashSet<>();
    for (String name : qualified) {
      CodeGenerator.Insert one = seen.add(name) ? importOf(name) : null;
      if (one == null) {
        continue;
      }
      if (position == null) {
        position = one;
      }
      lines.append("import ").append(name).append(";\n");
    }
    if (position == null) {
      return null;
    }
    // The first insertion knows what has to stand around the lines (a blank line after the package).
    String text = position.text();
    int at = text.indexOf("import ");
    String before = text.substring(0, at);
    String after = text.substring(text.indexOf('\n', at) + 1);
    return new CodeGenerator.Insert(position.line(), position.column(), before + lines + after);
  }

  /**
   * The class that holds the position (zero based), or null when the position is outside any class
   * body.
   */
  public static ClassOutline at(String text, int line, int column) {
    String code = mask(text);
    int offset = offsetOf(text, line, column);
    if (offset < 0) {
      return null;
    }
    // Every class body: [open, close] offsets of its braces.
    List<int[]> bodies = new ArrayList<>();
    List<String[]> heads = new ArrayList<>();
    List<Integer> stack = new ArrayList<>();
    List<String[]> stackHeads = new ArrayList<>();
    int statementStart = 0;
    for (int i = 0; i < code.length(); i++) {
      char c = code.charAt(i);
      if (c == '{') {
        Matcher m = CLASS_HEADER.matcher(code.substring(statementStart, i));
        String[] head = null;
        String last = null;
        String lastKind = null;
        while (m.find()) {
          lastKind = m.group(1);
          last = m.group(2);
        }
        if (last != null && !isAnonymous(code.substring(statementStart, i))) {
          head = new String[] {last, lastKind};
        }
        stack.add(i);
        stackHeads.add(head);
        statementStart = i + 1;
      } else if (c == '}') {
        if (!stack.isEmpty()) {
          int open = stack.remove(stack.size() - 1);
          String[] head = stackHeads.remove(stackHeads.size() - 1);
          if (head != null) {
            bodies.add(new int[] {open, i});
            heads.add(head);
          }
        }
        statementStart = i + 1;
      } else if (c == ';') {
        statementStart = i + 1;
      }
    }
    int best = -1;
    for (int i = 0; i < bodies.size(); i++) {
      int[] b = bodies.get(i);
      if (b[0] < offset && offset <= b[1] && (best < 0 || b[0] > bodies.get(best)[0])) {
        best = i;
      }
    }
    if (best < 0) {
      return null;
    }
    int open = bodies.get(best)[0];
    int close = bodies.get(best)[1];
    String className = heads.get(best)[0];
    return build(text, code, className, heads.get(best)[1], open, close);
  }

  private static boolean isAnonymous(String header) {
    return Pattern.compile("\\bnew\\s+[\\w.$<>,\\s?]*\\([^)]*\\)\\s*$").matcher(header).find();
  }

  private static ClassOutline build(
      String text, String code, String className, String kind, int open, int close) {
    List<Field> fields = new ArrayList<>();
    Set<String> methods = new HashSet<>();
    int i = open + 1;
    int start = i;
    boolean any = false;
    while (i < close) {
      char c = code.charAt(i);
      if (c == '{') {
        String header = code.substring(start, i).trim();
        int end = skipBraces(code, i, close);
        int paren = header.indexOf('(');
        int eq = header.indexOf('=');
        if (eq >= 0 && (paren < 0 || eq < paren)) {
          // An initializer ({1, 2} or a lambda body) belongs to the field that follows to the ";".
          i = end + 1;
          continue;
        }
        if (paren > 0) {
          String before = header.substring(0, paren).trim();
          int sp = Math.max(before.lastIndexOf(' '), before.lastIndexOf('>'));
          String methodName = before.substring(sp + 1);
          if (!methodName.isEmpty() && Character.isJavaIdentifierStart(methodName.charAt(0))) {
            methods.add(methodName + "/" + arity(header, paren));
          }
        }
        any = true;
        i = end + 1;
        start = i;
      } else if (c == ';') {
        String statement = code.substring(start, i).trim();
        if (!statement.isEmpty()) {
          any = true;
          readStatement(statement, fields, methods);
        }
        i++;
        start = i;
      } else if (c == '(' ) {
        i = skipParens(code, i, close);
      } else {
        i++;
      }
    }
    if (!code.substring(start, close).trim().isEmpty()) {
      any = true;
    }
    int[] closePos = lineAndColumn(text, close);
    int lineStart = text.lastIndexOf('\n', close - 1) + 1;
    boolean alone = text.substring(lineStart, close).trim().isEmpty();
    String classIndent = indentOfLineAt(text, open);
    String unit = "  ";
    String memberIndent = classIndent + unit;
    for (int p = open + 1; p < close; ) {
      int eol = text.indexOf('\n', p);
      if (eol < 0 || eol >= close) {
        break;
      }
      int next = eol + 1;
      int lineEnd = text.indexOf('\n', next);
      String candidate = text.substring(next, lineEnd < 0 ? text.length() : lineEnd);
      if (!candidate.trim().isEmpty() && next < close) {
        String indent = leadingBlank(candidate);
        if (indent.length() > classIndent.length()) {
          memberIndent = indent;
          unit = indent.substring(classIndent.length());
        }
        break;
      }
      p = next;
    }
    int importLine = -1;
    boolean afterPackage = false;
    Matcher im = Pattern.compile("(?m)^[ \\t]*import\\s+[^;]+;").matcher(code);
    while (im.find()) {
      importLine = lineAndColumn(text, im.end() - 1)[0];
    }
    if (importLine < 0) {
      Matcher pk = Pattern.compile("(?m)^[ \\t]*package\\s+[^;]+;").matcher(code);
      if (pk.find()) {
        importLine = lineAndColumn(text, pk.end() - 1)[0];
        afterPackage = true;
      }
    }
    return new ClassOutline(
        text, className, kind, fields, methods, closePos[0], closePos[1], alone, any, memberIndent,
        unit, importLine, afterPackage);
  }

  private static int arity(String header, int paren) {
    int depth = 0;
    int commas = 0;
    boolean any = false;
    for (int i = paren; i < header.length(); i++) {
      char c = header.charAt(i);
      if (c == '(' || c == '<') {
        depth++;
      } else if (c == ')' || c == '>') {
        depth--;
        if (depth == 0 && c == ')') {
          break;
        }
      } else if (c == ',' && depth == 1) {
        commas++;
      } else if (!Character.isWhitespace(c) && depth >= 1) {
        any = true;
      }
    }
    return any ? commas + 1 : 0;
  }

  private static void readStatement(String statement, List<Field> fields, Set<String> methods) {
    int eq = statement.indexOf('=');
    String head = eq < 0 ? statement : statement.substring(0, eq);
    if (head.indexOf('(') >= 0) {
      int paren = statement.indexOf('(');
      String before = statement.substring(0, paren).trim();
      int sp = Math.max(before.lastIndexOf(' '), before.lastIndexOf('>'));
      String methodName = before.substring(sp + 1);
      if (!methodName.isEmpty()) {
        methods.add(methodName + "/" + arity(statement, paren));
      }
      return;
    }
    String declared = ANNOTATION.matcher(statement).replaceAll(" ").trim();
    Matcher mods = MODIFIERS.matcher(declared);
    mods.find();
    String modifiers = mods.group();
    String rest = declared.substring(mods.end()).trim();
    boolean isStatic = Pattern.compile("\\bstatic\\b").matcher(modifiers).find();
    boolean isFinal = Pattern.compile("\\bfinal\\b").matcher(modifiers).find();
    List<String> parts = splitTop(rest);
    if (parts.isEmpty()) {
      return;
    }
    String first = parts.get(0);
    int firstEq = first.indexOf('=');
    boolean firstInit = firstEq >= 0;
    String firstDecl = (firstInit ? first.substring(0, firstEq) : first).trim();
    int cut = firstDecl.length();
    while (cut > 0 && Character.isJavaIdentifierPart(firstDecl.charAt(cut - 1))) {
      cut--;
    }
    String type = firstDecl.substring(0, cut).trim();
    String fieldName = firstDecl.substring(cut);
    if (type.isEmpty() || fieldName.isEmpty()) {
      return;
    }
    fields.add(new Field(fieldName, type, isStatic, isFinal, firstInit));
    for (int k = 1; k < parts.size(); k++) {
      String part = parts.get(k);
      int e = part.indexOf('=');
      String n = (e >= 0 ? part.substring(0, e) : part).trim();
      if (!n.isEmpty() && Character.isJavaIdentifierStart(n.charAt(0))) {
        fields.add(new Field(n, type, isStatic, isFinal, e >= 0));
      }
    }
  }

  /** Splits at the commas that are not inside generics, parentheses or braces. */
  private static List<String> splitTop(String text) {
    List<String> parts = new ArrayList<>();
    int depth = 0;
    int start = 0;
    for (int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if (c == '<' || c == '(' || c == '{' || c == '[') {
        depth++;
      } else if (c == '>' || c == ')' || c == '}' || c == ']') {
        depth--;
      } else if (c == ',' && depth == 0) {
        parts.add(text.substring(start, i));
        start = i + 1;
      }
    }
    parts.add(text.substring(start));
    return parts;
  }

  private static int skipBraces(String code, int open, int limit) {
    int depth = 0;
    for (int i = open; i < limit; i++) {
      char c = code.charAt(i);
      if (c == '{') {
        depth++;
      } else if (c == '}') {
        depth--;
        if (depth == 0) {
          return i;
        }
      }
    }
    return limit;
  }

  private static int skipParens(String code, int open, int limit) {
    int depth = 0;
    for (int i = open; i < limit; i++) {
      char c = code.charAt(i);
      if (c == '(') {
        depth++;
      } else if (c == ')') {
        depth--;
        if (depth == 0) {
          return i + 1;
        }
      }
    }
    return limit;
  }

  private static String indentOfLineAt(String text, int offset) {
    int lineStart = text.lastIndexOf('\n', offset - 1) + 1;
    return leadingBlank(text.substring(lineStart));
  }

  private static String leadingBlank(String line) {
    int i = 0;
    while (i < line.length() && (line.charAt(i) == ' ' || line.charAt(i) == '\t')) {
      i++;
    }
    return line.substring(0, i);
  }

  private static int[] lineAndColumn(String text, int offset) {
    int line = 0;
    int last = -1;
    for (int i = 0; i < offset && i < text.length(); i++) {
      if (text.charAt(i) == '\n') {
        line++;
        last = i;
      }
    }
    return new int[] {line, offset - last - 1};
  }

  private static int offsetOf(String text, int line, int column) {
    int offset = 0;
    for (int l = 0; l < line; l++) {
      int eol = text.indexOf('\n', offset);
      if (eol < 0) {
        return -1;
      }
      offset = eol + 1;
    }
    return Math.min(offset + column, text.length());
  }

  /** The text with comments, strings and char literals blanked out (line breaks are kept). */
  static String mask(String text) {
    StringBuilder out = new StringBuilder(text);
    int i = 0;
    int n = text.length();
    while (i < n) {
      char c = text.charAt(i);
      if (c == '/' && i + 1 < n && text.charAt(i + 1) == '/') {
        while (i < n && text.charAt(i) != '\n') {
          out.setCharAt(i++, ' ');
        }
      } else if (c == '/' && i + 1 < n && text.charAt(i + 1) == '*') {
        int end = text.indexOf("*/", i + 2);
        end = end < 0 ? n : end + 2;
        for (; i < end; i++) {
          if (text.charAt(i) != '\n') {
            out.setCharAt(i, ' ');
          }
        }
      } else if (c == '"' || c == '\'') {
        boolean block = c == '"' && text.startsWith("\"\"\"", i);
        int j = i + (block ? 3 : 1);
        while (j < n) {
          char d = text.charAt(j);
          if (d == '\\') {
            j += 2;
            continue;
          }
          if (block ? text.startsWith("\"\"\"", j) : d == c) {
            j += block ? 3 : 1;
            break;
          }
          if (!block && d == '\n') {
            break;
          }
          j++;
        }
        j = Math.min(j, n);
        for (int k = i; k < j; k++) {
          if (text.charAt(k) != '\n') {
            out.setCharAt(k, ' ');
          }
        }
        i = j;
      } else {
        i++;
      }
    }
    return out.toString();
  }
}
