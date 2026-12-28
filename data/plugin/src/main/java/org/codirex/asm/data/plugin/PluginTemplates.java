package org.codirex.asm.data.plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.codirex.asm.domain.lsp.Json;
import org.codirex.asm.domain.lsp.JsonException;
import org.codirex.asm.domain.plugin.PluginPermission;
import org.codirex.asm.domain.project.ProjectType;
import org.codirex.asm.domain.template.AddedTemplates;
import org.codirex.asm.domain.template.Template;
import org.codirex.asm.domain.template.TemplateException;
import org.codirex.asm.domain.template.TemplateFile;
import org.codirex.asm.domain.template.TemplateValidator;

/**
 * The templates of the enabled plugins that were allowed to add them (ADR-0049). A template is a
 * folder with {@code template.json} (name, type, defaults) and {@code files/}, whose tree is what a
 * new project gets. A template that is damaged or breaks {@link TemplateValidator} is left out.
 *
 * <p>Every call reads the disk; call it from a background job.
 */
public final class PluginTemplates implements AddedTemplates {

  private static final String DESCRIPTION = "template.json";
  private static final String FILES = "files";
  private static final int MAX_DEPTH = 32;

  private final PluginStore store;

  public PluginTemplates(PluginStore store) {
    this.store = store;
  }

  @Override
  public List<Template> templatesFor(ProjectType type) {
    List<Template> result = new ArrayList<>();
    for (InstalledPlugin plugin : store.installed()) {
      if (!plugin.enabled() || !plugin.allows(PluginPermission.TEMPLATES)) {
        continue;
      }
      for (String path : plugin.manifest().templates()) {
        Template template = read(plugin, path);
        if (template != null && template.type() == type) {
          result.add(template);
        }
      }
    }
    return result;
  }

  private static Template read(InstalledPlugin plugin, String path) {
    File folder = new File(plugin.directory(), path);
    try {
      Object root = Json.parse(text(new File(folder, DESCRIPTION), TemplateValidator.MAX_TOTAL_CHARACTERS));
      if (!(root instanceof Map)) {
        return null;
      }
      Map<?, ?> map = (Map<?, ?>) root;
      Object name = map.get("name");
      Object type = map.get("type");
      if (!(name instanceof String) || !(type instanceof String)) {
        return null;
      }
      Map<String, String> defaults = new LinkedHashMap<>();
      Object values = map.get("defaults");
      if (values instanceof Map) {
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) values).entrySet()) {
          if (!(entry.getValue() instanceof String)) {
            return null;
          }
          defaults.put(String.valueOf(entry.getKey()), (String) entry.getValue());
        }
      }
      List<TemplateFile> files = new ArrayList<>();
      if (!collect(new File(folder, FILES), "", 0, TemplateValidator.MAX_TOTAL_CHARACTERS, files)) {
        return null;
      }
      // Stable across restarts, within the id rules, and never a "custom-" id.
      String key = plugin.manifest().id() + "/" + path;
      String id = "plugin." + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
      Template template =
          new Template(id, (String) name, ProjectType.fromId((String) type), defaults, files);
      TemplateValidator.validate(template);
      return template;
    } catch (IOException | JsonException | TemplateException | RuntimeException damaged) {
      return null;
    }
  }

  /**
   * Adds the files below {@code folder}, in name order. False if the tree is too deep, has too many
   * files or is larger than {@code budget} characters; reading stops there.
   */
  private static boolean collect(
      File folder, String prefix, int depth, int budget, List<TemplateFile> into)
      throws IOException {
    File[] children = folder.listFiles();
    if (children == null || depth > MAX_DEPTH) {
      return false;
    }
    Arrays.sort(children);
    for (File child : children) {
      String path = prefix + child.getName();
      if (child.isDirectory()) {
        if (!collect(child, path + "/", depth + 1, budget, into)) {
          return false;
        }
      } else if (into.size() >= TemplateValidator.MAX_FILES) {
        return false;
      } else {
        int left = budget - used(into) - path.length();
        if (left < 0) {
          return false;
        }
        into.add(new TemplateFile(path, text(child, left)));
      }
    }
    return true;
  }

  private static int used(List<TemplateFile> files) {
    int characters = 0;
    for (TemplateFile file : files) {
      characters += file.path().length() + file.content().length();
    }
    return characters;
  }

  /** Reads strict UTF-8, at most {@code limit} characters: a binary file must not pass. */
  private static String text(File file, int limit) throws IOException {
    StringBuilder out = new StringBuilder();
    try (Reader reader =
        new InputStreamReader(
            Files.newInputStream(file.toPath()), StandardCharsets.UTF_8.newDecoder())) {
      char[] buffer = new char[8 * 1024];
      int n;
      while ((n = reader.read(buffer)) > 0) {
        if (out.length() + n > limit) {
          throw new IOException("too large: " + file.getName());
        }
        out.append(buffer, 0, n);
      }
    }
    return out.toString();
  }
}
