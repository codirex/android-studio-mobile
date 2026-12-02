package org.codirex.asm.domain.resmanager;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The value resources of a project (every {@code src/main/res/values*} folder below it): read in
 * one go, grouped by name so that the translations of a string sit together. Scan again to see
 * changes.
 */
public final class ResourceTable {

  /** The types that the manager edits, in the order a list shows them. */
  public static final List<String> TYPES =
      Collections.unmodifiableList(Arrays.asList("string", "color", "dimen", "integer", "bool"));

  private static final List<String> SKIPPED =
      Arrays.asList(".git", ".gradle", ".idea", ".asm", ".cxx", "node_modules", "build");
  private static final int MAX_DEPTH = 8;
  private static final long MAX_FILE = 2_000_000L;
  private static final Pattern COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);
  private static final Pattern ELEMENT =
      Pattern.compile("<(string|color|dimen|integer|bool|item)\\b([^>]*?)(/>|>(.*?)</\\1\\s*>)", Pattern.DOTALL);
  private static final Pattern NAME = Pattern.compile("\\bname\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");
  private static final Pattern TYPE_ATTR = Pattern.compile("\\btype\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')");
  private static final Pattern NOT_TRANSLATABLE = Pattern.compile("\\btranslatable\\s*=\\s*[\"']false[\"']");
  private static final Pattern LOCALE = Pattern.compile("[a-z]{2,3}(-r[A-Z]{2})?");

  /** One name of one type with the entry of each qualifier that declares it. */
  public static final class Row {
    private final String resFolder;
    private final String type;
    private final String name;
    private final Map<String, ResourceEntry> byQualifier = new LinkedHashMap<>();

    Row(String resFolder, String type, String name) {
      this.resFolder = resFolder;
      this.type = type;
      this.name = name;
    }

    public String resFolder() {
      return resFolder;
    }

    public String type() {
      return type;
    }

    public String name() {
      return name;
    }

    /** The entry of the folder {@code values} (qualifier {@code ""}), or null. */
    public ResourceEntry base() {
      return byQualifier.get("");
    }

    public ResourceEntry get(String qualifier) {
      return byQualifier.get(qualifier);
    }

    /** The qualifiers that declare this name, the default first. */
    public List<String> qualifiers() {
      return new ArrayList<>(byQualifier.keySet());
    }

    /** True when the name is translatable, has a default, and lacks some locale of the project. */
    public boolean lacks(ResourceTable table) {
      return !missing(table).isEmpty();
    }

    /** The locales of the project in which this name is not translated yet. */
    public List<String> missing(ResourceTable table) {
      List<String> out = new ArrayList<>();
      ResourceEntry base = base();
      if (base == null || !type.equals("string") || !base.translatable()) {
        return out;
      }
      for (String locale : table.locales(resFolder)) {
        if (!byQualifier.containsKey(locale)) {
          out.add(locale);
        }
      }
      return out;
    }
  }

  private final List<ResourceEntry> entries = new ArrayList<>();
  private final List<Row> rows = new ArrayList<>();
  private final TreeSet<String> folders = new TreeSet<>();
  private final Map<String, TreeSet<String>> localesByFolder = new LinkedHashMap<>();

  private ResourceTable() {}

  /** An empty table. */
  public static ResourceTable empty() {
    return new ResourceTable();
  }

  /** Reads the resources of the project in {@code root}. */
  public static ResourceTable scan(File root) {
    ResourceTable table = new ResourceTable();
    List<File> resources = new ArrayList<>();
    find(root, 0, resources);
    String base = root.getPath();
    for (File res : resources) {
      table.read(base, res);
    }
    table.group();
    return table;
  }

  /** All entries, in file order. */
  public List<ResourceEntry> entries() {
    return Collections.unmodifiableList(entries);
  }

  /** The names grouped across qualifiers, ordered by type and then name. */
  public List<Row> rows() {
    return Collections.unmodifiableList(rows);
  }

  /** The {@code res} folders that were found (relative, with {@code /}). */
  public List<String> resFolders() {
    return new ArrayList<>(folders);
  }

  /** The locales (language qualifiers such as {@code ar} or {@code pt-rBR}) found next to {@code res}. */
  public List<String> locales(String resFolder) {
    TreeSet<String> set = localesByFolder.get(resFolder);
    return set == null ? new ArrayList<String>() : new ArrayList<>(set);
  }

  /** The rows of {@code type} (null for all) whose name or any value contains {@code filter}. */
  public List<Row> filter(String type, String filter) {
    String needle = filter == null ? "" : filter.trim().toLowerCase(java.util.Locale.ROOT);
    List<Row> out = new ArrayList<>();
    for (Row row : rows) {
      if (type != null && !type.equals(row.type)) {
        continue;
      }
      if (needle.isEmpty() || matches(row, needle)) {
        out.add(row);
      }
    }
    return out;
  }

  /** The number of strings that lack a translation in some locale. */
  public int untranslated() {
    int count = 0;
    for (Row row : rows) {
      if (row.lacks(this)) {
        count++;
      }
    }
    return count;
  }

  private static boolean matches(Row row, String needle) {
    if (row.name.toLowerCase(java.util.Locale.ROOT).contains(needle)) {
      return true;
    }
    for (ResourceEntry entry : row.byQualifier.values()) {
      if (entry.value().toLowerCase(java.util.Locale.ROOT).contains(needle)) {
        return true;
      }
    }
    return false;
  }

  private static void find(File dir, int depth, List<File> out) {
    File[] children = dir.listFiles();
    if (children == null || depth > MAX_DEPTH) {
      return;
    }
    Arrays.sort(children);
    for (File child : children) {
      if (!child.isDirectory() || SKIPPED.contains(child.getName())) {
        continue;
      }
      File parent = child.getParentFile();
      if (child.getName().equals("res") && parent != null && parent.getName().equals("main")) {
        out.add(child);
      } else {
        find(child, depth + 1, out);
      }
    }
  }

  private void read(String base, File res) {
    String resRelative = relative(base, res);
    folders.add(resRelative);
    File[] children = res.listFiles();
    if (children == null) {
      return;
    }
    Arrays.sort(children);
    for (File folder : children) {
      String name = folder.getName();
      if (!folder.isDirectory() || !(name.equals("values") || name.startsWith("values-"))) {
        continue;
      }
      String qualifier = name.equals("values") ? "" : name.substring("values-".length());
      if (LOCALE.matcher(qualifier).matches()) {
        TreeSet<String> set = localesByFolder.get(resRelative);
        if (set == null) {
          set = new TreeSet<>();
          localesByFolder.put(resRelative, set);
        }
        set.add(qualifier);
      }
      File[] files = folder.listFiles();
      if (files == null) {
        continue;
      }
      Arrays.sort(files);
      for (File file : files) {
        if (file.isFile() && file.getName().endsWith(".xml") && file.length() <= MAX_FILE) {
          readFile(base, resRelative, qualifier, file);
        }
      }
    }
  }

  private void readFile(String base, String resRelative, String qualifier, File file) {
    String text;
    try {
      text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    } catch (IOException e) {
      return;
    }
    for (Element element : parse(text)) {
      entries.add(
          new ResourceEntry(
              resRelative,
              relative(base, file),
              qualifier,
              element.type,
              element.name,
              ResourceText.read(element.type, element.inner),
              element.inner.indexOf('<') >= 0,
              element.translatable,
              element.line));
    }
  }

  /** One element found in a values file, with its position in the text. */
  static final class Element {
    String type;
    String tag;
    String name;
    String inner;
    boolean translatable;
    int line;
    int start;
    int end;
    int innerStart;
    int innerEnd;
    boolean selfClosing;
  }

  /** Finds the value elements of a values file, skipping comments and unsupported tags. */
  static List<Element> parse(String text) {
    List<int[]> comments = new ArrayList<>();
    Matcher c = COMMENT.matcher(text);
    while (c.find()) {
      comments.add(new int[] {c.start(), c.end()});
    }
    List<Element> out = new ArrayList<>();
    Matcher m = ELEMENT.matcher(text);
    int from = 0;
    while (from <= text.length() && m.find(from)) {
      int comment = commentAt(comments, m.start());
      if (comment >= 0) {
        from = comments.get(comment)[1];
        continue;
      }
      from = m.end();
      String attrs = m.group(2);
      Matcher nm = NAME.matcher(attrs);
      if (!nm.find()) {
        continue;
      }
      String type = m.group(1);
      if (type.equals("item")) {
        Matcher tm = TYPE_ATTR.matcher(attrs);
        if (!tm.find()) {
          continue;
        }
        type = tm.group(1) != null ? tm.group(1) : tm.group(2);
        if (!TYPES.contains(type)) {
          continue;
        }
      }
      Element e = new Element();
      e.type = type;
      e.tag = m.group(1);
      e.name = nm.group(1) != null ? nm.group(1) : nm.group(2);
      e.selfClosing = m.group(3).equals("/>");
      e.inner = e.selfClosing ? "" : m.group(4);
      e.translatable = !NOT_TRANSLATABLE.matcher(attrs).find();
      e.start = m.start();
      e.end = m.end();
      e.innerStart = e.selfClosing ? m.end() : m.start(4);
      e.innerEnd = e.selfClosing ? m.end() : m.end(4);
      e.line = lineOf(text, m.start());
      out.add(e);
    }
    return out;
  }

  private static int commentAt(List<int[]> comments, int offset) {
    for (int i = 0; i < comments.size(); i++) {
      int[] range = comments.get(i);
      if (offset >= range[0] && offset < range[1]) {
        return i;
      }
    }
    return -1;
  }

  static int lineOf(String text, int offset) {
    int line = 1;
    for (int i = 0; i < offset && i < text.length(); i++) {
      if (text.charAt(i) == '\n') {
        line++;
      }
    }
    return line;
  }

  private void group() {
    Map<String, Row> byKey = new LinkedHashMap<>();
    for (ResourceEntry entry : entries) {
      String key = entry.resFolder() + "\n" + entry.type() + "\n" + entry.name();
      Row row = byKey.get(key);
      if (row == null) {
        row = new Row(entry.resFolder(), entry.type(), entry.name());
        byKey.put(key, row);
      }
      if (!row.byQualifier.containsKey(entry.qualifier())) {
        row.byQualifier.put(entry.qualifier(), entry);
      }
    }
    rows.addAll(byKey.values());
    Collections.sort(
        rows,
        (a, b) -> {
          int t = TYPES.indexOf(a.type) - TYPES.indexOf(b.type);
          if (t != 0) {
            return t;
          }
          int f = a.resFolder.compareTo(b.resFolder);
          return f != 0 ? f : a.name.compareToIgnoreCase(b.name);
        });
  }

  private static String relative(String base, File file) {
    String path = file.getPath();
    String rel = path.startsWith(base) ? path.substring(base.length()) : path;
    rel = rel.replace('\\', '/');
    return rel.startsWith("/") ? rel.substring(1) : rel;
  }
}
