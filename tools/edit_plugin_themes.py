#!/usr/bin/env python3
"""One-off: wires the plugin editor themes into existing files (T-013)."""
from pathlib import Path


def sub(path, old, new):
    text = Path(path).read_text()
    assert text.count(old) == 1, (path, old, text.count(old))
    Path(path).write_text(text.replace(old, new))


sub('data/plugin/build.gradle.kts', '    api(project(":domain:template"))\n',
    '    api(project(":domain:template"))\n    api(project(":domain:editor"))\n')

K = 'core/preferences/src/main/java/org/codirex/asm/core/preferences/AsmSettings.java'
sub(K, '  public static final String EDITOR_FONT = "editor_font";\n', '''  public static final String EDITOR_FONT = "editor_font";
  public static final String EDITOR_COLOR_SCHEME = "editor_color_scheme";
  public static final String DEFAULT_COLOR_SCHEME = "default";
''')
sub(K, '  /** {@code jetbrains} (the bundled font)', '''  /** The id of an added editor theme, or {@link #DEFAULT_COLOR_SCHEME} to follow the app theme. */
  public static String editorColorScheme(Context context) {
    return preferences(context).getString(EDITOR_COLOR_SCHEME, DEFAULT_COLOR_SCHEME);
  }

  /** {@code jetbrains} (the bundled font)''')

E = 'feature/editor/src/main/java/org/codirex/asm/feature/editor/'
sub(E + 'TextMateSetup.java', '  /** The Sora language of {@code language}', '''  /** Loads and selects an added theme; false (and the current one stays) if Sora rejects it. */
  static boolean useTheme(EditorTheme theme) {
    // A changed file gets a new name: the registry keeps the first theme it saw under a name.
    String name = theme.id() + "#" + theme.json().hashCode();
    try {
      InputStream in = new ByteArrayInputStream(theme.json().getBytes(StandardCharsets.UTF_8));
      ThemeModel model = new ThemeModel(IThemeSource.fromInputStream(in, "theme.json", null), name);
      model.setDark(theme.dark());
      ThemeRegistry.getInstance().loadTheme(model);
      return ThemeRegistry.getInstance().setTheme(name);
    } catch (Exception | LinkageError e) {
      Log.e(TAG, "The theme " + theme.id() + " could not be used", e);
      return false;
    }
  }

  /** The Sora language of {@code language}''')
sub(E + 'TextMateSetup.java',
    'import io.github.rosemoe.sora.langs.textmate.registry.provider.AssetsFileResolver;\n',
    '''import io.github.rosemoe.sora.langs.textmate.registry.provider.AssetsFileResolver;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.codirex.asm.domain.editor.EditorTheme;
''')

F = E + 'EditorFragment.java'
sub(F, '    CompletionStyle.colors(requireContext(), binding.editor.getColorScheme());\n    CompletionStyle.install(binding.editor);\n',
    '''    CompletionStyle.colors(requireContext(), binding.editor.getColorScheme());
    CompletionStyle.install(binding.editor);
    applyAddedTheme(view);
''')
sub(F, '  /** Applies the editor settings the person chose', '''  /** Replaces the built-in colours with the added theme the person chose, once it was read. */
  private void applyAddedTheme(View shown) {
    String chosen = AsmSettings.editorColorScheme(requireContext());
    if (AsmSettings.DEFAULT_COLOR_SCHEME.equals(chosen) || !TextMateSetup.ensure(requireContext())) {
      return;
    }
    viewModel.loadTheme(
        chosen,
        theme -> {
          // A plugin that was removed leaves no theme: the built-in colours stay.
          if (getView() != shown || theme == null || !TextMateSetup.useTheme(theme)) {
            return;
          }
          binding.editor.setColorScheme(TextMateColorScheme.create(ThemeRegistry.getInstance()));
          CompletionStyle.colors(requireContext(), binding.editor.getColorScheme());
        });
  }

  /** Applies the editor settings the person chose''')

V = E + 'EditorViewModel.java'
sub(V, '      SavedStateHandle arguments,\n      @ApplicationContext Context context) {\n    super(factory);\n',
    '''      SavedStateHandle arguments,
      AddedEditorThemes themes,
      @ApplicationContext Context context) {
    super(factory);
    this.themes = themes;
''')
sub(V, '  private final boolean reopenTabs;\n',
    '  private final boolean reopenTabs;\n  private final AddedEditorThemes themes;\n')
sub(V, '  LiveData<EditorState> state() {', '''  /** Reads the added theme {@code id}; {@code onLoaded} gets null if there is none. */
  void loadTheme(String id, Consumer<EditorTheme> onLoaded) {
    this.<EditorTheme>runAsync(
        checkpoint -> {
          for (EditorTheme theme : themes.themes()) {
            if (theme.id().equals(id)) {
              return theme;
            }
          }
          return null;
        },
        outcome -> onLoaded.accept(outcome.isSuccess() ? outcome.valueOrNull() : null));
  }

  LiveData<EditorState> state() {''')
sub(V, 'import javax.inject.Inject;\n', '''import javax.inject.Inject;
import java.util.function.Consumer;
import org.codirex.asm.domain.editor.AddedEditorThemes;
import org.codirex.asm.domain.editor.EditorTheme;
''')

B = 'feature/settings/build.gradle.kts'
sub(B, '    id("asm.android.library")\n}', '''    id("asm.android.library")
    // EditorSettingsFragment is an @AndroidEntryPoint (ADR-0009).
    alias(libs.plugins.hilt)
}''')
sub(B, '    implementation(project(":core:ui"))\n', '''    implementation(project(":core:ui"))
    implementation(project(":core:concurrency"))
    // The editor page lists the added editor themes.
    implementation(project(":domain:editor"))

    implementation(libs.hilt.android)
    annotationProcessor(libs.hilt.compiler)
''')

sub('feature/settings/src/main/res/xml/prefs_editor.xml', '''        <ListPreference
            app:defaultValue="jetbrains"''', '''        <ListPreference
            app:defaultValue="default"
            app:entries="@array/settings_color_scheme_entries"
            app:entryValues="@array/settings_color_scheme_values"
            app:iconSpaceReserved="false"
            app:key="editor_color_scheme"
            app:title="@string/settings_editor_color_scheme"
            app:useSimpleSummaryProvider="true" />
        <ListPreference
            app:defaultValue="jetbrains"''')

M = 'samples/hello-plugin/plugin/plugin.json'
sub(M, '"version": "1.1.0"', '"version": "1.2.0"')
sub(M, 'a settings page and a project template.', 'a settings page, a project template and an editor theme.')
sub(M, '"settings", "templates"]', '"settings", "templates", "themes"]')
sub(M, '"provides": { "templates": ["templates/hello-java/"] }',
    '"provides": { "templates": ["templates/hello-java/"], "themes": ["themes/hello-dark.json"] }')

G = 'samples/hello-plugin/plugin/build.gradle.kts'
sub(G, '    @get:OutputFile\n', '    @get:InputDirectory\n    abstract val themes: DirectoryProperty\n\n    @get:OutputFile\n')
sub(G, '            zip.putNextEntry(ZipEntry("res/plugin.apk"))\n', '''            val themeRoot = themes.get().asFile
            themeRoot.walkTopDown().filter { it.isFile }.sortedBy { it.path }.forEach {
                zip.putNextEntry(ZipEntry("themes/" + it.relativeTo(themeRoot).invariantSeparatorsPath))
                zip.write(it.readBytes())
                zip.closeEntry()
            }

            zip.putNextEntry(ZipEntry("res/plugin.apk"))
''')
sub(G, '    output.set(', '    themes.set(layout.projectDirectory.dir("themes"))\n    output.set(')

sub('docs/plugins.md', '## Events\n',
    '## Editor themes and project templates\n\nSee [plugin-themes.md](plugin-themes.md) and [plugin-templates.md](plugin-templates.md).\n\n## Events\n')

sub('.ai/coordination/TASKS.md', 'Claimed 2026-12-29. Another session: pull first, do not start themes in parallel',
    'Code on `feat/plugin-themes` (another session took it over at the owner\'s request, 2026-12-29). Unverified until CI and a device')
log = Path('.ai/history/CHANGELOG.md')
log.write_text(log.read_text().rstrip('\n') + '\n\n## 2026-12-29\n- T-013: editor themes from plugins, on `feat/plugin-themes` (unverified until CI).\n')
