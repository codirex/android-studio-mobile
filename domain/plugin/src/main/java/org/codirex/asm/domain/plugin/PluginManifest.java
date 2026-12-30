package org.codirex.asm.domain.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.codirex.asm.domain.lsp.Json;
import org.codirex.asm.domain.lsp.JsonException;

/**
 * The {@code plugin.json} at the root of a plugin package (ADR-0049). Parsing is strict about what
 * the host relies on (the id, the version, the entry class, the permissions and the paths) and
 * ignores fields it does not know, so a newer plugin can still describe itself.
 */
public final class PluginManifest {

  /** The version of the plugin API this build of the IDE offers. A plugin needing more is refused. */
  public static final int API_VERSION = 1;

  static final int MAX_BYTES = 64 * 1024;
  private static final Pattern ID = Pattern.compile("[a-z][a-z0-9]*(?:\\.[a-z][a-z0-9_]*)+");
  private static final Pattern CLASS_NAME = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*(?:\\.[A-Za-z_$][A-Za-z0-9_$]*)*");

  private final String id;
  private final String name;
  private final PluginVersion version;
  private final int minApi;
  private final String description;
  private final String author;
  private final String entry;
  private final String icon;
  private final String resources;
  private final Set<PluginPermission> permissions;
  private final List<String> grammars;
  private final List<String> themes;
  private final List<String> templates;
  private final List<PluginSetting> settings;
  private final List<PluginLanguageServer> languageServers;

  private PluginManifest(
      String id,
      String name,
      PluginVersion version,
      int minApi,
      String description,
      String author,
      String entry,
      String icon,
      String resources,
      Set<PluginPermission> permissions,
      List<String> grammars,
      List<String> themes,
      List<String> templates,
      List<PluginSetting> settings,
      List<PluginLanguageServer> languageServers) {
    this.id = id;
    this.name = name;
    this.version = version;
    this.minApi = minApi;
    this.description = description;
    this.author = author;
    this.entry = entry;
    this.icon = icon;
    this.resources = resources;
    this.permissions = Collections.unmodifiableSet(permissions);
    this.grammars = Collections.unmodifiableList(grammars);
    this.themes = Collections.unmodifiableList(themes);
    this.templates = Collections.unmodifiableList(templates);
    this.settings = Collections.unmodifiableList(settings);
    this.languageServers = Collections.unmodifiableList(languageServers);
  }

  /** Reads a manifest. {@code entry} may be empty for a plugin that only carries data. */
  public static PluginManifest parse(String json) throws PluginException {
    if (json == null || json.length() > MAX_BYTES) {
      throw new PluginException("plugin.json is missing or larger than " + MAX_BYTES + " characters");
    }
    Object root;
    try {
      root = Json.parse(json);
    } catch (JsonException e) {
      throw new PluginException("plugin.json is not valid JSON: " + e.getMessage(), e);
    }
    if (!(root instanceof Map)) {
      throw new PluginException("plugin.json must be a JSON object");
    }
    Map<?, ?> map = (Map<?, ?>) root;

    String id = text(map, "id", true, 100);
    if (!ID.matcher(id).matches()) {
      throw new PluginException("id must look like com.example.name (lower case): " + id);
    }
    String name = text(map, "name", true, 80);
    PluginVersion version = PluginVersion.parse(text(map, "version", true, 40));
    int minApi = number(map, "minApi", 1);
    if (minApi < 1) {
      throw new PluginException("minApi must be 1 or more");
    }
    String entry = text(map, "entry", false, 200);
    if (!entry.isEmpty() && !CLASS_NAME.matcher(entry).matches()) {
      throw new PluginException("entry is not a class name: " + entry);
    }

    String icon = text(map, "icon", false, 200);
    if (!icon.isEmpty()) {
      String lower = icon.toLowerCase(java.util.Locale.ROOT);
      if (!isSafeRelativePath(icon) || icon.endsWith("/")) {
        throw new PluginException("icon is not a file inside the plugin: " + icon);
      }
      if (!(lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".jpg")
          || lower.endsWith(".jpeg"))) {
        throw new PluginException("icon must be a PNG, WebP or JPEG file: " + icon);
      }
    }

    String resources = text(map, "resources", false, 200);
    if (!resources.isEmpty()
        && (!isSafeRelativePath(resources)
            || resources.endsWith("/")
            || !resources.toLowerCase(java.util.Locale.ROOT).endsWith(".apk"))) {
      throw new PluginException("resources is not an .apk file inside the plugin: " + resources);
    }

    Set<PluginPermission> permissions = EnumSet.noneOf(PluginPermission.class);
    for (String name2 : strings(map, "permissions", 40, 40)) {
      PluginPermission permission = PluginPermission.forId(name2);
      if (permission == null) {
        throw new PluginException("unknown permission: " + name2);
      }
      permissions.add(permission);
    }

    List<String> grammars = new ArrayList<>();
    List<String> themes = new ArrayList<>();
    List<String> templates = new ArrayList<>();
    List<PluginLanguageServer> languageServers = new ArrayList<>();
    Object provides = map.get("provides");
    if (provides != null) {
      if (!(provides instanceof Map)) {
        throw new PluginException("provides must be an object");
      }
      Map<?, ?> p = (Map<?, ?>) provides;
      grammars.addAll(paths(p, "grammars"));
      themes.addAll(paths(p, "themes"));
      templates.addAll(paths(p, "templates"));
      Object servers = p.get("languageServers");
      if (servers != null) {
        if (!(servers instanceof List) || ((List<?>) servers).size() > 8) {
          throw new PluginException("languageServers must be a list of at most 8 entries");
        }
        Set<String> ids = new java.util.HashSet<>();
        for (Object item : (List<?>) servers) {
          if (!(item instanceof Map)) {
            throw new PluginException("each language server must be an object");
          }
          PluginLanguageServer server = PluginLanguageServer.parse((Map<?, ?>) item);
          if (!ids.add(server.id())) {
            throw new PluginException("two language servers share the id " + server.id());
          }
          languageServers.add(server);
        }
      }
    }
    if (!grammars.isEmpty() && !permissions.contains(PluginPermission.LANGUAGES)) {
      throw new PluginException("grammars need the 'languages' permission");
    }
    if (!themes.isEmpty() && !permissions.contains(PluginPermission.THEMES)) {
      throw new PluginException("themes need the 'themes' permission");
    }
    if (!templates.isEmpty() && !permissions.contains(PluginPermission.TEMPLATES)) {
      throw new PluginException("templates need the 'templates' permission");
    }
    if (!languageServers.isEmpty() && !permissions.contains(PluginPermission.LANGUAGE_SERVERS)) {
      throw new PluginException("languageServers need the 'language-servers' permission");
    }
    List<PluginSetting> settings = new ArrayList<>();
    Object rawSettings = map.get("settings");
    if (rawSettings != null) {
      if (!(rawSettings instanceof List)) {
        throw new PluginException("settings must be a list");
      }
      List<?> list = (List<?>) rawSettings;
      if (list.size() > PluginSetting.MAX_COUNT) {
        throw new PluginException("settings has more than " + PluginSetting.MAX_COUNT + " entries");
      }
      Set<String> keys = new java.util.HashSet<>();
      for (Object item : list) {
        if (!(item instanceof Map)) {
          throw new PluginException("each setting must be an object");
        }
        PluginSetting setting = PluginSetting.parse((Map<?, ?>) item);
        if (!keys.add(setting.key())) {
          throw new PluginException("two settings share the key " + setting.key());
        }
        settings.add(setting);
      }
      if (!settings.isEmpty() && !permissions.contains(PluginPermission.SETTINGS)) {
        throw new PluginException("settings need the 'settings' permission");
      }
    }
    return new PluginManifest(
        id,
        name,
        version,
        minApi,
        text(map, "description", false, 500),
        text(map, "author", false, 120),
        entry,
        icon,
        resources,
        permissions,
        grammars,
        themes,
        templates,
        settings,
        languageServers);
  }

  private static String text(Map<?, ?> map, String key, boolean required, int max)
      throws PluginException {
    Object value = map.get(key);
    if (value == null) {
      if (required) {
        throw new PluginException("plugin.json has no '" + key + "'");
      }
      return "";
    }
    if (!(value instanceof String)) {
      throw new PluginException("'" + key + "' must be text");
    }
    String text = ((String) value).trim();
    if (required && text.isEmpty()) {
      throw new PluginException("'" + key + "' is empty");
    }
    if (text.length() > max) {
      throw new PluginException("'" + key + "' is longer than " + max + " characters");
    }
    return text;
  }

  private static int number(Map<?, ?> map, String key, int fallback) throws PluginException {
    Object value = map.get(key);
    if (value == null) {
      return fallback;
    }
    if (!(value instanceof Number) || ((Number) value).doubleValue() != ((Number) value).intValue()) {
      throw new PluginException("'" + key + "' must be a whole number");
    }
    return ((Number) value).intValue();
  }

  private static List<String> strings(Map<?, ?> map, String key, int maxItems, int maxLength)
      throws PluginException {
    Object value = map.get(key);
    List<String> result = new ArrayList<>();
    if (value == null) {
      return result;
    }
    if (!(value instanceof List)) {
      throw new PluginException("'" + key + "' must be a list");
    }
    List<?> list = (List<?>) value;
    if (list.size() > maxItems) {
      throw new PluginException("'" + key + "' has more than " + maxItems + " entries");
    }
    for (Object item : list) {
      if (!(item instanceof String) || ((String) item).length() > maxLength) {
        throw new PluginException("'" + key + "' must hold short text entries");
      }
      result.add((String) item);
    }
    return result;
  }

  private static List<String> paths(Map<?, ?> map, String key) throws PluginException {
    List<String> result = strings(map, key, 100, 200);
    for (String path : result) {
      if (!isSafeRelativePath(path)) {
        throw new PluginException("not a path inside the plugin: " + path);
      }
    }
    return result;
  }

  /** A path that stays inside the package: relative, no {@code ..}, no backslash, no empty part. */
  public static boolean isSafeRelativePath(String path) {
    if (path == null || path.isEmpty() || path.startsWith("/") || path.indexOf('\\') >= 0
        || path.indexOf('\0') >= 0) {
      return false;
    }
    for (String part : path.split("/", -1)) {
      if (part.isEmpty() || part.equals(".") || part.equals("..")) {
        // A trailing slash (a folder) leaves one empty last part; allow only that.
        if (part.isEmpty() && path.endsWith("/") && path.indexOf("//") < 0) {
          continue;
        }
        return false;
      }
    }
    return true;
  }

  public String id() {
    return id;
  }

  public String name() {
    return name;
  }

  public PluginVersion version() {
    return version;
  }

  public int minApi() {
    return minApi;
  }

  public String description() {
    return description;
  }

  public String author() {
    return author;
  }

  /** The class that starts the plugin, or empty for a plugin that only carries data. */
  public String entry() {
    return entry;
  }

  /** The icon's path inside the package, or empty when the plugin has none. */
  public String icon() {
    return icon;
  }

  /**
   * The plugin's own resources (layouts, drawables, strings), an APK inside the package, or empty
   * when it has none.
   */
  public String resources() {
    return resources;
  }

  public Set<PluginPermission> permissions() {
    return permissions;
  }

  public List<String> grammars() {
    return grammars;
  }

  public List<String> themes() {
    return themes;
  }

  public List<String> templates() {
    return templates;
  }

  public List<PluginLanguageServer> languageServers() {
    return languageServers;
  }

  /** The lines of the plugin's settings page, or none. */
  public List<PluginSetting> settings() {
    return settings;
  }

  /** Whether this build of the IDE offers the API the plugin needs. */
  public boolean isCompatible() {
    return minApi <= API_VERSION;
  }

  /** The permissions that must be shown first when the plugin is installed. */
  public List<PluginPermission> riskyPermissions() {
    List<PluginPermission> risky = new ArrayList<>();
    for (PluginPermission permission : permissions) {
      if (permission.risky()) {
        risky.add(permission);
      }
    }
    return risky;
  }
}
