package org.codirex.asm.domain.gradleassist;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The aliases of a {@code gradle/libs.versions.toml}: what {@code libs.} completes to. An alias
 * such as {@code androidx-core-ktx} is reached as {@code libs.androidx.core.ktx}.
 */
public final class VersionCatalog {

  private static final Pattern SECTION = Pattern.compile("^\\s*\\[([A-Za-z-]+)]\\s*(#.*)?$");
  private static final Pattern ENTRY = Pattern.compile("^\\s*([A-Za-z0-9_.-]+)\\s*=\\s*(.*?)\\s*$");
  private static final Pattern MODULE = Pattern.compile("module\\s*=\\s*\"([^\"]+)\"");
  private static final Pattern GROUP = Pattern.compile("group\\s*=\\s*\"([^\"]+)\"");
  private static final Pattern NAME = Pattern.compile("name\\s*=\\s*\"([^\"]+)\"");
  private static final Pattern ID = Pattern.compile("id\\s*=\\s*\"([^\"]+)\"");
  private static final Pattern STRING = Pattern.compile("^\"([^\"]*)\"");

  /** Accessor path (without the catalog name) to a short description. */
  private final Map<String, String> entries;

  private VersionCatalog(Map<String, String> entries) {
    this.entries = entries;
  }

  public static VersionCatalog empty() {
    return new VersionCatalog(Collections.<String, String>emptyMap());
  }

  public static VersionCatalog parse(String toml) {
    Map<String, String> out = new LinkedHashMap<>();
    String section = "";
    for (String raw : toml.split("\r?\n")) {
      Matcher s = SECTION.matcher(raw);
      if (s.matches()) {
        section = s.group(1);
        continue;
      }
      Matcher e = ENTRY.matcher(raw);
      if (!e.matches() || raw.trim().startsWith("#")) {
        continue;
      }
      String alias = e.group(1).replace('-', '.').replace('_', '.');
      String value = e.group(2);
      switch (section) {
        case "versions":
          out.put("versions." + alias, unquote(value));
          break;
        case "libraries":
          out.put(alias, module(value));
          break;
        case "bundles":
          out.put("bundles." + alias, "bundle");
          break;
        case "plugins":
          out.put("plugins." + alias, pluginId(value));
          break;
        default:
          break;
      }
    }
    return new VersionCatalog(out);
  }

  private static String unquote(String value) {
    Matcher m = STRING.matcher(value);
    return m.find() ? m.group(1) : value;
  }

  private static String module(String value) {
    Matcher q = STRING.matcher(value);
    if (q.find()) {
      return q.group(1);
    }
    Matcher m = MODULE.matcher(value);
    if (m.find()) {
      return m.group(1);
    }
    Matcher g = GROUP.matcher(value);
    Matcher n = NAME.matcher(value);
    return g.find() && n.find() ? g.group(1) + ":" + n.group(1) : "library";
  }

  private static String pluginId(String value) {
    Matcher m = ID.matcher(value);
    return m.find() ? m.group(1) : unquote(value);
  }

  public boolean isEmpty() {
    return entries.isEmpty();
  }

  /** The accessor paths, for example {@code androidx.core.ktx} or {@code plugins.android.application}. */
  public List<String> accessors() {
    return new ArrayList<>(entries.keySet());
  }

  public String describe(String accessor) {
    String d = entries.get(accessor);
    return d == null ? "" : d;
  }
}
