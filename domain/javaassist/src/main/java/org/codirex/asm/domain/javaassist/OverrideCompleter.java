package org.codirex.asm.domain.javaassist;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Proposes the methods a class can override when the caret is in its body and a method name is being
 * typed: {@code onSta|} becomes a whole {@code @Override protected void onStart() { super.onStart(); }}
 * with the imports it needs. Reads the super types from compiled classes, so it works without a
 * language server.
 */
public final class OverrideCompleter {

  private static final int ACC_VARARGS = 0x0080;
  private static final int MAX_PROPOSALS = 40;

  private static final Pattern CLASS_HEADER =
      Pattern.compile("\\b(class|interface|enum|record)\\s+([A-Za-z_$][\\w$]*)");
  private static final Pattern ANONYMOUS =
      Pattern.compile("new\\s+([A-Za-z_$][\\w$.]*)\\s*(<[^(){};]*>)?\\s*\\([^{};]*\\)\\s*");
  private static final Pattern IMPORT =
      Pattern.compile("(?m)^[ \\t]*import\\s+(static\\s+)?([\\w.]+?)(\\.\\*)?\\s*;");
  private static final Pattern PACKAGE = Pattern.compile("(?m)^[ \\t]*package\\s+([\\w.]+)\\s*;");
  private static final Pattern DECLARATION =
      Pattern.compile("\\b([A-Za-z_$][\\w$]*)\\s*\\(([^()]*)\\)\\s*(?:throws[^{;]*)?\\{");
  private static final Set<String> NOT_METHODS =
      new HashSet<>(java.util.Arrays.asList("if", "for", "while", "switch", "catch", "synchronized", "try"));

  /** One method the caret can turn into an override. */
  public static final class Proposal {
    private final String label;
    private final String detail;
    private final String text;
    private final int caret;
    private final int startLine;
    private final int startColumn;
    private final int importLine;
    private final String importText;

    Proposal(
        String label,
        String detail,
        String text,
        int caret,
        int startLine,
        int startColumn,
        int importLine,
        String importText) {
      this.label = label;
      this.detail = detail;
      this.text = text;
      this.caret = caret;
      this.startLine = startLine;
      this.startColumn = startColumn;
      this.importLine = importLine;
      this.importText = importText;
    }

    /** The name and parameter types, for the list. */
    public String label() {
      return label;
    }

    /** Where the method comes from. */
    public String detail() {
      return detail;
    }

    /** What replaces the typed name, from its first letter to the caret. */
    public String text() {
      return text;
    }

    /** The caret position inside {@link #text()}. */
    public int caret() {
      return caret;
    }

    public int startLine() {
      return startLine;
    }

    public int startColumn() {
      return startColumn;
    }

    /** The line before which {@link #importText()} goes; -1 if no import is needed. */
    public int importLine() {
      return importLine;
    }

    /** Whole lines of imports (and a blank line where the file had none); empty if none. */
    public String importText() {
      return importText;
    }
  }

  private final ClassSource source;
  private final Map<String, ClassFile> cache = new HashMap<>();
  private final Set<String> missing = new HashSet<>();

  public OverrideCompleter(ClassSource source) {
    this.source = source;
  }

  /**
   * The proposals at a position of a Java file; empty if the caret is not at a method name in a class
   * body or nothing is known about the super types.
   *
   * @param line zero-based
   * @param column zero-based, in chars
   */
  public List<Proposal> complete(String text, int line, int column) {
    int offset = offsetOf(text, line, column);
    if (offset < 0) {
      return Collections.emptyList();
    }
    String code = mask(text);
    int start = offset;
    while (start > 0 && Character.isJavaIdentifierPart(code.charAt(start - 1))) {
      start--;
    }
    if (start == offset
        || !Character.isJavaIdentifierStart(code.charAt(start))
        || text.charAt(start) != code.charAt(start)) {
      return Collections.emptyList();
    }
    String prefix = code.substring(start, offset).toLowerCase(Locale.ROOT);

    int lineStart = text.lastIndexOf('\n', start - 1) + 1;
    String before = code.substring(lineStart, start);
    boolean hasOverride = false;
    if (!before.trim().isEmpty()) {
      if (!before.trim().equals("@Override")) {
        return Collections.emptyList();
      }
      hasOverride = true;
    } else {
      int p = lineStart;
      while (p > 0 && Character.isWhitespace(code.charAt(p - 1))) {
        p--;
      }
      hasOverride =
          p >= 9
              && code.startsWith("@Override", p - 9)
              && (p == 9 || !Character.isJavaIdentifierPart(code.charAt(p - 10)));
    }
    String indent = leadingBlank(code, lineStart);

    String header = enclosingClassHeader(code, start);
    if (header == null) {
      return Collections.emptyList();
    }

    return collect(
        text, code, header, prefix, hasOverride, indent, null, start, lineStart, line, MAX_PROPOSALS);
  }

  /**
   * Every method the class that ends at {@code outline}'s closing brace could override and does not
   * yet declare, sorted by name. Each proposal's text starts at the member indent (without it on
   * the first line) and has the class's own indentation inside.
   */
  public List<Proposal> overridable(String text, ClassOutline outline) {
    String code = mask(text);
    int close = offsetOf(text, outline.closeLine(), outline.closeColumn());
    if (close < 0) {
      return Collections.emptyList();
    }
    String header = enclosingClassHeader(code, close);
    if (header == null) {
      return Collections.emptyList();
    }
    int lineStart = text.lastIndexOf('\n', close - 1) + 1;
    return collect(
        text, code, header, "", false, outline.memberIndent(), outline.unit(), close, lineStart,
        outline.closeLine(), 1000);
  }

  private List<Proposal> collect(
      String text,
      String code,
      String header,
      String prefix,
      boolean hasOverride,
      String indent,
      String unitOverride,
      int start,
      int lineStart,
      int line,
      int maxProposals) {
    Matcher pkgMatcher = PACKAGE.matcher(code);
    boolean hasPackage = pkgMatcher.find();
    String packageName = hasPackage ? pkgMatcher.group(1) : "";
    int packageLine = hasPackage ? countLines(code, pkgMatcher.end() - 1) : -1;
    Map<String, String> imported = new HashMap<>();
    Set<String> wildcards = new HashSet<>();
    int lastImportLine = -1;
    Matcher im = IMPORT.matcher(code);
    while (im.find()) {
      lastImportLine = countLines(code, im.end() - 1);
      if (im.group(1) != null) {
        continue;
      }
      String name = im.group(2);
      if (im.group(3) != null) {
        wildcards.add(name);
      } else {
        imported.put(name.substring(name.lastIndexOf('.') + 1), name);
      }
    }
    Scope scope = new Scope(packageName, imported, wildcards);

    List<Node> queue = supertypes(header, scope);
    if (queue == null) {
      return Collections.emptyList();
    }
    ClassFile object = tryQualified("java.lang.Object");
    if (object != null) {
      queue.add(new Node(object, Collections.<String, String>emptyMap()));
    }

    Set<String> declared = declaredMethods(code);
    String unit = unitOverride != null ? unitOverride : indentUnit(code);
    Map<String, Proposal> out = new LinkedHashMap<>();
    Set<String> seen = new HashSet<>();
    Deque<Node> work = new ArrayDeque<>(queue);
    while (!work.isEmpty()) {
      Node node = work.poll();
      if (!seen.add(node.file.name())) {
        continue;
      }
      for (ClassFile.Method m : node.file.methods()) {
        if (!overridable(m) || !m.name().toLowerCase(Locale.ROOT).startsWith(prefix)) {
          continue;
        }
        String erased = m.descriptor().substring(0, m.descriptor().indexOf(')') + 1);
        String key = m.name() + erased;
        if (out.containsKey(key)) {
          continue;
        }
        Proposal p =
            propose(node, m, scope, hasOverride, indent, unit, start, text, lineStart, line,
                packageLine, lastImportLine, declared);
        if (p != null) {
          out.put(key, p);
        }
      }
      if (node.file.superName() != null) {
        addSuper(work, node.file.superName());
      }
      for (String i : node.file.interfaces()) {
        addSuper(work, i);
      }
    }
    List<Proposal> list = new ArrayList<>(out.values());
    Collections.sort(
        list,
        new Comparator<Proposal>() {
          @Override
          public int compare(Proposal a, Proposal b) {
            return a.label().compareTo(b.label());
          }
        });
    return list.size() > maxProposals ? list.subList(0, maxProposals) : list;
  }

  private void addSuper(Deque<Node> work, String internal) {
    ClassFile f = load(internal);
    if (f != null) {
      work.add(new Node(f, Collections.<String, String>emptyMap()));
    }
  }

  private static boolean overridable(ClassFile.Method m) {
    int f = m.flags();
    if ((f & (ClassFile.ACC_STATIC | ClassFile.ACC_FINAL | ClassFile.ACC_PRIVATE | ClassFile.ACC_BRIDGE
            | ClassFile.ACC_SYNTHETIC)) != 0) {
      return false;
    }
    return (f & (ClassFile.ACC_PUBLIC | ClassFile.ACC_PROTECTED)) != 0 && m.name().charAt(0) != '<';
  }

  private Proposal propose(
      Node node,
      ClassFile.Method m,
      Scope scope,
      boolean hasOverride,
      String indent,
      String unit,
      int start,
      String text,
      int lineStart,
      int line,
      int packageLine,
      int lastImportLine,
      Set<String> declared) {
    TypeWriter tw = new TypeWriter(scope.packageName, scope.imported, scope.wildcards);
    List<String> types = null;
    String ret = null;
    if (m.signature() != null) {
      types = tw.parameters(m.signature(), node.vars);
      ret = types == null ? null : tw.returns(m.signature(), node.vars);
    }
    if (types == null || ret == null) {
      tw = new TypeWriter(scope.packageName, scope.imported, scope.wildcards);
      types = tw.parameters(m.descriptor());
      ret = tw.returns(m.descriptor());
    }
    if (declared.contains(m.name() + "/" + types.size())) {
      return null;
    }
    boolean varargs = (m.flags() & ACC_VARARGS) != 0;
    List<String> names = ParamNames.of(m.name(), types);

    StringBuilder label = new StringBuilder(m.name()).append('(');
    StringBuilder params = new StringBuilder();
    StringBuilder args = new StringBuilder();
    for (int i = 0; i < types.size(); i++) {
      String t = types.get(i);
      if (varargs && i == types.size() - 1 && t.endsWith("[]")) {
        t = t.substring(0, t.length() - 2) + "...";
      }
      String simple = t.indexOf('<') > 0 ? t.substring(0, t.indexOf('<')) : t;
      if (i > 0) {
        label.append(", ");
        params.append(", ");
        args.append(", ");
      }
      label.append(simple.substring(simple.lastIndexOf('.') + 1));
      params.append(t).append(' ').append(names.get(i));
      args.append(names.get(i));
    }
    label.append(')');

    StringBuilder throwsClause = new StringBuilder();
    for (String e : m.exceptions()) {
      throwsClause.append(throwsClause.length() == 0 ? "throws " : ", ").append(tw.className(e));
    }

    boolean isVoid = ret.equals("void");
    boolean callSuper = !m.is(ClassFile.ACC_ABSTRACT) && !node.file.isInterface();
    String inner = indent + unit;
    StringBuilder sb = new StringBuilder();
    if (!hasOverride) {
      sb.append("@Override\n").append(indent);
    }
    sb.append((m.flags() & ClassFile.ACC_PUBLIC) != 0 ? "public " : "protected ")
        .append(ret)
        .append(' ')
        .append(m.name())
        .append('(')
        .append(params)
        .append(") ");
    if (throwsClause.length() > 0) {
      sb.append(throwsClause).append(' ');
    }
    sb.append("{\n");
    int caret;
    if (callSuper) {
      sb.append(inner);
      if (!isVoid) {
        sb.append("return ");
      }
      sb.append("super.").append(m.name()).append('(').append(args).append(");");
      if (isVoid) {
        sb.append('\n').append(inner);
        caret = sb.length();
        sb.append('\n');
      } else {
        caret = sb.length();
        sb.append('\n');
      }
    } else {
      sb.append(inner);
      caret = sb.length();
      sb.append('\n');
      if (!isVoid) {
        sb.append(inner).append("return ").append(defaultValue(ret)).append(";\n");
      }
    }
    sb.append(indent).append('}');

    int importLine = -1;
    String importText = "";
    if (!tw.neededImports().isEmpty()) {
      StringBuilder imports = new StringBuilder();
      for (String full : tw.neededImports()) {
        imports.append("import ").append(full).append(";\n");
      }
      if (lastImportLine >= 0) {
        importLine = lastImportLine + 1;
        importText = imports.toString();
      } else if (packageLine >= 0) {
        importLine = packageLine + 1;
        importText = "\n" + imports;
      } else {
        importLine = 0;
        importText = imports + "\n";
      }
    }
    return new Proposal(
        label.toString(),
        "Override method in " + simpleName(node.file.name()),
        sb.toString(),
        caret,
        line,
        start - lineStart,
        importLine,
        importText);
  }

  private static String defaultValue(String type) {
    switch (type) {
      case "boolean":
        return "false";
      case "char":
        return "'\\0'";
      case "long":
        return "0L";
      case "float":
        return "0f";
      case "double":
        return "0d";
      case "byte":
      case "short":
      case "int":
        return "0";
      default:
        return "null";
    }
  }

  private static String simpleName(String internal) {
    String s = internal.substring(internal.lastIndexOf('/') + 1);
    return s.replace('$', '.');
  }

  // ---- the class around the caret -------------------------------------------------------------

  private static final class Node {
    final ClassFile file;
    final Map<String, String> vars;

    Node(ClassFile file, Map<String, String> vars) {
      this.file = file;
      this.vars = vars;
    }
  }

  private static final class Scope {
    final String packageName;
    final Map<String, String> imported;
    final Set<String> wildcards;

    Scope(String packageName, Map<String, String> imported, Set<String> wildcards) {
      this.packageName = packageName;
      this.imported = imported;
      this.wildcards = wildcards;
    }
  }

  /** The text from the last {@code ; { }} to the innermost open brace, if that brace opens a class body. */
  private static String enclosingClassHeader(String code, int end) {
    Deque<String> stack = new ArrayDeque<>();
    int segment = 0;
    for (int i = 0; i < end; i++) {
      char c = code.charAt(i);
      if (c == '{') {
        stack.push(code.substring(segment, i));
        segment = i + 1;
      } else if (c == '}') {
        if (!stack.isEmpty()) {
          stack.pop();
        }
        segment = i + 1;
      } else if (c == ';') {
        segment = i + 1;
      }
    }
    if (stack.isEmpty()) {
      return null;
    }
    String header = stack.peek();
    return isClassHeader(header) ? header : null;
  }

  private static boolean isClassHeader(String header) {
    return CLASS_HEADER.matcher(header).find() || anonymousOf(header) != null;
  }

  private static Matcher anonymousOf(String header) {
    int n = header.lastIndexOf("new ");
    if (n < 0 || (n > 0 && Character.isJavaIdentifierPart(header.charAt(n - 1)))) {
      return null;
    }
    String tail = header.substring(n);
    Matcher m = ANONYMOUS.matcher(tail);
    if (!m.matches()) {
      return null;
    }
    int open = 0;
    for (int i = 0; i < tail.length(); i++) {
      if (tail.charAt(i) == '(') {
        open++;
      } else if (tail.charAt(i) == ')') {
        open--;
      }
    }
    return open == 0 ? m : null;
  }

  /** The direct super types of the class of a header, resolved; null if one of them is not known. */
  private List<Node> supertypes(String header, Scope scope) {
    List<String> refs = new ArrayList<>();
    Matcher anon = anonymousOf(header);
    Matcher cls = CLASS_HEADER.matcher(header);
    if (anon != null) {
      refs.add(anon.group(1) + (anon.group(2) == null ? "" : anon.group(2)));
    } else if (cls.find()) {
      String rest = header.substring(cls.end());
      rest = stripTypeParameters(rest);
      int permits = rest.indexOf(" permits ");
      if (permits >= 0) {
        rest = rest.substring(0, permits);
      }
      String keyword = null;
      StringBuilder segment = new StringBuilder();
      int depth = 0;
      List<String[]> parts = new ArrayList<>();
      Matcher w = Pattern.compile("[A-Za-z_$][\\w$]*|.", Pattern.DOTALL).matcher(rest);
      while (w.find()) {
        String tok = w.group();
        if (tok.equals("<")) {
          depth++;
        } else if (tok.equals(">")) {
          depth--;
        }
        if (depth == 0 && (tok.equals("extends") || tok.equals("implements"))) {
          if (keyword != null) {
            parts.add(new String[] {keyword, segment.toString()});
          }
          keyword = tok;
          segment.setLength(0);
        } else {
          segment.append(tok);
        }
      }
      if (keyword != null) {
        parts.add(new String[] {keyword, segment.toString()});
      }
      for (String[] p : parts) {
        refs.addAll(splitTop(p[1]));
      }
    }
    List<Node> nodes = new ArrayList<>();
    for (String ref : refs) {
      String name = ref;
      List<String> args = Collections.emptyList();
      int lt = ref.indexOf('<');
      if (lt > 0 && ref.endsWith(">")) {
        name = ref.substring(0, lt);
        args = splitTop(ref.substring(lt + 1, ref.length() - 1));
      }
      ClassFile f = resolve(name.trim(), scope);
      if (f == null) {
        return null;
      }
      Map<String, String> vars = new HashMap<>();
      List<String> params = TypeWriter.typeParameters(f.signature());
      if (params.size() == args.size()) {
        for (int i = 0; i < params.size(); i++) {
          if (!args.get(i).startsWith("?")) {
            vars.put(params.get(i), args.get(i));
          }
        }
      }
      nodes.add(new Node(f, vars));
    }
    return nodes;
  }

  private static String stripTypeParameters(String rest) {
    String t = rest.trim();
    if (!t.startsWith("<")) {
      return rest;
    }
    int depth = 0;
    for (int i = 0; i < t.length(); i++) {
      if (t.charAt(i) == '<') {
        depth++;
      } else if (t.charAt(i) == '>' && --depth == 0) {
        return t.substring(i + 1);
      }
    }
    return "";
  }

  /** Splits at the commas that are not inside angle brackets; the parts are trimmed and not empty. */
  private static List<String> splitTop(String s) {
    List<String> out = new ArrayList<>();
    int depth = 0;
    int from = 0;
    for (int i = 0; i <= s.length(); i++) {
      char c = i < s.length() ? s.charAt(i) : ',';
      if (c == '<') {
        depth++;
      } else if (c == '>') {
        depth--;
      } else if (c == ',' && depth == 0) {
        String part = s.substring(from, i).replaceAll("\\s+", " ").trim();
        if (!part.isEmpty()) {
          out.add(part);
        }
        from = i + 1;
      }
    }
    return out;
  }

  // ---- finding classes ------------------------------------------------------------------------

  private ClassFile resolve(String name, Scope scope) {
    int dot = name.indexOf('.');
    String first = dot < 0 ? name : name.substring(0, dot);
    String rest = dot < 0 ? "" : name.substring(dot);
    String full = scope.imported.get(first);
    if (full != null) {
      ClassFile f = tryQualified(full + rest);
      if (f != null) {
        return f;
      }
    }
    ClassFile f = tryQualified(scope.packageName.isEmpty() ? name : scope.packageName + "." + name);
    if (f != null) {
      return f;
    }
    for (String w : scope.wildcards) {
      f = tryQualified(w + "." + name);
      if (f != null) {
        return f;
      }
    }
    f = tryQualified("java.lang." + name);
    return f != null ? f : tryQualified(name);
  }

  /** {@code a.b.C.D} may be class D inside C of package a.b: the longest package wins. */
  private ClassFile tryQualified(String dotted) {
    String[] segs = dotted.split("\\.");
    for (int i = segs.length - 1; i >= 0; i--) {
      StringBuilder internal = new StringBuilder();
      for (int j = 0; j < i; j++) {
        internal.append(segs[j]).append('/');
      }
      for (int j = i; j < segs.length; j++) {
        internal.append(segs[j]);
        if (j < segs.length - 1) {
          internal.append('$');
        }
      }
      ClassFile f = load(internal.toString());
      if (f != null) {
        return f;
      }
    }
    return null;
  }

  private ClassFile load(String internal) {
    ClassFile f = cache.get(internal);
    if (f != null || missing.contains(internal)) {
      return f;
    }
    try {
      byte[] bytes = source.read(internal);
      if (bytes != null) {
        f = ClassFile.parse(bytes);
      }
    } catch (IOException | RuntimeException e) {
      f = null;
    }
    if (f == null) {
      missing.add(internal);
    } else {
      cache.put(internal, f);
    }
    return f;
  }

  // ---- reading the text -----------------------------------------------------------------------

  /** The methods the file declares, as {@code name/parameterCount}. */
  private static Set<String> declaredMethods(String code) {
    Set<String> out = new HashSet<>();
    Matcher m = DECLARATION.matcher(code);
    while (m.find()) {
      if (NOT_METHODS.contains(m.group(1))) {
        continue;
      }
      String params = m.group(2).trim();
      int count = params.isEmpty() ? 0 : splitTop(params).size();
      out.add(m.group(1) + "/" + count);
    }
    return out;
  }

  private static String indentUnit(String code) {
    int min = 0;
    for (String l : code.split("\n", -1)) {
      if (l.trim().isEmpty()) {
        continue;
      }
      if (l.charAt(0) == '\t') {
        return "\t";
      }
      int n = 0;
      while (n < l.length() && l.charAt(n) == ' ') {
        n++;
      }
      if (n >= 2) {
        min = min == 0 ? n : Math.min(min, n);
      }
    }
    int width = min == 0 ? 4 : Math.min(8, min);
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < width; i++) {
      sb.append(' ');
    }
    return sb.toString();
  }

  private static String leadingBlank(String code, int lineStart) {
    int i = lineStart;
    while (i < code.length() && (code.charAt(i) == ' ' || code.charAt(i) == '\t')) {
      i++;
    }
    return code.substring(lineStart, i);
  }

  private static int offsetOf(String text, int line, int column) {
    int offset = 0;
    for (int l = 0; l < line; l++) {
      int nl = text.indexOf('\n', offset);
      if (nl < 0) {
        return -1;
      }
      offset = nl + 1;
    }
    int end = offset + column;
    return end <= text.length() ? end : -1;
  }

  private static int countLines(String s, int upTo) {
    int n = 0;
    for (int i = 0; i < upTo && i < s.length(); i++) {
      if (s.charAt(i) == '\n') {
        n++;
      }
    }
    return n;
  }

  /** The text with comments, strings and chars blanked out (line breaks stay), so scans see only code. */
  static String mask(String text) {
    char[] out = text.toCharArray();
    int i = 0;
    int n = out.length;
    while (i < n) {
      char c = out[i];
      if (c == '/' && i + 1 < n && out[i + 1] == '/') {
        while (i < n && out[i] != '\n') {
          out[i++] = ' ';
        }
      } else if (c == '/' && i + 1 < n && out[i + 1] == '*') {
        out[i++] = ' ';
        out[i++] = ' ';
        while (i < n && !(out[i] == '*' && i + 1 < n && out[i + 1] == '/')) {
          if (out[i] != '\n') {
            out[i] = ' ';
          }
          i++;
        }
        for (int k = 0; k < 2 && i < n; k++) {
          out[i++] = ' ';
        }
      } else if (c == '"' && i + 2 < n && out[i + 1] == '"' && out[i + 2] == '"') {
        for (int k = 0; k < 3; k++) {
          out[i++] = ' ';
        }
        while (i < n && !(out[i] == '"' && i + 2 < n && out[i + 1] == '"' && out[i + 2] == '"')) {
          if (out[i] == '\\' && i + 1 < n) {
            out[i++] = ' ';
          }
          if (out[i] != '\n') {
            out[i] = ' ';
          }
          i++;
        }
        for (int k = 0; k < 3 && i < n; k++) {
          out[i++] = ' ';
        }
      } else if (c == '"' || c == '\'') {
        out[i++] = ' ';
        while (i < n && out[i] != c && out[i] != '\n') {
          if (out[i] == '\\' && i + 1 < n && out[i + 1] != '\n') {
            out[i++] = ' ';
          }
          out[i++] = ' ';
        }
        if (i < n && out[i] == c) {
          out[i++] = ' ';
        }
      } else {
        i++;
      }
    }
    return new String(out);
  }
}
