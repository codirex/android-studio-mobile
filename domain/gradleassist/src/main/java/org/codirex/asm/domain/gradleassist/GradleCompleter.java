package org.codirex.asm.domain.gradleassist;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Completion for {@code build.gradle}, {@code settings.gradle} and their Kotlin forms: the blocks
 * and properties of the Android Gradle plugin, dependency configurations, common libraries,
 * plugin ids, {@code libs.} aliases of the version catalog and the usual values.
 */
public final class GradleCompleter {

  /** One proposal: replaces {@code replaceLength} characters before the caret with the text. */
  public static final class Proposal {
    private final String label;
    private final String detail;
    private final String text;
    private final int replaceLength;
    private final int kind;
    private final int caret;

    Proposal(String label, String detail, String text, int replaceLength, int kind, int caret) {
      this.label = label;
      this.detail = detail;
      this.text = text;
      this.replaceLength = replaceLength;
      this.kind = kind;
      this.caret = caret;
    }

    public String label() {
      return label;
    }

    public String detail() {
      return detail;
    }

    public String insertText() {
      return text;
    }

    public int replaceLength() {
      return replaceLength;
    }

    /** The kind of the language server protocol. */
    public int kind() {
      return kind;
    }

    /** Where the caret goes inside the text, or -1 for its end. */
    public int caret() {
      return caret;
    }
  }

  private static final int KIND_FUNCTION = 3;
  private static final int KIND_VARIABLE = 6;
  private static final int KIND_MODULE = 9;
  private static final int KIND_PROPERTY = 10;
  private static final int KIND_VALUE = 12;
  private static final int KIND_FILE = 17;

  private static final int LIMIT = 80;

  private final VersionCatalog catalog;
  private final boolean kotlin;

  public GradleCompleter(VersionCatalog catalog, boolean kotlin) {
    this.catalog = catalog == null ? VersionCatalog.empty() : catalog;
    this.kotlin = kotlin;
  }

  /** Whether the file is a Gradle script this class completes. */
  public static boolean appliesTo(String path) {
    return path != null && (path.endsWith(".gradle") || path.endsWith(".gradle.kts"));
  }

  public List<Proposal> complete(String text, int offset) {
    List<Proposal> out = new ArrayList<>();
    if (offset < 0 || offset > text.length()) {
      return out;
    }
    GradleScan scan = GradleScan.of(text);
    if (scan.inComment(offset)) {
      return out;
    }
    List<String> stack = scan.blocksAt(offset);
    if (scan.inString(offset)) {
      inString(text, scan, offset, stack, out);
    } else {
      inCode(text, scan, offset, stack, out);
    }
    return out.size() > LIMIT ? out.subList(0, LIMIT) : out;
  }

  // ---- strings ------------------------------------------------------------------------------

  private void inString(
      String text, GradleScan scan, int offset, List<String> stack, List<Proposal> out) {
    int start = scan.stringStart(offset);
    String typed = text.substring(start, offset);
    int lineStart = scan.lineStart(start);
    String head = scan.maskedLine(lineStart, start);
    String word = firstWord(head);
    boolean inDependencies = stack.contains("dependencies");
    if (inDependencies && (isConfiguration(word) || head.contains("platform("))) {
      coordinates(typed, out);
    } else if (word.equals("id") && stack.contains("plugins") || head.contains("plugin:")) {
      for (String id : GradleSchema.PLUGINS.keySet()) {
        if (id.toLowerCase(Locale.ROOT).contains(typed.toLowerCase(Locale.ROOT))) {
          out.add(
              new Proposal(id, GradleSchema.PLUGINS.get(id)[0], id, typed.length(), KIND_MODULE, -1));
        }
      }
    } else if (head.contains("getDefaultProguardFile(")) {
      for (String file : new String[] {"proguard-android-optimize.txt", "proguard-android.txt"}) {
        if (file.startsWith(typed)) {
          out.add(new Proposal(file, "Default rules", file, typed.length(), KIND_FILE, -1));
        }
      }
    }
  }

  private static boolean isConfiguration(String word) {
    List<GradleSchema.Member> deps = GradleSchema.membersOf(java.util.Collections.singletonList("dependencies"));
    for (GradleSchema.Member m : deps) {
      if (m.name.equals(word)) {
        return true;
      }
    }
    return word.endsWith("Implementation") || word.endsWith("Api") || word.endsWith("CompileOnly");
  }

  private void coordinates(String typed, List<Proposal> out) {
    String lower = typed.toLowerCase(Locale.ROOT);
    int colons = 0;
    for (int i = 0; i < typed.length(); i++) {
      if (typed.charAt(i) == ':') {
        colons++;
      }
    }
    for (String[] c : GradleSchema.COORDINATES) {
      String ga = c[0] + ":" + c[1];
      if (colons >= 2) {
        // group:artifact:  proposes the version we know for it.
        String head = typed.substring(0, typed.lastIndexOf(':') + 1);
        if (head.equals(ga + ":")) {
          String version = typed.substring(head.length());
          if (c[2].startsWith(version)) {
            out.add(new Proposal(c[2], ga, c[2], version.length(), KIND_VALUE, -1));
          }
        }
      } else if ((ga + ":").toLowerCase(Locale.ROOT).contains(lower)) {
        String full = ga + ":" + c[2];
        out.add(new Proposal(ga, c[2] + " · check for a newer version", full, typed.length(), KIND_VARIABLE, -1));
      }
    }
  }

  // ---- code ---------------------------------------------------------------------------------

  private void inCode(
      String text, GradleScan scan, int offset, List<String> stack, List<Proposal> out) {
    int start = offset;
    while (start > 0 && isWord(text.charAt(start - 1)) && scan.kind[start - 1] == GradleScan.CODE) {
      start--;
    }
    String prefix = text.substring(start, offset);
    int lineStart = scan.lineStart(start);
    String head = scan.maskedLine(lineStart, start);

    if (head.endsWith(".")) {
      dotted(head, prefix, out);
      return;
    }
    String trimmed = head.trim();
    boolean statement = trimmed.isEmpty() || trimmed.endsWith("{") || trimmed.endsWith(";");
    if (statement) {
      statement(text, lineStart, prefix, stack, out);
      return;
    }
    String word = firstWord(head);
    if (stack.contains("dependencies") && isConfiguration(word) && (trimmed.endsWith("(") || trimmed.equals(word))) {
      argument(prefix, out);
      return;
    }
    if (trimmed.endsWith("=") || trimmed.equals(word) || trimmed.endsWith("(")) {
      values(word, prefix, out);
    }
  }

  private static boolean isWord(char c) {
    return Character.isLetterOrDigit(c) || c == '_' || c == '$';
  }

  private static String firstWord(String line) {
    int i = 0;
    while (i < line.length() && Character.isWhitespace(line.charAt(i))) {
      i++;
    }
    int j = i;
    while (j < line.length() && (isWord(line.charAt(j)) || line.charAt(j) == '.')) {
      j++;
    }
    return line.substring(i, j);
  }

  private void statement(String text, int lineStart, String prefix, List<String> stack, List<Proposal> out) {
    List<GradleSchema.Member> members = GradleSchema.membersOf(stack);
    if (members == null) {
      return;
    }
    String indent = indentOf(text, lineStart);
    String unit = indentUnit(text);
    for (GradleSchema.Member m : members) {
      String name = kotlin && m.ktsName != null ? m.ktsName : m.name;
      String lowerPrefix = prefix.toLowerCase(Locale.ROOT);
      if (!name.toLowerCase(Locale.ROOT).startsWith(lowerPrefix)
          && !m.name.toLowerCase(Locale.ROOT).startsWith(lowerPrefix)) {
        continue;
      }
      switch (m.kind) {
        case BLOCK:
          String body = name + " {\n" + indent + unit + "\n" + indent + "}";
          out.add(new Proposal(name, m.detail, body, prefix.length(), KIND_MODULE, name.length() + 3 + indent.length() + unit.length()));
          break;
        case PROPERTY:
          out.add(new Proposal(name, m.detail, name + " = ", prefix.length(), KIND_PROPERTY, -1));
          break;
        case CONFIGURATION:
          out.add(new Proposal(name, m.detail, name + "(\"\")", prefix.length(), KIND_VARIABLE, name.length() + 2));
          break;
        default:
          out.add(new Proposal(name, m.detail, name + "()", prefix.length(), KIND_FUNCTION, name.length() + 1));
          break;
      }
    }
  }

  /** What can follow a configuration: a catalog alias, a project, a platform, files. */
  private void argument(String prefix, List<Proposal> out) {
    String[][] items = {
      {"libs", "Version catalog", "libs."},
      {"project", "A module of this build", "project(\":\")"},
      {"platform", "A BOM", "platform(\"\")"},
      {"files", "Local files", "files(\"\")"},
      {"fileTree", "Local folder", "fileTree(\"libs\")"},
    };
    for (String[] item : items) {
      if (item[0].startsWith(prefix)) {
        int caret = item[2].endsWith(")") ? item[2].length() - 2 : -1;
        out.add(new Proposal(item[0], item[1], item[2], prefix.length(), KIND_VARIABLE, caret));
      }
    }
  }

  private void values(String property, String prefix, List<Proposal> out) {
    List<String> values = GradleSchema.VALUES.get(property);
    if (values == null) {
      if (property.equals("sourceCompatibility") || property.equals("targetCompatibility")) {
        for (String v : GradleSchema.JAVA_VERSIONS) {
          proposeValue("JavaVersion." + v, "", prefix, out);
        }
      }
      return;
    }
    for (String v : values) {
      proposeValue(v, property, prefix, out);
    }
  }

  private void proposeValue(String value, String property, String prefix, List<Proposal> out) {
    if (value.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))) {
      out.add(new Proposal(value, property, value, prefix.length(), KIND_VALUE, -1));
    }
  }

  /** After a dot: {@code libs.…} aliases and the constants of a few classes. */
  private void dotted(String head, String prefix, List<Proposal> out) {
    int end = head.length() - 1; // the dot
    int begin = end;
    while (begin > 0 && (isWord(head.charAt(begin - 1)) || head.charAt(begin - 1) == '.')) {
      begin--;
    }
    String chain = head.substring(begin, end); // e.g. libs.androidx
    if (chain.equals("JavaVersion")) {
      for (String v : GradleSchema.JAVA_VERSIONS) {
        proposeValue(v, "JavaVersion", prefix, out);
      }
      return;
    }
    if (chain.equals("RepositoriesMode")) {
      for (String v : new String[] {"FAIL_ON_PROJECT_REPOS", "PREFER_SETTINGS", "PREFER_PROJECT"}) {
        proposeValue(v, "RepositoriesMode", prefix, out);
      }
      return;
    }
    if (chain.equals("libs") || chain.startsWith("libs.")) {
      String path = chain.length() > 4 ? chain.substring(5) + "." : "";
      Set<String> seen = new LinkedHashSet<>();
      for (String accessor : catalog.accessors()) {
        if (!accessor.startsWith(path)) {
          continue;
        }
        String rest = accessor.substring(path.length());
        int dot = rest.indexOf('.');
        String segment = dot < 0 ? rest : rest.substring(0, dot);
        if (!segment.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)) || !seen.add(segment)) {
          continue;
        }
        String detail = dot < 0 ? catalog.describe(accessor) : "…";
        out.add(new Proposal(segment, detail, segment, prefix.length(), dot < 0 ? KIND_VARIABLE : KIND_MODULE, -1));
      }
    }
  }

  // ---- layout helpers -------------------------------------------------------------------------

  private static String indentOf(String text, int lineStart) {
    int i = lineStart;
    while (i < text.length() && (text.charAt(i) == ' ' || text.charAt(i) == '\t')) {
      i++;
    }
    return text.substring(lineStart, i);
  }

  /** The indentation unit of the file: the first indented line decides, 4 spaces by default. */
  private static String indentUnit(String text) {
    int i = 0;
    while (i < text.length()) {
      int eol = text.indexOf('\n', i);
      if (eol < 0) {
        eol = text.length();
      }
      String line = text.substring(i, eol);
      if (line.startsWith("\t")) {
        return "\t";
      }
      int n = 0;
      while (n < line.length() && line.charAt(n) == ' ') {
        n++;
      }
      if (n > 0 && n < line.length()) {
        return line.substring(0, Math.min(n, 4));
      }
      i = eol + 1;
    }
    return "    ";
  }
}
