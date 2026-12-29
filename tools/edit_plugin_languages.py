#!/usr/bin/env python3
"""One-off: adds the plugin languages (T-014)."""
from pathlib import Path


def sub(path, old, new):
    text = Path(path).read_text()
    assert text.count(old) == 1, (path, old, text.count(old))
    Path(path).write_text(text.replace(old, new))


def new(path, text):
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    Path(path).write_text(text)


D = 'domain/editor/src/main/java/org/codirex/asm/domain/editor/'
new(D + 'AddedLanguage.java', '''package org.codirex.asm.domain.editor;

import java.util.List;
import java.util.Locale;

/** A language that does not ship with the IDE: a TextMate grammar and the extensions it is for. */
public final class AddedLanguage {

  private final String id;
  private final String scope;
  private final List<String> extensions;
  private final String grammar;

  public AddedLanguage(String id, String scope, List<String> extensions, String grammar) {
    this.id = id;
    this.scope = scope;
    this.extensions = extensions;
    this.grammar = grammar;
  }

  public String id() {
    return id;
  }

  public String scope() {
    return scope;
  }

  /** The grammar in JSON. */
  public String grammar() {
    return grammar;
  }

  /** The first language for the file at {@code path}, or null. Built-in languages come first. */
  public static AddedLanguage forPath(List<AddedLanguage> languages, String path) {
    if (path == null || SourceLanguage.forPath(path) != SourceLanguage.PLAIN) {
      return null;
    }
    String name = path.substring(path.lastIndexOf('/') + 1);
    int dot = name.lastIndexOf('.');
    if (dot <= 0) {
      return null;
    }
    String extension = name.substring(dot + 1).toLowerCase(Locale.ROOT);
    for (AddedLanguage language : languages) {
      if (language.extensions.contains(extension)) {
        return language;
      }
    }
    return null;
  }
}
''')
new(D + 'AddedLanguages.java', '''package org.codirex.asm.domain.editor;

import java.util.List;

/** The languages added to the editor. Reads files, so call it off the main thread. */
public interface AddedLanguages {
  List<AddedLanguage> languages();
}
''')

P = 'data/plugin/src/main/java/org/codirex/asm/data/plugin/'
new(P + 'PluginLanguages.java', '''package org.codirex.asm.data.plugin;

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
          plugin.manifest().id() + "/" + path, (String) scope, names, grammar);
    } catch (IOException | JsonException | RuntimeException damaged) {
      return null;
    }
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
''')
new('data/plugin/src/test/java/org/codirex/asm/data/plugin/PluginLanguagesTest.java', '''package org.codirex.asm.data.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import org.codirex.asm.domain.editor.AddedLanguage;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PluginLanguagesTest {

  @Rule public final TemporaryFolder temporary = new TemporaryFolder();

  private static void write(File file, String text) throws IOException {
    file.getParentFile().mkdirs();
    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
  }

  private List<AddedLanguage> install(String scope) throws IOException {
    File root = temporary.newFolder();
    File plugin = new File(root, "com.example.l");
    write(
        new File(plugin, "plugin.json"),
        "{\\"id\\":\\"com.example.l\\",\\"name\\":\\"L\\",\\"version\\":\\"1.0.0\\","
            + "\\"permissions\\":[\\"languages\\"],\\"provides\\":{\\"grammars\\":[\\"l/a.json\\"]}}");
    write(new File(plugin, "state.properties"), "permissions=languages\\n");
    write(
        new File(plugin, "l/a.json"),
        "{\\"scope\\":\\"" + scope + "\\",\\"extensions\\":[\\"hello\\"],\\"grammar\\":\\"l/g.json\\"}");
    write(new File(plugin, "l/g.json"), "{\\"scopeName\\":\\"" + scope + "\\",\\"patterns\\":[]}");
    return new PluginLanguages(new PluginStore(root)).languages();
  }

  @Test
  public void offersTheLanguageForItsExtensionOnly() throws IOException {
    List<AddedLanguage> languages = install("source.hello");

    assertEquals(1, languages.size());
    assertNotNull(AddedLanguage.forPath(languages, "a/b.HELLO"));
    assertNull(AddedLanguage.forPath(languages, "a/b.java"));
    assertNull(AddedLanguage.forPath(languages, ".hello"));
  }

  @Test
  public void refusesABuiltInScope() throws IOException {
    assertTrue(install("source.java").isEmpty());
  }
}
''')

new('app/src/main/java/org/codirex/asm/PluginLanguagesModule.java', '''package org.codirex.asm;

import android.content.Context;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;
import java.io.File;
import org.codirex.asm.data.plugin.PluginLanguages;
import org.codirex.asm.data.plugin.PluginStore;
import org.codirex.asm.domain.editor.AddedLanguages;

/** Offers the languages of the installed plugins to the editor (ADR-0049). */
@Module
@InstallIn(SingletonComponent.class)
abstract class PluginLanguagesModule {

  @Provides
  static AddedLanguages provideAddedLanguages(@ApplicationContext Context context) {
    return new PluginLanguages(new PluginStore(new File(context.getFilesDir(), "plugins")));
  }
}
''')

E = 'feature/editor/src/main/java/org/codirex/asm/feature/editor/'
T = E + 'TextMateSetup.java'
sub(T, 'import io.github.rosemoe.sora.langs.textmate.registry.model.ThemeModel;\n', '''import io.github.rosemoe.sora.langs.textmate.registry.model.DefaultGrammarDefinition;
import io.github.rosemoe.sora.langs.textmate.registry.model.ThemeModel;
''')
sub(T, 'import org.codirex.asm.domain.editor.EditorTheme;\n', '''import org.codirex.asm.domain.editor.AddedLanguage;
import org.codirex.asm.domain.editor.EditorTheme;
''')
sub(T, 'import org.eclipse.tm4e.core.registry.IThemeSource;\n', '''import org.eclipse.tm4e.core.registry.IGrammarSource;
import org.eclipse.tm4e.core.registry.IThemeSource;
''')
sub(T, '  /** The Sora language of {@code language}', '''  /** The Sora language of an added grammar, or null (plain text) if Sora rejects it. */
  @Nullable
  static Language languageFor(AddedLanguage language) {
    if (!ready) {
      return null;
    }
    try {
      InputStream in =
          new ByteArrayInputStream(language.grammar().getBytes(StandardCharsets.UTF_8));
      GrammarRegistry.getInstance()
          .loadGrammar(
              DefaultGrammarDefinition.withGrammarSource(
                  IGrammarSource.fromInputStream(in, "grammar.json", StandardCharsets.UTF_8),
                  language.id(),
                  language.scope()));
      return TextMateLanguage.create(language.scope(), true);
    } catch (Exception | LinkageError e) {
      Log.e(TAG, "The language " + language.id() + " could not be used", e);
      return null;
    }
  }

  /** The Sora language of {@code language}''')

V = E + 'EditorViewModel.java'
sub(V, 'import org.codirex.asm.domain.editor.AddedEditorThemes;\n', '''import org.codirex.asm.domain.editor.AddedEditorThemes;
import org.codirex.asm.domain.editor.AddedLanguage;
import org.codirex.asm.domain.editor.AddedLanguages;
''')
sub(V, '  private final AddedEditorThemes themes;\n', '''  private final AddedEditorThemes themes;
  private final AddedLanguages languages;
''')
sub(V, '      AddedEditorThemes themes,\n', '''      AddedEditorThemes themes,
      AddedLanguages languages,
''')
sub(V, '    this.themes = themes;\n', '''    this.themes = themes;
    this.languages = languages;
''')
sub(V, '  LiveData<EditorState> state() {', '''  /** Reads the added languages; {@code onLoaded} is not called if that fails. */
  void loadLanguages(Consumer<List<AddedLanguage>> onLoaded) {
    this.<List<AddedLanguage>>runAsync(
        checkpoint -> languages.languages(),
        outcome -> {
          if (outcome.isSuccess()) {
            onLoaded.accept(outcome.valueOrNull());
          }
        });
  }

  LiveData<EditorState> state() {''')

F = E + 'EditorFragment.java'
sub(F, 'import org.codirex.asm.domain.editor.SourceLanguage;\n', '''import org.codirex.asm.domain.editor.AddedLanguage;
import org.codirex.asm.domain.editor.SourceLanguage;
''')
sub(F, '  private SourceLanguage appliedLanguage = SourceLanguage.PLAIN;\n', '''  private SourceLanguage appliedLanguage = SourceLanguage.PLAIN;
  private List<AddedLanguage> addedLanguages = Collections.emptyList();
  private AddedLanguage appliedAdded;
''')
text = Path(F).read_text()
marker = '    applyAddedTheme(view);\n'
assert text.count(marker) == 1
Path(F).write_text(text.replace(marker, marker + '''    appliedAdded = null;
    viewModel.loadLanguages(
        loaded -> {
          if (getView() != view) {
            return;
          }
          addedLanguages = loaded;
          applyAddedLanguage(currentPath);
        });
'''))
sub(F, '''      binding.editor.setEditorLanguage(languageFor(language));
    }
''', '''      binding.editor.setEditorLanguage(languageFor(language));
      appliedAdded = null;
    }
    applyAddedLanguage(state.shownPath());
''')
sub(F, '''  /**
   * The Sora language for a source language; null''', '''  /** Highlights a file no built-in language knows with a plugin's grammar, if one claims it. */
  private void applyAddedLanguage(@Nullable String path) {
    AddedLanguage added = AddedLanguage.forPath(addedLanguages, path);
    if (added == appliedAdded) {
      return;
    }
    appliedAdded = added;
    binding.editor.setEditorLanguage(
        added != null && TextMateSetup.ensure(requireContext())
            ? TextMateSetup.languageFor(added)
            : null);
  }

  /**
   * The Sora language for a source language; null''')

S = 'samples/hello-plugin/plugin/'
new(S + 'languages/hello.json', '{ "scope": "source.hello", "extensions": ["hello"], "grammar": "languages/hello.tmLanguage.json" }\n')
new(S + 'languages/hello.tmLanguage.json', '''{
  "scopeName": "source.hello",
  "patterns": [
    { "match": "#.*$", "name": "comment.line.number-sign.hello" },
    { "match": "\\\\b(hello|bye)\\\\b", "name": "keyword.control.hello" },
    { "match": "\\"[^\\"]*\\"", "name": "string.quoted.double.hello" }
  ]
}
''')
M = S + 'plugin.json'
sub(M, '"version": "1.2.0"', '"version": "1.3.0"')
sub(M, 'a project template and an editor theme.', 'a project template, an editor theme and a language.')
sub(M, '"templates", "themes"]', '"templates", "themes", "languages"]')
sub(M, '"themes": ["themes/hello-dark.json"] }', '"themes": ["themes/hello-dark.json"], "grammars": ["languages/hello.json"] }')

G = S + 'build.gradle.kts'
sub(G, '    @get:OutputFile\n', '    @get:InputDirectory\n    abstract val languages: DirectoryProperty\n\n    @get:OutputFile\n')
sub(G, '            zip.putNextEntry(ZipEntry("res/plugin.apk"))\n', '''            val languageRoot = languages.get().asFile
            languageRoot.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach {
                zip.putNextEntry(ZipEntry("languages/" + it.relativeTo(languageRoot).invariantSeparatorsPath))
                zip.write(it.readBytes())
                zip.closeEntry()
            }

            zip.putNextEntry(ZipEntry("res/plugin.apk"))
''')
sub(G, '    output.set(', '    languages.set(layout.projectDirectory.dir("languages"))\n    output.set(')

new('docs/plugin-languages.md', '''# Plugin languages

A plugin with the `languages` permission lists descriptor files in `provides.grammars`:

    { "scope": "source.hello", "extensions": ["hello"], "grammar": "languages/hello.tmLanguage.json" }

The grammar is a TextMate grammar in JSON whose `scopeName` equals `scope`. Extensions are lower
case. Files stay under 512 KB. A plugin cannot replace a built-in language or scope. Highlighting
only: completion and diagnostics need a language server (T-015).
''')
sub('docs/plugins.md', 'See [plugin-themes.md](plugin-themes.md)', 'See [plugin-languages.md](plugin-languages.md), [plugin-themes.md](plugin-themes.md)')
