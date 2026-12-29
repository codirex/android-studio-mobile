package org.codirex.asm.data.plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.codirex.asm.domain.editor.AddedLanguage;
import org.codirex.asm.domain.editor.AddedLanguages;
import org.codirex.asm.domain.lsp.Json;
import org.codirex.asm.domain.lsp.JsonException;
import org.codirex.asm.domain.plugin.PluginLanguageServer;
import org.codirex.asm.domain.plugin.PluginPermission;

/**
 * The languages of the enabled plugins that were allowed to add them (ADR-0049). A language that is
 * damaged, too large, outside its plugin or claims a built-in scope is left out.
 */
public final class PluginLanguages implements AddedLanguages {

  static final int MAX_BYTES = 512 * 1024;

  private static final List<String> BUILT_IN =
      Arrays.asList(
          "source.java", "source.kotlin", "source.groovy", "text.xml", "source.json",
          "text.html.markdown", "text.html.basic", "source.js", "source.css", "source.python",
          "source.shell", "source.ini", "source.yaml", "source.c", "source.cpp",
          "source.cpp.embedded.macro", "source.yaml.1.2", "source.yaml.embedded");

  private final PluginStore store;

  public PluginLanguages(PluginStore store) {
    this.store = store;
  }

  @Override
  public List<AddedLanguage> languages() {
    List<AddedLanguage> result = new ArrayList<>();
    for (InstalledPlugin plugin : store.installed()) {
      if (!plugin.enabled() || !plugin.allows(PluginPermission.LANGUAGES)) {
        continue;
      }
      for (String path : plugin.manifest().grammars()) {
        AddedLanguage language = read(plugin, path);
        if (language != null) {
          result.add(language);
        }
      }
    }
    return result;
  }

  private static AddedLanguage read(InstalledPlugin plugin, String path) {
    try {
      Map<?, ?> descriptor = object(text(inside(plugin, path)));
      Object scope = descriptor.get("scope");
      Object grammarPath = descriptor.get("grammar");
      Object extensions = descriptor.get("extensions");
      if (!(scope instanceof String)
          || !((String) scope).matches("(source|text)([.][a-z0-9_+-]+)+")
          || BUILT_IN.contains(scope)
          || !(grammarPath instanceof String)
          || !(extensions instanceof List)) {
        return null;
      }
      List<String> names = new ArrayList<>();
      for (Object extension : (List<?>) extensions) {
        if (extension instanceof String && ((String) extension).matches("[a-z0-9_+-]{1,16}")) {
          names.add((String) extension);
        }
      }
      String grammar = text(inside(plugin, (String) grammarPath));
      Map<?, ?> map = object(grammar);
      if (names.isEmpty()
          || !scope.equals(map.get("scopeName"))
          || !(map.get("patterns") instanceof List)) {
        return null;
      }
      return new AddedLanguage(
          plugin.manifest().id() + "/" + path,
          (String) scope,
          names,
          grammar,
          serverOf(plugin, (String) scope));
    } catch (IOException | JsonException | RuntimeException damaged) {
      return null;
    }
  }

  private static String serverOf(InstalledPlugin plugin, String scope) {
    if (plugin.allows(PluginPermission.LANGUAGE_SERVERS)) {
      for (PluginLanguageServer server : plugin.manifest().languageServers()) {
        if (server.scope().equals(scope)) {
          return "plugin:" + plugin.manifest().id() + "/" + server.id();
        }
      }
    }
    return null;
  }

  private static Map<?, ?> object(String json) throws IOException, JsonException {
    Object root = Json.parse(json);
    if (!(root instanceof Map)) {
      throw new IOException("not a JSON object");
    }
    return (Map<?, ?>) root;
  }

  private static File inside(InstalledPlugin plugin, String path) throws IOException {
    File file = new File(plugin.directory(), path);
    String root = plugin.directory().getCanonicalPath() + File.separator;
    if (!file.getCanonicalPath().startsWith(root)) {
      throw new IOException("outside the plugin: " + path);
    }
    return file;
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
