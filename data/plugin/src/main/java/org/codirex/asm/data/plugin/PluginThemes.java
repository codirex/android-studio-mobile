package org.codirex.asm.data.plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.codirex.asm.domain.editor.AddedEditorThemes;
import org.codirex.asm.domain.editor.EditorTheme;
import org.codirex.asm.domain.lsp.Json;
import org.codirex.asm.domain.lsp.JsonException;
import org.codirex.asm.domain.plugin.PluginPermission;

/**
 * The editor themes of the enabled plugins that were allowed to add them (ADR-0049). A theme that is
 * missing, too large or not a TextMate theme is left out.
 */
public final class PluginThemes implements AddedEditorThemes {

  static final int MAX_BYTES = 512 * 1024;

  private final PluginStore store;

  public PluginThemes(PluginStore store) {
    this.store = store;
  }

  @Override
  public List<EditorTheme> themes() {
    List<EditorTheme> result = new ArrayList<>();
    for (InstalledPlugin plugin : store.installed()) {
      if (!plugin.enabled() || !plugin.allows(PluginPermission.THEMES)) {
        continue;
      }
      for (String path : plugin.manifest().themes()) {
        EditorTheme theme = read(plugin, path);
        if (theme != null) {
          result.add(theme);
        }
      }
    }
    return result;
  }

  private static EditorTheme read(InstalledPlugin plugin, String path) {
    File file = new File(plugin.directory(), path);
    try {
      String json = text(file);
      Object root = Json.parse(json);
      if (!(root instanceof Map)) {
        return null;
      }
      Map<?, ?> map = (Map<?, ?>) root;
      // TextMate themes list their rules in "settings", VS Code themes in "tokenColors".
      if (!(map.get("settings") instanceof List) && !(map.get("tokenColors") instanceof List)) {
        return null;
      }
      Object name = map.get("name");
      String label =
          name instanceof String && !((String) name).trim().isEmpty()
              ? ((String) name).trim()
              : file.getName();
      return new EditorTheme(plugin.manifest().id() + "/" + path, label, dark(map), json);
    } catch (IOException | JsonException | RuntimeException damaged) {
      return null;
    }
  }

  /** The "type" of the theme, else how bright its background is; dark if it says neither. */
  private static boolean dark(Map<?, ?> map) {
    Object type = map.get("type");
    if ("light".equals(type)) {
      return false;
    }
    if ("dark".equals(type)) {
      return true;
    }
    Object background = null;
    Object colors = map.get("colors");
    if (colors instanceof Map) {
      background = ((Map<?, ?>) colors).get("editor.background");
    }
    Object rules = map.get("settings");
    if (background == null && rules instanceof List) {
      for (Object rule : (List<?>) rules) {
        if (rule instanceof Map && ((Map<?, ?>) rule).get("scope") == null) {
          Object values = ((Map<?, ?>) rule).get("settings");
          if (values instanceof Map) {
            background = ((Map<?, ?>) values).get("background");
          }
        }
      }
    }
    if (background instanceof String && ((String) background).matches("#[0-9a-fA-F]{6,8}")) {
      int rgb = Integer.parseInt(((String) background).substring(1, 7), 16);
      return ((rgb >> 16) * 299 + ((rgb >> 8) & 0xff) * 587 + (rgb & 0xff) * 114) / 1000 < 128;
    }
    return true;
  }

  /** Strict UTF-8, at most {@link #MAX_BYTES}. */
  private static String text(File file) throws IOException {
    byte[] bytes = new byte[MAX_BYTES + 1];
    int length = 0;
    try (InputStream in = Files.newInputStream(file.toPath())) {
      int n;
      while (length < bytes.length && (n = in.read(bytes, length, bytes.length - length)) > 0) {
        length += n;
      }
    }
    if (length > MAX_BYTES) {
      throw new IOException("too large: " + file.getName());
    }
    return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, 0, length)).toString();
  }
}
