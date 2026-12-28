package org.codirex.asm.data.plugin;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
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
      Object root = Json.parse(text(new File(folder, DESCRIPTION)));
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
      if (!collect(new File(folder, FILES), "", files)) {
        return null;
      }
      // Stable across restarts, within the id rules, and never a "custom-" id.
      String key = plugin.manifest().id() + "/" + folder.getName();
      String id = "plugin." + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
      Template template =
          new Template(id, (String) name, ProjectType.fromId((String) type), defaults, files);
      TemplateValidator.validate(template);
      return template;
    } catch (IOException | JsonException | TemplateException | RuntimeException damaged) {
      return null;
    }
  }

  /** Adds the files below {@code folder}, in name order; false if there are too many. */
  private static boolean collect(File folder, String prefix, List<TemplateFile> into)
      throws IOException {
    File[] children = folder.listFiles();
    if (children == null) {
      return false;
    }
    Arrays.sort(children);
    for (File child : children) {
      String path = prefix + child.getName();
      if (child.isDirectory()) {
        if (!collect(child, path + "/", into)) {
          return false;
        }
      } else if (into.size() >= TemplateValidator.MAX_FILES) {
        return false;
      } else {
        into.add(new TemplateFile(path, text(child)));
      }
    }
    return true;
  }

  /** Reads strict UTF-8: a binary file must not reach a project damaged. */
  private static String text(File file) throws IOException {
    if (file.length() > TemplateValidator.MAX_TOTAL_CHARACTERS) {
      throw new IOException("too large: " + file.getName());
    }
    return StandardCharsets.UTF_8
        .newDecoder()
        .decode(ByteBuffer.wrap(Files.readAllBytes(file.toPath())))
        .toString();
  }
}
