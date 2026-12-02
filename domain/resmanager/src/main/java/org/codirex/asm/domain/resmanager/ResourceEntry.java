package org.codirex.asm.domain.resmanager;

/**
 * One value resource declared in a {@code res/values*} file: its type (string, color, dimen,
 * integer, bool), its name, the qualifier of the folder it is in ({@code ""} for the default,
 * {@code "ar"} for {@code values-ar}), and the text between its tags as the user would type it.
 */
public final class ResourceEntry {

  private final String resFolder;
  private final String file;
  private final String qualifier;
  private final String type;
  private final String name;
  private final String value;
  private final boolean rich;
  private final boolean translatable;
  private final int line;

  ResourceEntry(
      String resFolder,
      String file,
      String qualifier,
      String type,
      String name,
      String value,
      boolean rich,
      boolean translatable,
      int line) {
    this.resFolder = resFolder;
    this.file = file;
    this.qualifier = qualifier;
    this.type = type;
    this.name = name;
    this.value = value;
    this.rich = rich;
    this.translatable = translatable;
    this.line = line;
  }

  /** The {@code res} folder, relative to the project folder, with {@code /} separators. */
  public String resFolder() {
    return resFolder;
  }

  /** The file, relative to the project folder. */
  public String file() {
    return file;
  }

  /** {@code ""} for {@code values}, otherwise what follows {@code values-} in the folder name. */
  public String qualifier() {
    return qualifier;
  }

  public String type() {
    return type;
  }

  public String name() {
    return name;
  }

  /** The value for editing: escapes of Android strings are resolved; markup is kept as written. */
  public String value() {
    return value;
  }

  /** True when the value holds markup (such as {@code <b>}), which is shown and saved as written. */
  public boolean rich() {
    return rich;
  }

  /** False for {@code translatable="false"}. */
  public boolean translatable() {
    return translatable;
  }

  /** The line of the opening tag, starting at 1. */
  public int line() {
    return line;
  }
}
