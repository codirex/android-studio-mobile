package org.codirex.asm.domain.resmanager;

import org.codirex.asm.domain.common.AtomicFiles;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Changes the values files with the smallest edit: only the text between the tags of one resource
 * is replaced, so comments, order and formatting around it stay. Every method re-reads the file,
 * so a change made in the editor in the meantime is not lost. Each returns the path of the file
 * that was written (relative to the project folder), or null when nothing was changed.
 */
public final class ResourceEditor {

  private static final Pattern VALID_NAME = Pattern.compile("[A-Za-z_][A-Za-z0-9_.]*");

  private ResourceEditor() {}

  /** True when {@code name} may name a resource (a letter or underscore, then word characters and dots). */
  public static boolean validName(String name) {
    return name != null && VALID_NAME.matcher(name).matches();
  }

  /** The file a resource of {@code type} goes to when it is new. */
  public static String fileName(String type) {
    switch (type) {
      case "string":
        return "strings.xml";
      case "color":
        return "colors.xml";
      case "dimen":
        return "dimens.xml";
      case "integer":
        return "integers.xml";
      default:
        return "bools.xml";
    }
  }

  /** Changes the value of {@code entry}. Returns the written file, or null if it was not found. */
  public static String set(File root, ResourceEntry entry, String value) throws IOException {
    File file = new File(root, entry.file());
    String text = read(file);
    for (ResourceTable.Element e : ResourceTable.parse(text)) {
      if (!e.type.equals(entry.type()) || !e.name.equals(entry.name())) {
        continue;
      }
      boolean rich = e.inner.indexOf('<') >= 0;
      String inner = ResourceText.write(entry.type(), value, rich);
      String result;
      if (e.selfClosing) {
        String open = text.substring(e.start, e.end - 2).replaceAll("\\s+$", "");
        result = text.substring(0, e.start) + open + ">" + inner + "</" + e.tag + ">" + text.substring(e.end);
      } else {
        result = text.substring(0, e.innerStart) + inner + text.substring(e.innerEnd);
      }
      write(file, result);
      return entry.file();
    }
    return null;
  }

  /**
   * Adds a resource to {@code values[-qualifier]/<type>s.xml} of {@code resFolder}, creating the file
   * when needed. Returns the written file, or null when that file already declares the name.
   */
  public static String add(
      File root, String resFolder, String qualifier, String type, String name, String value, boolean translatable)
      throws IOException {
    if (!validName(name)) {
      throw new IOException("Invalid name: " + name);
    }
    String relative = resFolder + "/" + (qualifier.isEmpty() ? "values" : "values-" + qualifier) + "/" + fileName(type);
    File file = new File(root, relative);
    String text = file.isFile() ? read(file) : "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n</resources>\n";
    for (ResourceTable.Element e : ResourceTable.parse(text)) {
      if (e.type.equals(type) && e.name.equals(name)) {
        return null;
      }
    }
    String tag = "<" + type + " name=\"" + name + "\"" + (translatable ? "" : " translatable=\"false\"") + ">"
        + ResourceText.write(type, value, false) + "</" + type + ">";
    int close = text.lastIndexOf("</resources>");
    if (close < 0) {
      throw new IOException("No <resources> element in " + relative);
    }
    int lineStart = text.lastIndexOf('\n', close - 1) + 1;
    boolean ownLine = text.substring(lineStart, close).trim().isEmpty();
    String result;
    if (ownLine) {
      result = text.substring(0, lineStart) + "    " + tag + "\n" + text.substring(lineStart);
    } else {
      result = text.substring(0, close) + "\n    " + tag + "\n" + text.substring(close);
    }
    File parent = file.getParentFile();
    if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
      throw new IOException("Cannot create " + parent);
    }
    write(file, result);
    return relative;
  }

  /** Removes {@code entry} with its line. Returns the written file, or null if it was not found. */
  public static String remove(File root, ResourceEntry entry) throws IOException {
    File file = new File(root, entry.file());
    String text = read(file);
    for (ResourceTable.Element e : ResourceTable.parse(text)) {
      if (!e.type.equals(entry.type()) || !e.name.equals(entry.name())) {
        continue;
      }
      int from = e.start;
      int to = e.end;
      int lineStart = text.lastIndexOf('\n', from - 1) + 1;
      int lineEnd = text.indexOf('\n', to);
      if (lineEnd < 0) {
        lineEnd = text.length();
      }
      if (text.substring(lineStart, from).trim().isEmpty() && text.substring(to, lineEnd).trim().isEmpty()) {
        from = lineStart;
        to = Math.min(lineEnd + 1, text.length());
      }
      write(file, text.substring(0, from) + text.substring(to));
      return entry.file();
    }
    return null;
  }

  /** Applies several values of one name: sets the ones that exist, adds the others. */
  public static void apply(
      File root, ResourceTable.Row row, String qualifier, String value, List<String> written) throws IOException {
    ResourceEntry existing = row.get(qualifier);
    String path;
    if (existing != null) {
      path = value.isEmpty() && !qualifier.isEmpty() ? remove(root, existing) : set(root, existing, value);
    } else if (value.isEmpty()) {
      return;
    } else {
      boolean translatable = row.base() == null || row.base().translatable();
      path = add(root, row.resFolder(), qualifier, row.type(), row.name(), value, translatable);
    }
    if (path != null && !written.contains(path)) {
      written.add(path);
    }
  }

  private static String read(File file) throws IOException {
    return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
  }

  private static void write(File file, String text) throws IOException {
    AtomicFiles.write(file, text);
  }
}
