package org.codirex.asm.domain.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.codirex.asm.domain.lsp.Json;
import org.codirex.asm.domain.lsp.JsonException;

/**
 * The list of plugins a catalog offers (ADR-0049): a JSON file such as {@code index.json} in a
 * GitHub repository, like the package index of asm-packages. An entry says where the package is
 * and what its SHA-256 must be; the host checks the hash before it installs anything.
 */
public final class PluginIndex {

  /** One downloadable plugin. */
  public static final class Entry {
    private final String id;
    private final String name;
    private final PluginVersion version;
    private final int minApi;
    private final String description;
    private final String author;
    private final String url;
    private final String sha256;
    private final long size;

    private Entry(String id, String name, PluginVersion version, int minApi, String description,
        String author, String url, String sha256, long size) {
      this.id = id;
      this.name = name;
      this.version = version;
      this.minApi = minApi;
      this.description = description;
      this.author = author;
      this.url = url;
      this.sha256 = sha256;
      this.size = size;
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

    /** An https address of the package. */
    public String url() {
      return url;
    }

    /** Lower case hex SHA-256 of the package. */
    public String sha256() {
      return sha256;
    }

    public long size() {
      return size;
    }

    public boolean isCompatible() {
      return minApi <= PluginManifest.API_VERSION;
    }
  }

  private static final int MAX_BYTES = 1024 * 1024;
  private static final int MAX_ENTRIES = 2000;
  private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");
  private static final Pattern ID = Pattern.compile("[a-z][a-z0-9]*(?:\\.[a-z][a-z0-9_]*)+");

  private final List<Entry> entries;

  private PluginIndex(List<Entry> entries) {
    this.entries = Collections.unmodifiableList(entries);
  }

  public List<Entry> entries() {
    return entries;
  }

  /** The newest entry of {@code id}, or null. */
  public Entry find(String id) {
    Entry best = null;
    for (Entry entry : entries) {
      if (entry.id.equals(id) && (best == null || entry.version.compareTo(best.version) > 0)) {
        best = entry;
      }
    }
    return best;
  }

  public static PluginIndex parse(String json) throws PluginException {
    if (json == null || json.length() > MAX_BYTES) {
      throw new PluginException("the index is missing or too large");
    }
    Object root;
    try {
      root = Json.parse(json);
    } catch (JsonException e) {
      throw new PluginException("the index is not valid JSON: " + e.getMessage(), e);
    }
    Object list = root instanceof Map ? ((Map<?, ?>) root).get("plugins") : null;
    if (!(list instanceof List)) {
      throw new PluginException("the index has no 'plugins' list");
    }
    List<?> items = (List<?>) list;
    if (items.size() > MAX_ENTRIES) {
      throw new PluginException("the index lists more than " + MAX_ENTRIES + " plugins");
    }
    List<Entry> entries = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (Object item : items) {
      if (!(item instanceof Map)) {
        throw new PluginException("an index entry is not an object");
      }
      Map<?, ?> m = (Map<?, ?>) item;
      String id = text(m, "id", true);
      if (!ID.matcher(id).matches()) {
        throw new PluginException("bad id in the index: " + id);
      }
      PluginVersion version = PluginVersion.parse(text(m, "version", true));
      if (!seen.add(id + "@" + version)) {
        throw new PluginException("the index lists " + id + " " + version + " twice");
      }
      String url = text(m, "url", true);
      if (!url.startsWith("https://") || url.length() > 500) {
        throw new PluginException("a package address must be an https address: " + url);
      }
      String sha = text(m, "sha256", true).toLowerCase(java.util.Locale.ROOT);
      if (!HASH.matcher(sha).matches()) {
        throw new PluginException("sha256 of " + id + " is not 64 hex digits");
      }
      Object size = m.get("size");
      long bytes = size instanceof Number ? ((Number) size).longValue() : 0;
      Object api = m.get("minApi");
      int minApi = api instanceof Number ? ((Number) api).intValue() : 1;
      entries.add(
          new Entry(
              id,
              text(m, "name", true),
              version,
              minApi,
              text(m, "description", false),
              text(m, "author", false),
              url,
              sha,
              Math.max(bytes, 0)));
    }
    return new PluginIndex(entries);
  }

  private static String text(Map<?, ?> m, String key, boolean required) throws PluginException {
    Object value = m.get(key);
    if (!(value instanceof String) || (required && ((String) value).trim().isEmpty())) {
      if (required) {
        throw new PluginException("an index entry has no '" + key + "'");
      }
      return "";
    }
    String text = ((String) value).trim();
    if (text.length() > 600) {
      throw new PluginException("'" + key + "' is too long in the index");
    }
    return text;
  }
}
