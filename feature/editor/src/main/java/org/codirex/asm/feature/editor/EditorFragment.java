package org.codirex.asm.feature.editor;

import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;
import dagger.hilt.android.AndroidEntryPoint;
import io.github.rosemoe.sora.event.ContentChangeEvent;
import io.github.rosemoe.sora.event.ScrollEvent;
import io.github.rosemoe.sora.event.SelectionChangeEvent;
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticDetail;
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticProvider;
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticRegion;
import io.github.rosemoe.sora.lang.diagnostic.DiagnosticsContainer;
import io.github.rosemoe.sora.lang.Language;
import io.github.rosemoe.sora.langs.textmate.TextMateColorScheme;
import io.github.rosemoe.sora.langs.textmate.registry.ThemeRegistry;
import io.github.rosemoe.sora.widget.component.EditorTextActionWindow;
import io.github.rosemoe.sora.widget.schemes.SchemeDarcula;
import io.github.rosemoe.sora.widget.schemes.SchemeGitHub;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.codirex.asm.core.preferences.AsmSettings;
import org.codirex.asm.domain.editor.AddedLanguage;
import org.codirex.asm.domain.editor.SourceLanguage;
import org.codirex.asm.domain.lsp.Diagnostic;
import org.codirex.asm.domain.lsp.DocumentSymbol;
import org.codirex.asm.domain.lsp.Location;
import org.codirex.asm.domain.lsp.TextEdit;
import org.codirex.asm.domain.lsp.WorkspaceSymbol;
import org.codirex.asm.domain.project.ProjectName;
import org.codirex.asm.domain.xmlassist.AndroidXmlCompleter;
import org.codirex.asm.domain.xmlassist.AttrCatalog;
import org.codirex.asm.domain.xmlassist.ResourceIndex;
import org.codirex.asm.feature.editor.databinding.FragmentEditorBinding;
import org.codirex.asm.feature.editor.databinding.ItemEditorTabBinding;

/**
 * The editor with its tabs. The host calls {@link #open} when the user picks a file. The editor
 * widget shows one document at a time; its text is handed to the view model before every change of
 * tab and when the screen pauses, and saved one second after the last edit.
 */
@AndroidEntryPoint
public final class EditorFragment extends Fragment {

  private static final long SERVER_SYNC_DELAY_MS = 400;
  private static final long RESOURCES_TTL_MS = 5000;

  /** The languages that have a language server (ADR-0031, ADR-0033). */
  private static final String[] LSP_LANGUAGES = {"java", "xml", "kotlin", "cpp"};

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final Runnable autoSave = this::snapshotCurrent;

  private EditorViewModel viewModel;
  private FragmentEditorBinding binding;

  /** The document whose text the editor widget holds, or null. */
  private volatile String currentPath;

  /** The language servers of the project by language id (ADR-0031), empty before the view exists. */
  private final Map<String, JavaLanguageServer> servers = new HashMap<>();

  /** The menu above a selection (copy, paste, definition...), or null before the view exists. */
  private SelectionMenu selectionMenu;

  private File projectDirectory;
  private final Object resourceLock = new Object();
  private ResourceIndex resources;
  private long resourcesAt;
  private final Set<String> installOffered = new HashSet<>();

  /** The diagnostics of the shown document, as the server last said (main thread only). */
  private List<Diagnostic> diagnostics = Collections.emptyList();

  private String diagnosticsUri;
  private final Runnable syncServer = this::syncServerNow;
  private final Runnable lintGradle = this::lintGradleNow;
  private final DiagnosticProvider diagnosticProvider = this::provideDiagnostics;

  private int appliedRevision = -1;
  private SourceLanguage appliedLanguage = SourceLanguage.PLAIN;
  private List<AddedLanguage> addedLanguages = Collections.emptyList();
  private AddedLanguage appliedAdded;
  private List<String> renderedPaths = Collections.emptyList();
  private Set<String> renderedDirty = Collections.emptySet();
  private boolean rendering;

  /** A line to put the cursor on once {@link #pendingPath} is shown (1-based), or 0. */
  private int pendingLine;

  private String pendingPath;

  /** Creates the editor for {@code project}. */
  public static EditorFragment newInstance(ProjectName project) {
    Bundle arguments = new Bundle();
    arguments.putString(EditorViewModel.ARG_PROJECT, project.value());
    EditorFragment fragment = new EditorFragment();
    fragment.setArguments(arguments);
    return fragment;
  }

  /** Opens a file of the project in a tab and shows it. */
  public void open(String relativePath) {
    if (viewModel == null) {
      return;
    }
    snapshotCurrent();
    viewModel.open(relativePath);
  }

  /**
   * Opens a file and puts the cursor on {@code line} (1-based) once its text is shown. A line below
   * 1 only opens the file.
   */
  public void open(String relativePath, int line) {
    if (viewModel == null) {
      return;
    }
    pendingPath = line > 0 ? relativePath : null;
    pendingLine = line;
    open(relativePath);
    // A file that is already shown changes no state, so nothing would render: go to the line now.
    applyPendingLine();
  }

  /** Moves the cursor to the pending line if the file it is for is the one the widget holds. */
  private void applyPendingLine() {
    if (binding == null || pendingPath == null || !pendingPath.equals(currentPath)) {
      return;
    }
    int lines = binding.editor.getText().getLineCount();
    int line = Math.max(0, Math.min(pendingLine - 1, lines - 1));
    pendingPath = null;
    pendingLine = 0;
    binding.editor.setSelection(line, 0);
  }

  /**
   * A file or folder was deleted: closes its tab, and the tabs of the files inside it, without
   * saving them.
   */
  public void closeUnder(String relativePath) {
    if (viewModel == null) {
      return;
    }
    handler.removeCallbacks(autoSave);
    viewModel.discardUnder(relativePath);
    // The pending save of the tab that stays was cancelled above; do it now.
    snapshotCurrent();
  }

  /**
   * A file or folder was renamed: its tab, and the tabs of the files inside it, follow it. Unsaved
   * text is then saved under the new name, not the old one.
   */
  public void renameUnder(String from, String to) {
    if (viewModel == null) {
      return;
    }
    handler.removeCallbacks(autoSave);
    viewModel.renameUnder(from, to);
    snapshotCurrent();
  }

  /** The relative path of the file that is shown, or null when no tab is open. */
  @Nullable
  public String shownFile() {
    return currentPath;
  }

  /** The text on the screen for the shown file, or null when no tab is open. */
  @Nullable
  public String shownText() {
    return binding != null && currentPath != null ? binding.editor.getText().toString() : null;
  }

  /** Replaces the whole text of the shown file (one undo step); nothing happens with no tab open. */
  public void replaceShownText(String text) {
    if (binding != null && currentPath != null && text != null) {
      io.github.rosemoe.sora.text.Content content = binding.editor.getText();
      int last = content.getLineCount() - 1;
      content.replace(0, 0, last, content.getColumnCount(last), text);
    }
  }

  /** A file was changed on disk by another screen (the resources manager): its tab reads it again. */
  public void reloadFromDisk(String relativePath) {
    if (viewModel != null) {
      viewModel.externalChange(relativePath);
    }
  }

  /** Saves the text of the shown file now, so that another screen reads what is on the screen. */
  public void saveNow() {
    if (viewModel != null) {
      snapshotCurrent();
    }
  }

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentEditorBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    viewModel = new ViewModelProvider(this).get(EditorViewModel.class);
    projectDirectory =
        new File(requireContext().getFilesDir(), "projects/" + requireArguments().getString(EditorViewModel.ARG_PROJECT));
    LanguageServerHolder holder = new ViewModelProvider(this).get(LanguageServerHolder.class);
    servers.clear();
    for (final String language : LSP_LANGUAGES) {
      attachServer(holder, language);
    }

    // A new view starts empty, whatever the previous one showed. A new editor widget has no
    // language, which behaves as plain text.
    currentPath = null;
    appliedRevision = -1;
    appliedLanguage = SourceLanguage.PLAIN;
    renderedPaths = Collections.emptyList();
    renderedDirty = Collections.emptySet();

    boolean night =
        (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
            == Configuration.UI_MODE_NIGHT_YES;
    // The TextMate colour scheme follows the theme of the TextMate registry (ADR-0026); without
    // TextMate the editor keeps the built-in schemes and shows plain text.
    if (TextMateSetup.ensure(requireContext())) {
      TextMateSetup.useTheme(night);
      binding.editor.setColorScheme(TextMateColorScheme.create(ThemeRegistry.getInstance()));
    } else {
      binding.editor.setColorScheme(night ? new SchemeDarcula() : new SchemeGitHub());
    }
    CompletionStyle.colors(requireContext(), binding.editor.getColorScheme());
    CompletionStyle.install(binding.editor);
    applyAddedTheme(view);
    appliedAdded = null;
    viewModel.loadLanguages(
        loaded -> {
          if (getView() != view) {
            return;
          }
          addedLanguages = loaded;
          applyAddedLanguage(currentPath);
          JavaLanguageServer server = serverFor(currentPath);
          if (server != null) {
            server.start();
            syncServerNow();
          }
        });
    binding.editor.subscribeAlways(ContentChangeEvent.class, this::onContentChanged);
    binding.syncDismiss.setOnClickListener(v -> binding.syncBar.setVisibility(View.GONE));
    binding.syncNow.setOnClickListener(
        v -> {
          snapshotCurrent();
          binding.syncBar.setVisibility(View.GONE);
          startSync(true);
        });
    binding.editor.registerDiagnosticProvider(diagnosticProvider);
    android.graphics.Typeface mono =
        androidx.core.content.res.ResourcesCompat.getFont(
            requireContext(), org.codirex.asm.core.ui.R.font.jetbrains_mono_regular);
    if (mono != null) {
      binding.editor.setTypefaceText(mono);
    }
    applyEditorSettings();

    binding.showFiles.setOnClickListener(
        v -> ((EditorNavigator) requireActivity()).showFileTree());
    setUpSelectionMenu();
    setUpStatusLine();
    setUpQuickKeys();
    startSync(false);
    binding.tabs.addOnTabSelectedListener(
        new TabLayout.OnTabSelectedListener() {
          @Override
          public void onTabSelected(TabLayout.Tab tab) {
            if (rendering || !(tab.getTag() instanceof String)) {
              return;
            }
            snapshotCurrent();
            viewModel.select((String) tab.getTag());
          }

          @Override
          public void onTabUnselected(TabLayout.Tab tab) {}

          @Override
          public void onTabReselected(TabLayout.Tab tab) {}
        });

    viewModel.state().observe(getViewLifecycleOwner(), this::render);
  }

  @Override
  public void onPause() {
    if (binding != null
        && currentPath != null
        && AsmSettings.flag(requireContext(), AsmSettings.FORMAT_ON_SAVE, false)) {
      formatDocument(true);
    }
    snapshotCurrent();
    super.onPause();
  }

  @Override
  public void onDestroyView() {
    if (analyzer != null) {
      analyzer.close();
      analyzer = null;
    }
    handler.removeCallbacks(autoSave);
    handler.removeCallbacks(syncServer);
    handler.removeCallbacks(lintGradle);
    for (JavaLanguageServer server : servers.values()) {
      server.setListener(null);
    }
    binding.editor.unregisterDiagnosticProvider(diagnosticProvider);
    if (selectionMenu != null) {
      selectionMenu.dismiss();
      selectionMenu = null;
    }
    binding.editor.release();
    binding = null;
    super.onDestroyView();
  }

  private void onContentChanged(ContentChangeEvent event) {
    // Setting the text from the view model is not an edit.
    if (event.getAction() == ContentChangeEvent.ACTION_SET_NEW_TEXT || currentPath == null) {
      return;
    }
    viewModel.onEdited(currentPath);
    if (GradleSync.isInput(currentPath) && AsmSettings.syncAfterEdit(requireContext())) {
      binding.syncBar.setVisibility(View.VISIBLE);
    }
    handler.removeCallbacks(autoSave);
    handler.postDelayed(autoSave, AsmSettings.editorAutoSaveDelayMs(requireContext()));
    if (serverFor(currentPath) != null) {
      handler.removeCallbacks(syncServer);
      handler.postDelayed(syncServer, SERVER_SYNC_DELAY_MS);
    } else if (org.codirex.asm.domain.gradleassist.GradleCompleter.appliesTo(currentPath)) {
      handler.removeCallbacks(lintGradle);
      handler.postDelayed(lintGradle, SERVER_SYNC_DELAY_MS);
    }
  }

  /** Checks the shown Gradle script (brackets, quotes, removed things) and shows the result. */
  private void lintGradleNow() {
    String path = currentPath;
    if (binding == null
        || path == null
        || !org.codirex.asm.domain.gradleassist.GradleCompleter.appliesTo(path)) {
      return;
    }
    onServerDiagnostics(uriOf(path), GradleSupport.check(binding.editor.getText().toString()));
  }

  private static String languageName(@Nullable String language) {
    if (language != null && language.startsWith("plugin:")) {
      return language.substring(language.lastIndexOf('/') + 1);
    }
    return "xml".equals(language)
        ? "XML"
        : "kotlin".equals(language) ? "Kotlin" : "cpp".equals(language) ? "C/C++" : "Java";
  }

  /** The language id of the server for a file, or null if its language has none. */
  @Nullable
  private String lspLanguage(@Nullable String path) {
    if (path == null) {
      return null;
    }
    SourceLanguage language = SourceLanguage.forPath(path);
    if (language == SourceLanguage.PLAIN) {
      AddedLanguage added = AddedLanguage.forPath(addedLanguages, path);
      return added == null ? null : added.server();
    }
    if (language == SourceLanguage.JAVA) {
      return "java";
    }
    android.content.Context context = getContext();
    if ((language == SourceLanguage.C || language == SourceLanguage.CPP)
        && context != null
        && AsmSettings.flag(context, AsmSettings.NATIVE_CLANGD, true)) {
      return "cpp";
    }
    if (language == SourceLanguage.XML) {
      return "xml";
    }
    // Gradle scripts have their own assist (GradleSupport); the Kotlin server would only report
    // the missing Android DSL there.
    if (language == SourceLanguage.KOTLIN
        && !org.codirex.asm.domain.gradleassist.GradleCompleter.appliesTo(path)) {
      return "kotlin";
    }
    return null;
  }

  private JavaLanguageServer attachServer(LanguageServerHolder holder, final String language) {
    JavaLanguageServer server = holder.server(language);
    if (server == null) {
      server =
          new JavaLanguageServer(
              requireContext(),
              projectDirectory,
              workspaceKey(requireArguments().getString(EditorViewModel.ARG_PROJECT)),
              language);
      holder.setServer(language, server);
    }
    servers.put(language, server);
    // The server outlives the view; its reports go to the view that is there now.
    server.setListener(
        new JavaLanguageServer.Listener() {
          @Override
          public void onState(JavaLanguageServer.State state) {
            handler.post(() -> onServerState(language, state));
          }

          @Override
          public void onDiagnostics(String uri, List<Diagnostic> found) {
            handler.post(() -> onServerDiagnostics(uri, found));
          }
        });
    return server;
  }

  /** The server for the language of a file, or null. */
  @Nullable
  private JavaLanguageServer serverFor(@Nullable String path) {
    String language = lspLanguage(path);
    if (language == null) {
      return null;
    }
    JavaLanguageServer server = servers.get(language);
    // A plugin's server is made when a file first needs it.
    if (server == null && language.startsWith("plugin:") && getView() != null) {
      server =
          attachServer(new ViewModelProvider(this).get(LanguageServerHolder.class), language);
    }
    return server;
  }

  private String uriOf(String relativePath) {
    return JavaLanguageServer.uriOf(new File(projectDirectory, relativePath));
  }

  /** A name for the workspace data of jdt.ls: letters, digits, dot, dash and underscore. */
  private static String workspaceKey(String project) {
    return project.replaceAll("[^A-Za-z0-9._-]", "_");
  }

  /** Sends the live text of the shown Java file to the server (a moment after the last edit). */
  private void syncServerNow() {
    String path = currentPath;
    JavaLanguageServer server = serverFor(path);
    if (binding != null && server != null) {
      server.documentChanged(uriOf(path), binding.editor.getText().toString());
    }
  }

  private void onServerState(String language, JavaLanguageServer.State state) {
    if (binding == null) {
      return;
    }
    updateStatus();
    if (state == JavaLanguageServer.State.MISSING
        && language.startsWith("plugin:")
        && installOffered.add(language)) {
      Snackbar.make(
              binding.getRoot(),
              getString(R.string.editor_plugin_server_missing, languageName(language)),
              Snackbar.LENGTH_LONG)
          .show();
    } else if (state == JavaLanguageServer.State.MISSING && installOffered.add(language)) {
      final String pack =
          "xml".equals(language)
              ? "lemminx"
              : "cpp".equals(language) ? "clang" : "kotlin".equals(language) ? "kotlin-ls" : "jdtls";
      Snackbar.make(
              binding.getRoot(),
              "xml".equals(language)
                  ? R.string.editor_xml_server_missing
                  : "cpp".equals(language)
                      ? R.string.editor_cpp_server_missing
                      : "kotlin".equals(language)
                          ? R.string.editor_kotlin_server_missing
                          : R.string.editor_java_server_missing,
              Snackbar.LENGTH_INDEFINITE)
          .setAction(
              R.string.editor_java_server_install,
              v -> ((EditorNavigator) requireActivity()).installPackage(pack))
          .show();
    }
    if (state == JavaLanguageServer.State.READY) {
      syncServerNow();
    }
  }

  private static boolean isNative(String path) {
    SourceLanguage language = SourceLanguage.forPath(path);
    return language == SourceLanguage.C || language == SourceLanguage.CPP;
  }

  /** Tells the host about the problems of a file, wherever it is shown (or not shown at all). */
  private void publishProblems(String uri, List<Diagnostic> found) {
    String prefix = uriOf("");
    String relative = uri.startsWith(prefix) ? uri.substring(prefix.length()) : null;
    if (relative == null || relative.isEmpty() || !(getActivity() instanceof EditorNavigator)) {
      return;
    }
    while (relative.startsWith("/")) {
      relative = relative.substring(1);
    }
    String source =
        relative.endsWith(".xml")
            ? "XML"
            : org.codirex.asm.domain.gradleassist.GradleCompleter.appliesTo(relative)
                ? "Gradle"
                : relative.endsWith(".kt") || relative.endsWith(".kts")
                    ? "Kotlin"
                    : isNative(relative) ? "C/C++" : "Java";
    List<org.codirex.asm.domain.editor.Problem> problems = new ArrayList<>();
    for (Diagnostic d : found) {
      org.codirex.asm.domain.editor.Problem.Severity severity =
          d.severity() == Diagnostic.ERROR
              ? org.codirex.asm.domain.editor.Problem.Severity.ERROR
              : d.severity() == Diagnostic.WARNING
                  ? org.codirex.asm.domain.editor.Problem.Severity.WARNING
                  : org.codirex.asm.domain.editor.Problem.Severity.INFO;
      problems.add(
          new org.codirex.asm.domain.editor.Problem(
              severity, source, relative, d.startLine() + 1, d.startCharacter() + 1, d.message()));
    }
    ((EditorNavigator) getActivity()).reportProblems(relative, problems);
  }

  private void onServerDiagnostics(String uri, List<Diagnostic> found) {
    publishProblems(uri, found);
    if (binding == null || currentPath == null || !uri.equals(uriOf(currentPath))) {
      return;
    }
    diagnosticsUri = uri;
    diagnostics = found;
    binding.editor.invalidateDiagnostics();
  }

  /**
   * Gives the editor the squiggles for the diagnostics of the shown file, each with the server's
   * message for the editor's tooltip.
   */
  private void provideDiagnostics(DiagnosticsContainer container) {
    if (binding == null || diagnostics.isEmpty() || currentPath == null) {
      return;
    }
    if (!uriOf(currentPath).equals(diagnosticsUri)) {
      return;
    }
    io.github.rosemoe.sora.text.Content text = binding.editor.getText();
    List<DiagnosticRegion> regions = new ArrayList<>();
    for (Diagnostic d : diagnostics) {
      if (d.startLine() >= text.getLineCount()) {
        continue;
      }
      int endLine = Math.min(d.endLine(), text.getLineCount() - 1);
      int start = text.getCharIndex(d.startLine(), Math.min(d.startCharacter(), text.getColumnCount(d.startLine())));
      int end = text.getCharIndex(endLine, Math.min(d.endCharacter(), text.getColumnCount(endLine)));
      if (end <= start) {
        end = Math.min(start + 1, text.length());
      }
      short severity =
          d.severity() == Diagnostic.ERROR
              ? DiagnosticRegion.SEVERITY_ERROR
              : d.severity() == Diagnostic.WARNING
                  ? DiagnosticRegion.SEVERITY_WARNING
                  : DiagnosticRegion.SEVERITY_TYPO;
      DiagnosticDetail detail = new DiagnosticDetail(d.message(), null, null, null);
      regions.add(new DiagnosticRegion(start, end, severity, regions.size(), detail));
    }
    container.addDiagnostics(regions);
  }

  /** The problems of the shown file that touch a range (zero based). */
  private List<Diagnostic> diagnosticsIn(int fromLine, int fromColumn, int toLine, int toColumn) {
    List<Diagnostic> hits = new ArrayList<>();
    if (currentPath == null || !uriOf(currentPath).equals(diagnosticsUri)) {
      return hits;
    }
    for (Diagnostic d : diagnostics) {
      if (d.overlaps(fromLine, fromColumn, toLine, toColumn)) {
        hits.add(d);
      }
    }
    return hits;
  }

  /** The popup with the message of the problems at a range and the fixes the server offers. */
  private void openFixes(final int sl, final int sc, final int el, final int ec) {
    final String path = currentPath;
    if (binding == null || path == null) {
      return;
    }
    final List<Diagnostic> hits = diagnosticsIn(sl, sc, el, ec);
    StringBuilder message = new StringBuilder();
    for (Diagnostic d : hits) {
      if (message.length() > 0) {
        message.append("\n\n");
      }
      message.append(d.message());
    }
    final FixesDialog dialog =
        new FixesDialog(
            requireContext(),
            getString(R.string.editor_fixes_title),
            message.toString(),
            getString(R.string.editor_fixes_loading),
            getString(R.string.editor_fixes_none));
    dialog.show();
    final JavaLanguageServer server = serverFor(path);
    if (server == null || server.state() != JavaLanguageServer.State.READY) {
      dialog.setItems(localItems());
      return;
    }
    snapshotCurrent();
    final String text = binding.editor.getText().toString();
    final String uri = uriOf(path);
    new Thread(
            () -> {
              List<org.codirex.asm.domain.lsp.CodeAction> found =
                  server.codeActions(
                      uri, text, sl, sc, el, ec, hits, Collections.<String>emptyList());
              handler.post(
                  () -> {
                    if (binding == null || !dialog.isShowing()) {
                      return;
                    }
                    List<FixesDialog.Item> items = new ArrayList<>();
                    if (found != null) {
                      for (org.codirex.asm.domain.lsp.CodeAction action : found) {
                        items.add(
                            new FixesDialog.Item(
                                action.title(), () -> applyAction(path, text, server, action)));
                      }
                    }
                    items.addAll(localItems());
                    dialog.setItems(items);
                  });
            },
            "java-actions")
        .start();
  }

  /** Runs one action of the server: resolves its edit if needed, then applies it. */
  private void applyAction(
      final String path,
      final String before,
      final JavaLanguageServer server,
      final org.codirex.asm.domain.lsp.CodeAction action) {
    final String uri = uriOf(path);
    new Thread(
            () -> {
              org.codirex.asm.domain.lsp.CodeAction ready =
                  action.needsResolve() ? server.resolve(uri, before, action) : action;
              handler.post(
                  () -> {
                    if (binding == null) {
                      return;
                    }
                    if (ready == null || ready.edit() == null) {
                      say(R.string.editor_java_not_available);
                    } else if (!path.equals(currentPath)
                        || !before.equals(binding.editor.getText().toString())) {
                      say(R.string.editor_java_text_changed);
                    } else {
                      applyEdit(path, ready.edit());
                      Snackbar.make(
                              binding.getRoot(),
                              getString(R.string.editor_fixes_done, action.title()),
                              Snackbar.LENGTH_SHORT)
                          .show();
                    }
                  });
            },
            "java-apply")
        .start();
  }

  /** The quick fixes at the caret (the palette). */
  public void runQuickFix() {
    if (binding == null || currentPath == null) {
      return;
    }
    io.github.rosemoe.sora.text.Cursor cursor = binding.editor.getCursor();
    openFixes(
        cursor.getLeftLine(), cursor.getLeftColumn(), cursor.getRightLine(), cursor.getRightColumn());
  }

  /** Adds, sorts and removes imports (the palette): the "source.organizeImports" action. */
  public void runOrganizeImports() {
    final String path = currentPath;
    final JavaLanguageServer server = serverFor(path);
    if (binding == null
        || path == null
        || server == null
        || server.state() != JavaLanguageServer.State.READY) {
      say(R.string.editor_java_not_available);
      return;
    }
    snapshotCurrent();
    final String text = binding.editor.getText().toString();
    final String uri = uriOf(path);
    final int lastLine = Math.max(0, binding.editor.getText().getLineCount() - 1);
    final int lastColumn = binding.editor.getText().getColumnCount(lastLine);
    new Thread(
            () -> {
              List<org.codirex.asm.domain.lsp.CodeAction> found =
                  server.codeActions(
                      uri,
                      text,
                      0,
                      0,
                      lastLine,
                      lastColumn,
                      Collections.<Diagnostic>emptyList(),
                      Collections.singletonList("source.organizeImports"));
              org.codirex.asm.domain.lsp.CodeAction first =
                  found == null || found.isEmpty() ? null : found.get(0);
              org.codirex.asm.domain.lsp.CodeAction ready =
                  first != null && first.needsResolve() ? server.resolve(uri, text, first) : first;
              final boolean answered = found != null;
              handler.post(
                  () -> {
                    if (binding == null) {
                      return;
                    }
                    if (!answered) {
                      say(R.string.editor_java_not_available);
                    } else if (ready == null || ready.edit() == null) {
                      say(R.string.editor_organize_nothing);
                    } else if (!path.equals(currentPath)
                        || !text.equals(binding.editor.getText().toString())) {
                      say(R.string.editor_java_text_changed);
                    } else {
                      applyEdit(path, ready.edit());
                      say(R.string.editor_organize_done);
                    }
                  });
            },
            "java-organize")
        .start();
  }

  /** The entries every popup of actions ends with: generating code and, on a selection, try/catch. */
  private List<FixesDialog.Item> localItems() {
    List<FixesDialog.Item> items = new ArrayList<>();
    if (currentPath == null || !currentPath.endsWith(".java")) {
      return items;
    }
    io.github.rosemoe.sora.text.Cursor cursor = binding.editor.getCursor();
    if (cursor.isSelected()) {
      items.add(
          new FixesDialog.Item(getString(R.string.generate_try), this::surroundWithTryCatch));
    }
    items.add(new FixesDialog.Item(getString(R.string.generate_title), this::openGenerate));
    return items;
  }

  /** The menu of generators: accessors, constructor, toString, equals and hashCode. */
  public void openGenerate() {
    if (binding == null || currentPath == null || !currentPath.endsWith(".java")) {
      return;
    }
    final FixesDialog dialog =
        new FixesDialog(requireContext(), getString(R.string.generate_title), "", "", "");
    List<FixesDialog.Item> items = new ArrayList<>();
    items.add(
        new FixesDialog.Item(
            getString(R.string.generate_getter_setter), () -> generateAccessors(true, true)));
    items.add(
        new FixesDialog.Item(
            getString(R.string.generate_getter), () -> generateAccessors(true, false)));
    items.add(
        new FixesDialog.Item(
            getString(R.string.generate_setter), () -> generateAccessors(false, true)));
    items.add(new FixesDialog.Item(getString(R.string.generate_constructor), this::generateConstructor));
    items.add(new FixesDialog.Item(getString(R.string.generate_tostring), this::generateToString));
    items.add(new FixesDialog.Item(getString(R.string.generate_equals), this::generateEquals));
    items.add(new FixesDialog.Item(getString(R.string.generate_override), this::openOverride));
    dialog.show();
    dialog.setItems(items);
  }

  /** The class at the caret, or null (after telling the user). */
  private org.codirex.asm.domain.javaassist.ClassOutline outlineAtCaret() {
    if (binding == null) {
      return null;
    }
    org.codirex.asm.domain.javaassist.ClassOutline outline =
        org.codirex.asm.domain.javaassist.ClassOutline.at(
            binding.editor.getText().toString(),
            binding.editor.getCursor().getLeftLine(),
            binding.editor.getCursor().getLeftColumn());
    if (outline == null) {
      say(R.string.generate_not_in_class);
    }
    return outline;
  }

  /** Puts the generated insertions into the text; says so when there was nothing to write. */
  private void applyInserts(List<org.codirex.asm.domain.javaassist.CodeGenerator.Insert> inserts) {
    if (inserts.isEmpty()) {
      say(R.string.generate_nothing);
      return;
    }
    List<TextEdit> edits = new ArrayList<>();
    for (org.codirex.asm.domain.javaassist.CodeGenerator.Insert i : inserts) {
      edits.add(new TextEdit(i.line(), i.column(), i.line(), i.column(), i.text()));
    }
    applyToEditor(edits);
    say(R.string.generate_done);
  }

  /** A list of fields to tick; calls back with the names ticked (at least one, unless allowed). */
  private void chooseFields(
      int title,
      List<org.codirex.asm.domain.javaassist.ClassOutline.Field> fields,
      boolean allowNone,
      final java.util.function.Consumer<List<String>> done) {
    if (fields.isEmpty() && !allowNone) {
      say(R.string.generate_no_fields);
      return;
    }
    final String[] labels = new String[fields.size()];
    final boolean[] checked = new boolean[fields.size()];
    for (int i = 0; i < labels.length; i++) {
      labels[i] = fields.get(i).name() + " : " + fields.get(i).type();
      checked[i] = false;
    }
    final List<org.codirex.asm.domain.javaassist.ClassOutline.Field> shown = fields;
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(title)
        .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            android.R.string.ok,
            (d, which) -> {
              List<String> names = new ArrayList<>();
              for (int i = 0; i < checked.length; i++) {
                if (checked[i]) {
                  names.add(shown.get(i).name());
                }
              }
              if (names.isEmpty() && !allowNone) {
                return;
              }
              done.accept(names);
            })
        .show();
  }

  private void generateAccessors(final boolean getters, final boolean setters) {
    final org.codirex.asm.domain.javaassist.ClassOutline outline = outlineAtCaret();
    if (outline == null) {
      return;
    }
    chooseFields(
        R.string.generate_choose_fields,
        outline.fields(),
        false,
        names ->
            applyInserts(
                org.codirex.asm.domain.javaassist.CodeGenerator.accessors(
                    outline,
                    getters ? names : Collections.<String>emptyList(),
                    setters ? names : Collections.<String>emptyList())));
  }

  private void generateConstructor() {
    final org.codirex.asm.domain.javaassist.ClassOutline outline = outlineAtCaret();
    if (outline == null) {
      return;
    }
    chooseFields(
        R.string.generate_choose_fields,
        org.codirex.asm.domain.javaassist.CodeGenerator.constructorFields(outline),
        true,
        names ->
            applyInserts(
                org.codirex.asm.domain.javaassist.CodeGenerator.constructor(outline, names)));
  }

  private void generateToString() {
    final org.codirex.asm.domain.javaassist.ClassOutline outline = outlineAtCaret();
    if (outline == null) {
      return;
    }
    chooseFields(
        R.string.generate_choose_fields,
        instanceFields(outline),
        true,
        names ->
            applyInserts(
                org.codirex.asm.domain.javaassist.CodeGenerator.toStringMethod(outline, names)));
  }

  private void generateEquals() {
    final org.codirex.asm.domain.javaassist.ClassOutline outline = outlineAtCaret();
    if (outline == null) {
      return;
    }
    chooseFields(
        R.string.generate_choose_fields,
        instanceFields(outline),
        true,
        names ->
            applyInserts(
                org.codirex.asm.domain.javaassist.CodeGenerator.equalsAndHashCode(outline, names)));
  }

  private static List<org.codirex.asm.domain.javaassist.ClassOutline.Field> instanceFields(
      org.codirex.asm.domain.javaassist.ClassOutline outline) {
    List<org.codirex.asm.domain.javaassist.ClassOutline.Field> list = new ArrayList<>();
    for (org.codirex.asm.domain.javaassist.ClassOutline.Field f : outline.fields()) {
      if (!f.isStatic()) {
        list.add(f);
      }
    }
    return list;
  }

  /** Wraps the selected lines in try { } catch (Exception e) { }. */
  public void surroundWithTryCatch() {
    if (binding == null) {
      return;
    }
    io.github.rosemoe.sora.text.Cursor cursor = binding.editor.getCursor();
    if (!cursor.isSelected()) {
      say(R.string.generate_select_first);
      return;
    }
    int first = cursor.getLeftLine();
    int last = cursor.getRightLine();
    if (last > first && cursor.getRightColumn() == 0) {
      last--;
    }
    String text = binding.editor.getText().toString();
    org.codirex.asm.domain.javaassist.ClassOutline outline =
        org.codirex.asm.domain.javaassist.ClassOutline.at(text, first, 0);
    String unit = outline == null ? "  " : outline.unit();
    String wrapped =
        org.codirex.asm.domain.javaassist.CodeGenerator.surroundWithTryCatch(text, first, last, unit);
    if (wrapped == null) {
      say(R.string.generate_nothing);
      return;
    }
    // The text replaces the whole lines, without the line break the last of them already has.
    wrapped = wrapped.substring(0, wrapped.length() - 1);
    List<TextEdit> edits = new ArrayList<>();
    edits.add(
        new TextEdit(first, 0, last, binding.editor.getText().getColumnCount(last), wrapped));
    applyToEditor(edits);
    say(R.string.generate_done);
  }

  /** Whether the language server of the shown file can answer (Definition, Info, Format). */
  private boolean codeActionsAvailable() {
    JavaLanguageServer server = serverFor(currentPath);
    return server != null && server.state() == JavaLanguageServer.State.READY;
  }

  /**
   * Replaces the editor's own selection window with {@link SelectionMenu}: the usual text actions
   * and, when the server of the file is ready, Definition, Info and Format. It appears after a long
   * press that selects text, and goes away when the selection ends, the text changes or the editor
   * scrolls.
   */
  private void setUpSelectionMenu() {
    binding.editor.getComponent(EditorTextActionWindow.class).setEnabled(false);
    selectionMenu =
        new SelectionMenu(
            requireContext(),
            new SelectionMenu.Actions() {
              @Override
              public void cut() {
                if (binding != null) {
                  binding.editor.cutText();
                }
              }

              @Override
              public void copy() {
                if (binding != null) {
                  binding.editor.copyText();
                }
              }

              @Override
              public void paste() {
                if (binding != null) {
                  binding.editor.pasteText();
                }
              }

              @Override
              public void selectAll() {
                if (binding != null) {
                  binding.editor.selectAll();
                }
              }

              @Override
              public void definition() {
                goToDefinition();
              }

              @Override
              public void info() {
                showHover();
              }

              @Override
              public void format() {
                formatDocument();
              }

              @Override
              public void more(View anchor) {
                openMoreMenu(anchor);
              }

              @Override
              public void quickFix(View anchor) {
                openProblemMenu(anchor);
              }
            });
    binding.editor.subscribeAlways(SelectionChangeEvent.class, this::onSelectionChanged);
    binding.editor.subscribeAlways(ScrollEvent.class, event -> hideSelectionMenu());
    // A double tap selects the word and opens the same menu a long press does.
    binding.editor.subscribeAlways(
        io.github.rosemoe.sora.event.DoubleClickEvent.class,
        event ->
            handler.post(
                () -> {
                  if (binding != null && binding.editor.getCursor().isSelected()) {
                    showSelectionMenu();
                  }
                }));
  }

  private void hideSelectionMenu() {
    if (selectionMenu != null) {
      selectionMenu.dismiss();
    }
  }

  private void onSelectionChanged(SelectionChangeEvent event) {
    if (binding == null || selectionMenu == null) {
      return;
    }
    if (!binding.editor.getCursor().isSelected()) {
      hideSelectionMenu();
      return;
    }
    // Only a long press (or dragging the handles after one) opens the menu; code and search that
    // move the selection do not.
    if (event.getCause() == SelectionChangeEvent.CAUSE_LONG_PRESS) {
      showSelectionMenu();
    }
  }

  /** Shows the selection menu with the rows that fit: the file, the server, a problem. */
  private void showSelectionMenu() {
    if (binding == null || selectionMenu == null) {
      return;
    }
    io.github.rosemoe.sora.text.Cursor cursor = binding.editor.getCursor();
    boolean onProblem =
        !diagnosticsIn(
                cursor.getLeftLine(),
                cursor.getLeftColumn(),
                cursor.getRightLine(),
                cursor.getRightColumn())
            .isEmpty();
    boolean java = currentPath != null && currentPath.endsWith(".java");
    selectionMenu.show(
        binding.editor,
        cursor.getLeftLine(),
        cursor.getLeftColumn(),
        codeActionsAvailable(),
        java,
        onProblem);
  }

  /** The menu after Format: fix imports and the generators, in the order of Android Studio. */
  private void openMoreMenu(View anchor) {
    if (binding == null || currentPath == null) {
      return;
    }
    android.widget.PopupMenu menu = new android.widget.PopupMenu(requireContext(), anchor);
    final int imports = 1;
    final int constructor = 2;
    final int accessors = 3;
    final int toStringId = 4;
    final int equalsId = 5;
    final int hashCodeId = 6;
    final int tryCatch = 7;
    final int override = 8;
    menu.getMenu().add(0, imports, 0, R.string.menu_fix_imports);
    menu.getMenu().add(0, constructor, 1, R.string.generate_constructor);
    menu.getMenu().add(0, accessors, 2, R.string.generate_getter_setter);
    menu.getMenu().add(0, toStringId, 3, R.string.generate_tostring);
    menu.getMenu().add(0, equalsId, 4, R.string.generate_equals_only);
    menu.getMenu().add(0, hashCodeId, 5, R.string.generate_hashcode_only);
    android.view.MenuItem surround = menu.getMenu().add(0, tryCatch, 6, R.string.generate_try);
    surround.setEnabled(binding.editor.getCursor().isSelected());
    menu.getMenu().add(0, override, 7, R.string.generate_override);
    menu.setOnMenuItemClickListener(
        item -> {
          switch (item.getItemId()) {
            case imports:
              runOrganizeImports();
              break;
            case constructor:
              generateConstructor();
              break;
            case accessors:
              generateAccessors(true, true);
              break;
            case toStringId:
              generateToString();
              break;
            case equalsId:
              generateEqualsOnly();
              break;
            case hashCodeId:
              generateHashCodeOnly();
              break;
            case tryCatch:
              surroundWithTryCatch();
              break;
            case override:
              openOverride();
              break;
            default:
              return false;
          }
          return true;
        });
    menu.setOnDismissListener(m -> hideSelectionMenu());
    menu.show();
  }

  /**
   * The fixes of the problem under the selection: the message as a heading, then what the server
   * offers. The row says "…" while the server answers.
   */
  private void openProblemMenu(final View anchor) {
    final String path = currentPath;
    if (binding == null || path == null) {
      return;
    }
    io.github.rosemoe.sora.text.Cursor cursor = binding.editor.getCursor();
    final int sl = cursor.getLeftLine();
    final int sc = cursor.getLeftColumn();
    final int el = cursor.getRightLine();
    final int ec = cursor.getRightColumn();
    final List<Diagnostic> hits = diagnosticsIn(sl, sc, el, ec);
    final JavaLanguageServer server = serverFor(path);
    if (hits.isEmpty() || server == null || server.state() != JavaLanguageServer.State.READY) {
      showProblemMenu(anchor, hits, Collections.<org.codirex.asm.domain.lsp.CodeAction>emptyList(), null, path, null);
      return;
    }
    snapshotCurrent();
    final String text = binding.editor.getText().toString();
    final String uri = uriOf(path);
    final CharSequence label = anchor instanceof android.widget.TextView
        ? ((android.widget.TextView) anchor).getText()
        : "";
    if (anchor instanceof android.widget.TextView) {
      ((android.widget.TextView) anchor).setText("…");
    }
    new Thread(
            () -> {
              List<org.codirex.asm.domain.lsp.CodeAction> found =
                  server.codeActions(
                      uri, text, sl, sc, el, ec, hits, Collections.<String>emptyList());
              handler.post(
                  () -> {
                    if (anchor instanceof android.widget.TextView) {
                      ((android.widget.TextView) anchor).setText(label);
                    }
                    if (binding == null) {
                      return;
                    }
                    showProblemMenu(
                        anchor,
                        hits,
                        found == null
                            ? Collections.<org.codirex.asm.domain.lsp.CodeAction>emptyList()
                            : found,
                        server,
                        path,
                        text);
                  });
            },
            "java-actions")
        .start();
  }

  private void showProblemMenu(
      View anchor,
      List<Diagnostic> hits,
      final List<org.codirex.asm.domain.lsp.CodeAction> actions,
      final JavaLanguageServer server,
      final String path,
      final String text) {
    android.widget.PopupMenu menu = new android.widget.PopupMenu(requireContext(), anchor);
    StringBuilder message = new StringBuilder();
    for (Diagnostic d : hits) {
      if (message.length() > 0) {
        message.append(" · ");
      }
      message.append(d.message());
    }
    if (message.length() > 0) {
      android.view.MenuItem header = menu.getMenu().add(0, 0, 0, message.toString());
      header.setEnabled(false);
    }
    for (int i = 0; i < actions.size(); i++) {
      menu.getMenu().add(0, i + 1, i + 1, actions.get(i).title());
    }
    if (actions.isEmpty()) {
      menu.getMenu().add(0, -1, 1, R.string.editor_fixes_none).setEnabled(false);
    }
    menu.setOnMenuItemClickListener(
        item -> {
          int index = item.getItemId() - 1;
          if (index < 0 || index >= actions.size() || server == null) {
            return false;
          }
          applyAction(path, text, server, actions.get(index));
          return true;
        });
    menu.setOnDismissListener(m -> hideSelectionMenu());
    menu.show();
  }

  private void generateEqualsOnly() {
    final org.codirex.asm.domain.javaassist.ClassOutline outline = outlineAtCaret();
    if (outline == null) {
      return;
    }
    chooseFields(
        R.string.generate_choose_fields,
        instanceFields(outline),
        true,
        names ->
            applyInserts(
                org.codirex.asm.domain.javaassist.CodeGenerator.equalsMethod(outline, names)));
  }

  private void generateHashCodeOnly() {
    final org.codirex.asm.domain.javaassist.ClassOutline outline = outlineAtCaret();
    if (outline == null) {
      return;
    }
    chooseFields(
        R.string.generate_choose_fields,
        instanceFields(outline),
        true,
        names ->
            applyInserts(
                org.codirex.asm.domain.javaassist.CodeGenerator.hashCodeMethod(outline, names)));
  }

  /** Lists every method the supertypes of the class at the caret allow to override. */
  private void openOverride() {
    if (binding == null || projectDirectory == null || currentPath == null) {
      return;
    }
    final org.codirex.asm.domain.javaassist.ClassOutline outline = outlineAtCaret();
    if (outline == null) {
      return;
    }
    final String text = binding.editor.getText().toString();
    final String path = currentPath;
    new Thread(
            () -> {
              final List<org.codirex.asm.domain.javaassist.OverrideCompleter.Proposal> list =
                  OverrideSupport.listAll(projectDirectory, path, text, outline);
              handler.post(
                  () -> {
                    if (binding == null) {
                      return;
                    }
                    if (list == null) {
                      say(R.string.override_unavailable);
                    } else if (list.isEmpty()) {
                      say(R.string.override_none);
                    } else {
                      chooseOverrides(outline, list);
                    }
                  });
            },
            "override-list")
        .start();
  }

  private void chooseOverrides(
      final org.codirex.asm.domain.javaassist.ClassOutline outline,
      final List<org.codirex.asm.domain.javaassist.OverrideCompleter.Proposal> list) {
    final String[] labels = new String[list.size()];
    final boolean[] checked = new boolean[labels.length];
    for (int i = 0; i < labels.length; i++) {
      labels[i] = list.get(i).label() + "  —  " + list.get(i).detail();
    }
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.override_title)
        .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            android.R.string.ok,
            (d, which) -> {
              List<org.codirex.asm.domain.javaassist.OverrideCompleter.Proposal> picked =
                  new ArrayList<>();
              for (int i = 0; i < checked.length; i++) {
                if (checked[i]) {
                  picked.add(list.get(i));
                }
              }
              if (!picked.isEmpty()) {
                applyInserts(
                    org.codirex.asm.domain.javaassist.CodeGenerator.overrides(outline, picked));
              }
            })
        .show();
  }

  /** Undo/redo buttons, and the language server state, caret position and encoding at the bottom. */
  private void setUpStatusLine() {
    binding.undo.setOnClickListener(
        v -> {
          if (binding != null) {
            binding.editor.undo();
          }
        });
    binding.redo.setOnClickListener(
        v -> {
          if (binding != null) {
            binding.editor.redo();
          }
        });
    binding.editor.subscribeAlways(SelectionChangeEvent.class, event -> updateStatus());
    binding.editor.subscribeAlways(ContentChangeEvent.class, event -> updateUndoRedo());
    updateStatus();
    updateUndoRedo();
  }

  /** Shows the bar only while a file is shown, with the caret position and the server state. */
  private void updateStatus() {
    if (binding == null) {
      return;
    }
    boolean shown = currentPath != null;
    int visibility = shown ? View.VISIBLE : View.GONE;
    binding.statusBar.setVisibility(visibility);
    binding.statusDivider.setVisibility(visibility);
    boolean quickKeys =
        shown && AsmSettings.flag(requireContext(), AsmSettings.EDITOR_QUICK_KEYS, true);
    binding.quickKeysScroll.setVisibility(quickKeys ? View.VISIBLE : View.GONE);
    binding.breadcrumb.setVisibility(visibility);
    binding.breadcrumb.setText(shown ? currentPath.replace("/", "  \u203A  ") : "");
    if (!shown) {
      return;
    }
    binding.statusPosition.setText(
        getString(
            R.string.status_position,
            binding.editor.getCursor().getLeftLine() + 1,
            binding.editor.getCursor().getLeftColumn() + 1));
    if (GradleSync.isRunning(projectDirectory)) {
      binding.statusServer.setText(R.string.status_sync_running);
      return;
    }
    JavaLanguageServer fileServer = serverFor(currentPath);
    if (fileServer != null) {
      int label;
      switch (fileServer.state()) {
        case READY:
          label = R.string.status_java_ready;
          break;
        case MISSING:
          label = R.string.status_java_missing;
          break;
        case FAILED:
          label = R.string.status_java_failed;
          break;
        case STARTING:
          label = R.string.status_java_starting;
          break;
        default:
          label = R.string.status_java_off;
          break;
      }
      binding.statusServer.setText(
          getString(label, languageName(lspLanguage(currentPath))));
    } else {
      binding.statusServer.setText("");
    }
  }

  private void updateUndoRedo() {
    if (binding == null) {
      return;
    }
    boolean canUndo = currentPath != null && binding.editor.canUndo();
    boolean canRedo = currentPath != null && binding.editor.canRedo();
    binding.undo.setEnabled(canUndo);
    binding.undo.setAlpha(canUndo ? 1f : 0.38f);
    binding.redo.setEnabled(canRedo);
    binding.redo.setAlpha(canRedo ? 1f : 0.38f);
  }

  /** The symbols that are slow to reach on a phone keyboard; Tab inserts four spaces. */
  private void setUpQuickKeys() {
    String[] keys = {
      "Tab", "{", "}", "(", ")", "[", "]", ";", "\"", "'", "=", "<", ">", "/", "!", ".", ","
    };
    LayoutInflater inflater = getLayoutInflater();
    for (String key : keys) {
      android.widget.TextView view =
          (android.widget.TextView)
              inflater.inflate(R.layout.item_quick_key, binding.quickKeys, false);
      view.setText(key);
      final String text = key.equals("Tab") ? "    " : key;
      view.setOnClickListener(
          v -> {
            if (binding != null && currentPath != null) {
              binding.editor.insertText(text, text.length());
            }
          });
      binding.quickKeys.addView(view);
    }
  }

  private NativeAnalyzer analyzer;

  /** Checks all the C and C++ sources of the project with clang-tidy (the palette). */
  public void runNativeAnalysis() {
    if (analyzer == null) {
      analyzer = new NativeAnalyzer(requireContext());
    }
    if (analyzer.isRunning()) {
      analyzer.cancel();
      return;
    }
    say(R.string.editor_native_analyzing);
    analyzer.run(
        projectDirectory,
        new NativeAnalyzer.Listener() {
          @Override
          public void progress(int done, int total) {
            if (binding != null) {
              Snackbar.make(
                      binding.getRoot(),
                      getString(R.string.editor_native_progress, done + 1, total),
                      Snackbar.LENGTH_SHORT)
                  .show();
            }
          }

          @Override
          public void finished(List<org.codirex.asm.domain.editor.Problem> problems, String error) {
            if (getActivity() instanceof EditorNavigator) {
              ((EditorNavigator) getActivity()).reportAnalysis(problems);
            }
            if (binding == null) {
              return;
            }
            String text;
            if ("no-sources".equals(error)) {
              text = getString(R.string.editor_native_no_sources);
            } else if ("not-installed".equals(error)) {
              text = getString(R.string.editor_native_not_installed);
            } else if (error != null) {
              text = getString(R.string.editor_native_failed, error);
            } else if (problems.isEmpty()) {
              text = getString(R.string.editor_native_none);
            } else {
              text = getString(R.string.editor_native_done, problems.size());
            }
            Snackbar.make(binding.getRoot(), text, Snackbar.LENGTH_LONG).show();
          }
        });
  }

  /** Format the shown file (the palette and the selection menu share this). */
  public void runFormat() {
    formatDocument();
  }

  /** Rename the symbol at the caret everywhere (the palette). */
  public void runRename() {
    renameSymbol();
  }

  /** Go to the definition of the symbol at the caret. */
  public void runDefinition() {
    goToDefinition();
  }

  /** Show what the language server says about the symbol at the caret. */
  public void runInfo() {
    showHover();
  }

  /**
   * Asks the language server for the symbols of the shown file. {@code done} is called on the main
   * thread with the symbols (there may be none), or with null if the file has no server that is
   * ready.
   */
  public void loadSymbols(java.util.function.Consumer<List<DocumentSymbol>> done) {
    final String path = currentPath;
    final JavaLanguageServer server = serverFor(path);
    if (binding == null
        || server == null
        || server.state() != JavaLanguageServer.State.READY) {
      done.accept(null);
      return;
    }
    final String text = binding.editor.getText().toString();
    final String uri = uriOf(path);
    new Thread(
            () -> {
              List<DocumentSymbol> found = server.documentSymbols(uri, text);
              handler.post(() -> done.accept(found));
            },
            "java-symbols")
        .start();
  }

  /**
   * Asks the language server of the shown file for the symbols of the whole project that fit a
   * query (the palette's {@code #}). {@code done} is called on the main thread, with null if the
   * file has no server that is ready.
   */
  public void loadWorkspaceSymbols(
      final String query, java.util.function.Consumer<List<WorkspaceSymbol>> done) {
    final String path = currentPath;
    final JavaLanguageServer server = serverFor(path);
    if (binding == null
        || server == null
        || server.state() != JavaLanguageServer.State.READY) {
      done.accept(null);
      return;
    }
    final String text = binding.editor.getText().toString();
    final String uri = uriOf(path);
    new Thread(
            () -> {
              List<WorkspaceSymbol> found = server.workspaceSymbols(uri, text, query);
              handler.post(() -> done.accept(found));
            },
            "java-workspace-symbols")
        .start();
  }

  /** Puts the caret at a position (zero based) of the shown file. */
  public void goTo(int line, int column) {
    if (binding == null) {
      return;
    }
    io.github.rosemoe.sora.text.Content content = binding.editor.getText();
    int l = Math.max(0, Math.min(line, content.getLineCount() - 1));
    int c = Math.max(0, Math.min(column, content.getColumnCount(l)));
    binding.editor.setSelection(l, c);
  }

  /** Runs the Gradle sync now (the palette command), whether or not it is due. */
  public void runSync() {
    startSync(true);
  }

  /** Replaces the built-in colours with the added theme the person chose, once it was read. */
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

  /** Applies the editor settings the person chose (ADR-0042); read each time the screen opens. */
  private void applyEditorSettings() {
    android.content.Context context = requireContext();
    int size = AsmSettings.editorTextSize(context);
    if (size > 0) {
      binding.editor.setTextSize(size);
    }
    binding.editor.setTabWidth(AsmSettings.editorTabWidth(context));
    binding.editor.setWordwrap(AsmSettings.editorWordWrap(context));
    binding.editor.setLineNumberEnabled(AsmSettings.editorLineNumbers(context));
    binding.editor.setLineSpacing(0f, AsmSettings.editorLineSpacing(context));
    binding.editor.setLigatureEnabled(AsmSettings.flag(context, AsmSettings.EDITOR_LIGATURES, false));
    binding.editor.setPinLineNumber(AsmSettings.flag(context, AsmSettings.EDITOR_PIN_LINE_NUMBERS, false));
    binding.editor.setBlockLineEnabled(AsmSettings.flag(context, AsmSettings.EDITOR_BLOCK_LINES, true));
    binding.editor.setHighlightBracketPair(AsmSettings.flag(context, AsmSettings.EDITOR_HIGHLIGHT_BRACKETS, true));
    binding.editor.setScalable(AsmSettings.flag(context, AsmSettings.EDITOR_PINCH_ZOOM, true));
    binding.editor.getProps().stickyScroll = AsmSettings.flag(context, AsmSettings.EDITOR_STICKY_SCROLL, false);
    binding.editor.getProps().autoIndent = AsmSettings.flag(context, AsmSettings.EDITOR_AUTO_INDENT, true);
    binding.editor.getProps().symbolPairAutoCompletion = AsmSettings.flag(context, AsmSettings.EDITOR_AUTO_PAIR, true);
    binding.editor.getProps().deleteEmptyLineFast = AsmSettings.flag(context, AsmSettings.EDITOR_FAST_DELETE, true);
    applyMoreEditorSettings(context);
  }

  /** The font, whitespace, ruler, minimap, scrolling and completion settings. */
  private void applyMoreEditorSettings(android.content.Context context) {
    android.graphics.Typeface face = android.graphics.Typeface.MONOSPACE;
    if ("jetbrains".equals(AsmSettings.editorFont(context))) {
      android.graphics.Typeface mono =
          androidx.core.content.res.ResourcesCompat.getFont(
              context, org.codirex.asm.core.ui.R.font.jetbrains_mono_regular);
      if (mono != null) {
        face = mono;
      }
    }
    binding.editor.setTypefaceText(face);

    String whitespace = AsmSettings.editorWhitespace(context);
    int flags = 0;
    if (!"none".equals(whitespace)) {
      flags |=
          io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_LEADING
              | io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_FOR_EMPTY_LINE;
    }
    if ("all".equals(whitespace)) {
      flags |=
          io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_INNER
              | io.github.rosemoe.sora.widget.CodeEditor.FLAG_DRAW_WHITESPACE_TRAILING;
    }
    binding.editor.setNonPrintablePaintingFlags(flags);

    binding.editor.getProps().hardwrapColumn = AsmSettings.editorRulerColumn(context);
    binding.editor.getProps().showMinimap = AsmSettings.flag(context, AsmSettings.EDITOR_MINIMAP, false);
    binding.editor.getProps().overScrollEnabled = AsmSettings.flag(context, AsmSettings.EDITOR_OVERSCROLL, true);
    binding.editor.getProps().formatPastedText = AsmSettings.flag(context, AsmSettings.EDITOR_FORMAT_PASTE, false);
    binding.editor.getProps().selectCompletionItemOnEnterForSoftKbd =
        AsmSettings.flag(context, AsmSettings.EDITOR_ENTER_ACCEPTS, false);
    binding.editor
        .getComponent(io.github.rosemoe.sora.widget.component.EditorAutoCompletion.class)
        .setEnabled(AsmSettings.flag(context, AsmSettings.EDITOR_COMPLETION, true));
  }

  /** Syncs the project's Gradle files for the Java server (ADR-0037), if forced or due. */
  private void startSync(boolean force) {
    if (binding == null || projectDirectory == null) {
      return;
    }
    // The automatic sync on open can be turned off; "Sync now" and the palette command still work.
    if (!force && !(AsmSettings.syncOnOpen(requireContext()) && GradleSync.needed(projectDirectory))) {
      return;
    }
    if (!GradleSync.isRunning(projectDirectory)) {
      binding.syncBar.setVisibility(View.GONE);
      reportTask(true);
      GradleSync.start(
          requireContext(),
          projectDirectory,
          (ok, message) -> handler.post(() -> onSyncFinished(ok)));
    }
    updateStatus();
  }

  /** Tells the toolbar that the Gradle sync works or has ended. */
  private void reportTask(boolean running) {
    if (getActivity() instanceof EditorNavigator) {
      ((EditorNavigator) getActivity()).taskChanged("sync", running);
    }
  }

  private void onSyncFinished(boolean ok) {
    reportTask(false);
    if (binding == null) {
      return;
    }
    updateStatus();
    if (ok) {
      restartServer("java");
      say(R.string.sync_done);
      return;
    }
    Snackbar.make(binding.getRoot(), R.string.sync_failed, Snackbar.LENGTH_LONG)
        .setAction(
            R.string.sync_details, v -> ((EditorNavigator) requireActivity()).showBuild("asmSync"))
        .show();
  }

  /** Starts the server of a language anew, so that it reads the files the sync wrote. */
  private void restartServer(String language) {
    JavaLanguageServer old = servers.get(language);
    if (old == null || binding == null) {
      return;
    }
    old.setListener(null);
    old.stop();
    JavaLanguageServer fresh =
        new JavaLanguageServer(
            requireContext(),
            projectDirectory,
            workspaceKey(requireArguments().getString(EditorViewModel.ARG_PROJECT)),
            language);
    new ViewModelProvider(this).get(LanguageServerHolder.class).setServer(language, fresh);
    servers.put(language, fresh);
    fresh.setListener(listenerFor(language));
    if (language.equals(lspLanguage(currentPath))) {
      fresh.start();
      syncServerNow();
    }
  }

  private JavaLanguageServer.Listener listenerFor(final String language) {
    return new JavaLanguageServer.Listener() {
      @Override
      public void onState(JavaLanguageServer.State state) {
        handler.post(() -> onServerState(language, state));
      }

      @Override
      public void onDiagnostics(String uri, List<Diagnostic> found) {
        handler.post(() -> onServerDiagnostics(uri, found));
      }
    };
  }

  private void say(int message) {
    if (binding != null) {
      Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
    }
  }

  /** Goes to the definition of the symbol at the caret. */
  private void goToDefinition() {
    final String path = currentPath;
    final JavaLanguageServer server = serverFor(path);
    if (binding == null || server == null) {
      return;
    }
    final String text = binding.editor.getText().toString();
    final int line = binding.editor.getCursor().getLeftLine();
    final int column = binding.editor.getCursor().getLeftColumn();
    final String uri = uriOf(path);
    new Thread(
            () -> {
              List<Location> found = server.definition(uri, text, line, column);
              handler.post(() -> showDefinition(found));
            },
            "java-definition")
        .start();
  }

  private void showDefinition(@Nullable List<Location> found) {
    if (binding == null) {
      return;
    }
    if (found == null) {
      say(R.string.editor_java_not_available);
      return;
    }
    if (found.isEmpty()) {
      say(R.string.editor_java_nothing_found);
      return;
    }
    Location target = found.get(0);
    String prefix = JavaLanguageServer.uriOf(projectDirectory) + "/";
    if (!target.uri().startsWith(prefix)) {
      say(R.string.editor_java_outside_project);
      return;
    }
    open(Uri.decode(target.uri().substring(prefix.length())), target.line() + 1);
  }

  /** Shows what the server says about the symbol at the caret. */
  private void showHover() {
    final String path = currentPath;
    final JavaLanguageServer server = serverFor(path);
    if (binding == null || server == null) {
      return;
    }
    final String text = binding.editor.getText().toString();
    final int line = binding.editor.getCursor().getLeftLine();
    final int column = binding.editor.getCursor().getLeftColumn();
    final String uri = uriOf(path);
    new Thread(
            () -> {
              String info = server.hover(uri, text, line, column);
              handler.post(
                  () -> {
                    if (binding == null) {
                      return;
                    }
                    if (info == null) {
                      say(R.string.editor_java_not_available);
                    } else if (info.isEmpty()) {
                      say(R.string.editor_java_nothing_found);
                    } else {
                      new MaterialAlertDialogBuilder(requireContext())
                          .setMessage(info)
                          .setPositiveButton(android.R.string.ok, null)
                          .show();
                    }
                  });
            },
            "java-hover")
        .start();
  }

  /** Formats the shown file with the server of its language, after sending it the settings. */
  private void formatDocument() {
    formatDocument(false);
  }

  /** {@code quiet}: no messages, for the format on save. */
  private void formatDocument(boolean quiet) {
    final String path = currentPath;
    final JavaLanguageServer server = serverFor(path);
    if (binding == null || server == null) {
      return;
    }
    final android.content.Context context = requireContext().getApplicationContext();
    final String language = lspLanguage(path);
    if ("cpp".equals(language) && !AsmSettings.flag(context, AsmSettings.NATIVE_CLANG_FORMAT, true)) {
      if (!quiet) {
        say(R.string.editor_clang_format_off);
      }
      return;
    }
    final int tabSize = FormatSettings.tabSize(context, language);
    final String text = binding.editor.getText().toString();
    final String uri = uriOf(path);
    new Thread(
            () -> {
              FormatSettings.send(context, language, server);
              List<TextEdit> edits = server.format(uri, text, tabSize);
              handler.post(() -> applyFormatting(path, text, edits, quiet));
            },
            "java-format")
        .start();
  }

  private void applyFormatting(
      String path, String before, @Nullable List<TextEdit> edits, boolean quiet) {
    if (binding == null) {
      return;
    }
    if (edits == null) {
      if (!quiet) {
        say(R.string.editor_java_not_available);
      }
      return;
    }
    // The edits are for the text the server saw: if the person typed since, they do not fit.
    if (!path.equals(currentPath) || !before.equals(binding.editor.getText().toString())) {
      if (!quiet) {
        say(R.string.editor_java_text_changed);
      }
      return;
    }
    boolean changed = false;
    if (!edits.isEmpty()) {
      io.github.rosemoe.sora.text.Content content = binding.editor.getText();
      content.beginBatchEdit();
      for (TextEdit edit : edits) {
        int lastLine = content.getLineCount() - 1;
        int startLine = Math.min(edit.startLine(), lastLine);
        int endLine = Math.min(edit.endLine(), lastLine);
        content.replace(
            startLine,
            Math.min(edit.startCharacter(), content.getColumnCount(startLine)),
            endLine,
            Math.min(edit.endCharacter(), content.getColumnCount(endLine)),
            edit.newText());
      }
      content.endBatchEdit();
      changed = true;
    }
    changed |= orderAndroidAttributes(path);
    if (!changed && !quiet) {
      say(R.string.editor_java_already_formatted);
    }
    if (!quiet
        && "java".equals(lspLanguage(path))
        && AsmSettings.flag(
            binding.getRoot().getContext(), AsmSettings.FORMAT_JAVA_IMPORTS, true)) {
      runOrganizeImports();
    }
  }

  /** Puts the attributes of an Android XML file in Android Studio's order, if the setting asks. */
  private boolean orderAndroidAttributes(String path) {
    if (!AsmSettings.flag(
            binding.getRoot().getContext(), AsmSettings.FORMAT_XML_ANDROID_ORDER, true)
        || !AndroidAttributeOrder.appliesTo(path)) {
      return false;
    }
    io.github.rosemoe.sora.text.Content content = binding.editor.getText();
    String text = content.toString();
    String ordered = AndroidAttributeOrder.apply(text);
    if (ordered.equals(text)) {
      return false;
    }
    int lastLine = content.getLineCount() - 1;
    content.beginBatchEdit();
    content.replace(0, 0, lastLine, content.getColumnCount(lastLine), ordered);
    content.endBatchEdit();
    return true;
  }

  private static String identifierAt(String line, int column) {
    int start = Math.min(column, line.length());
    int end = start;
    while (start > 0 && Character.isJavaIdentifierPart(line.charAt(start - 1))) {
      start--;
    }
    while (end < line.length() && Character.isJavaIdentifierPart(line.charAt(end))) {
      end++;
    }
    return line.substring(start, end);
  }

  /** Asks for the new name of the symbol at the caret, then lets the server rename it everywhere. */
  private void renameSymbol() {
    final String path = currentPath;
    final JavaLanguageServer server = serverFor(path);
    if (binding == null
        || path == null
        || server == null
        || server.state() != JavaLanguageServer.State.READY) {
      say(R.string.editor_java_not_available);
      return;
    }
    final int line = binding.editor.getCursor().getLeftLine();
    final int column = binding.editor.getCursor().getLeftColumn();
    final String current = identifierAt(binding.editor.getText().getLineString(line), column);
    if (current.isEmpty()) {
      say(R.string.editor_rename_nothing);
      return;
    }
    final android.widget.EditText input = new android.widget.EditText(requireContext());
    input.setSingleLine(true);
    input.setText(current);
    input.selectAll();
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.editor_rename_title)
        .setView(input)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            R.string.editor_rename_ok,
            (dialog, which) -> {
              String name = input.getText().toString().trim();
              if (!name.isEmpty() && !name.equals(current)) {
                requestRename(path, server, line, column, name);
              }
            })
        .show();
  }

  private void requestRename(
      final String path,
      final JavaLanguageServer server,
      final int line,
      final int column,
      final String name) {
    if (binding == null || !path.equals(currentPath)) {
      return;
    }
    snapshotCurrent();
    final String text = binding.editor.getText().toString();
    final String uri = uriOf(path);
    new Thread(
            () -> {
              org.codirex.asm.domain.lsp.WorkspaceEdit edit =
                  server.rename(uri, text, line, column, name);
              handler.post(() -> applyRename(path, text, edit));
            },
            "java-rename")
        .start();
  }

  /**
   * Applies what the server asked for: the shown file through the editor (so undo works), the other
   * files on disk (their tabs read them again), then the files that change their name.
   */
  private void applyRename(
      String path, String before, @Nullable org.codirex.asm.domain.lsp.WorkspaceEdit edit) {
    if (binding == null) {
      return;
    }
    if (edit == null) {
      say(R.string.editor_java_not_available);
      return;
    }
    if (edit.isEmpty()) {
      say(R.string.editor_rename_empty);
      return;
    }
    if (!path.equals(currentPath) || !before.equals(binding.editor.getText().toString())) {
      say(R.string.editor_java_text_changed);
      return;
    }
    int files = applyEdit(path, edit);
    Snackbar.make(binding.getRoot(), getString(R.string.editor_rename_done, files), Snackbar.LENGTH_SHORT).show();
  }

  /**
   * Applies an edit of the server: the shown file through the editor (so undo works), the other
   * files on disk (their tabs read them again), then the files that change their name. Returns the
   * number of files that were changed.
   */
  private int applyEdit(String path, org.codirex.asm.domain.lsp.WorkspaceEdit edit) {
    String prefix = JavaLanguageServer.uriOf(projectDirectory) + "/";
    int files = 0;
    for (Map.Entry<String, List<TextEdit>> entry : edit.changes().entrySet()) {
      if (!entry.getKey().startsWith(prefix)) {
        continue;
      }
      String relative = entry.getKey().substring(prefix.length());
      List<TextEdit> edits = new ArrayList<>(entry.getValue());
      if (relative.equals(path)) {
        applyToEditor(edits);
        files++;
        continue;
      }
      File file = new File(projectDirectory, relative);
      try {
        String old = new String(java.nio.file.Files.readAllBytes(file.toPath()), java.nio.charset.StandardCharsets.UTF_8);
        String changed = org.codirex.asm.domain.lsp.TextEdits.apply(old, edits);
        org.codirex.asm.domain.common.AtomicFiles.write(file, changed);
        viewModel.externalChange(relative);
        JavaLanguageServer other = serverFor(relative);
        if (other != null) {
          other.documentChanged(entry.getKey(), changed);
        }
        files++;
      } catch (java.io.IOException e) {
        // One file that cannot be written must not stop the rest; the count below shows it.
      }
    }
    for (org.codirex.asm.domain.lsp.WorkspaceEdit.FileRename move : edit.renames()) {
      if (!move.oldUri().startsWith(prefix) || !move.newUri().startsWith(prefix)) {
        continue;
      }
      String from = move.oldUri().substring(prefix.length());
      String to = move.newUri().substring(prefix.length());
      File target = new File(projectDirectory, to);
      File parent = target.getParentFile();
      if (parent != null) {
        parent.mkdirs();
      }
      if (new File(projectDirectory, from).renameTo(target)) {
        viewModel.renameUnder(from, to);
      }
    }
    return files;
  }

  /** Puts edits of the server into the shown text, last position first. */
  private void applyToEditor(List<TextEdit> edits) {
    Collections.sort(
        edits,
        (a, b) ->
            a.startLine() != b.startLine()
                ? Integer.compare(b.startLine(), a.startLine())
                : Integer.compare(b.startCharacter(), a.startCharacter()));
    io.github.rosemoe.sora.text.Content content = binding.editor.getText();
    content.beginBatchEdit();
    for (TextEdit edit : edits) {
      int lastLine = content.getLineCount() - 1;
      int startLine = Math.min(edit.startLine(), lastLine);
      int endLine = Math.min(edit.endLine(), lastLine);
      content.replace(
          startLine,
          Math.min(edit.startCharacter(), content.getColumnCount(startLine)),
          endLine,
          Math.min(edit.endCharacter(), content.getColumnCount(endLine)),
          edit.newText());
    }
    content.endBatchEdit();
  }

  /** Hands the live text of the shown document to the view model, which saves it if changed. */
  private void snapshotCurrent() {
    handler.removeCallbacks(autoSave);
    if (binding != null && currentPath != null) {
      android.content.Context context = getContext();
      boolean trim = context != null && AsmSettings.flag(context, AsmSettings.FORMAT_TRIM_TRAILING, true);
      boolean newline = context != null && AsmSettings.flag(context, AsmSettings.FORMAT_FINAL_NEWLINE, true);
      viewModel.snapshot(
          currentPath, TextTidy.apply(binding.editor.getText().toString(), trim, newline));
    }
  }

  private void closeTab(String path) {
    snapshotCurrent();
    viewModel.close(path);
  }

  private void render(EditorState state) {
    renderTabs(state);

    boolean hasTabs = !state.tabs().paths().isEmpty();
    binding.editor.setVisibility(hasTabs ? View.VISIBLE : View.GONE);
    binding.empty.setVisibility(hasTabs ? View.GONE : View.VISIBLE);

    // The language comes first, so the text is analysed with it. A rename can change it without
    // changing the text.
    SourceLanguage language = SourceLanguage.forPath(state.shownPath());
    if (language != appliedLanguage) {
      appliedLanguage = language;
      binding.editor.setEditorLanguage(languageFor(language));
      appliedAdded = null;
    }
    applyAddedLanguage(state.shownPath());
    if (state.revision() != appliedRevision) {
      appliedRevision = state.revision();
      binding.editor.setText(state.shownText());
      diagnostics = Collections.emptyList();
      binding.editor.invalidateDiagnostics();
      JavaLanguageServer shownServer = serverFor(state.shownPath());
      if (shownServer != null) {
        shownServer.start();
        shownServer.documentChanged(uriOf(state.shownPath()), state.shownText().toString());
      }
      handler.post(lintGradle);
    }
    // A rename changes the shown path without changing the text, so follow it here.
    currentPath = state.shownPath();
    String shown = state.shownPath();
    boolean loading = shown != null && state.isLoading(shown);
    binding.editor.setEditable(shown != null && !loading);
    binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    hideSelectionMenu();
    updateStatus();
    updateUndoRedo();
    if (!loading) {
      applyPendingLine();
    }

    if (state.error() != null) {
      Snackbar.make(binding.getRoot(), EditorErrors.reason(state.error()), Snackbar.LENGTH_LONG)
          .show();
      viewModel.errorHandled();
    }
  }

  /** Highlights a file no built-in language knows with a plugin's grammar, if one claims it. */
  private void applyAddedLanguage(@Nullable String path) {
    AddedLanguage added = AddedLanguage.forPath(addedLanguages, path);
    if (added == appliedAdded) {
      return;
    }
    appliedAdded = added;
    Language base =
        added != null && TextMateSetup.ensure(requireContext())
            ? TextMateSetup.languageFor(added)
            : null;
    if (base != null && added.server() != null) {
      File filesDirectory = requireContext().getFilesDir();
      base =
          new ServerLanguage(
              base, (text, line, column) -> completeAt(filesDirectory, text, line, column));
    }
    binding.editor.setEditorLanguage(base);
  }

  /**
   * The Sora language for a source language; null makes the editor show plain text. Java gets its
   * completion from the language server when that is ready (ADR-0031).
   */
  @Nullable
  private Language languageFor(SourceLanguage language) {
    Language base = TextMateSetup.languageFor(language);
    if (base == null
        || (language != SourceLanguage.JAVA
            && language != SourceLanguage.XML
            && language != SourceLanguage.GROOVY
            && language != SourceLanguage.C
            && language != SourceLanguage.CPP
            && language != SourceLanguage.KOTLIN)) {
      return base;
    }
    final File filesDirectory = requireContext().getFilesDir();
    return new ServerLanguage(base, (text, line, column) -> completeAt(filesDirectory, text, line, column));
  }

  /**
   * The proposals of the shown file at a position: the language server's, and for a layout file the
   * Android attributes before them (ADR-0036). Null when nothing can say, so the editor falls back
   * to its own.
   */
  @Nullable
  private List<org.codirex.asm.domain.lsp.CompletionItem> completeAt(
      File filesDirectory, String text, int line, int column) {
    String path = currentPath;
    JavaLanguageServer server = serverFor(path);
    if (path == null) {
      return null;
    }
    if (org.codirex.asm.domain.gradleassist.GradleCompleter.appliesTo(path)) {
      List<org.codirex.asm.domain.lsp.CompletionItem> found =
          GradleSupport.complete(projectDirectory, path, text, line, column);
      return found.isEmpty() ? null : found;
    }
    List<org.codirex.asm.domain.lsp.CompletionItem> own =
        OverrideSupport.complete(projectDirectory, path, text, line, column);
    if (server == null && !AndroidXmlCompleter.appliesTo(path)) {
      return own.isEmpty() ? null : own;
    }
    List<org.codirex.asm.domain.lsp.CompletionItem> fromServer =
        server == null ? own : server.complete(uriOf(path), text, line, column);
    if (server != null && !own.isEmpty()) {
      fromServer = OverrideSupport.merge(own, fromServer);
    }
    if (!AndroidXmlCompleter.appliesTo(path)) {
      return fromServer;
    }
    AttrCatalog catalog = AndroidAttrs.get(filesDirectory);
    if (catalog == null) {
      return fromServer;
    }
    List<org.codirex.asm.domain.lsp.CompletionItem> merged = new ArrayList<>();
    Set<String> labels = new HashSet<>();
    int offset = AndroidXmlCompleter.offsetOf(text, line, column);
    for (AndroidXmlCompleter.Proposal p : new AndroidXmlCompleter(
                catalog, resourcesNow(), LibraryCache.get(projectDirectory, path), AndroidAttrs.framework(filesDirectory))
            .complete(text, offset)) {
      labels.add(p.label());
      merged.add(
          new org.codirex.asm.domain.lsp.CompletionItem(
              p.label(),
              p.detail(),
              p.detail().equals("view") ? 7 : p.label().indexOf(':') > 0 ? 10 : 12,
              p.insertText(),
              line,
              column - p.replaceLength(),
              line,
              column));
    }
    if (fromServer != null) {
      for (org.codirex.asm.domain.lsp.CompletionItem item : fromServer) {
        if (!labels.contains(item.label())) {
          merged.add(item);
        }
      }
    }
    return merged.isEmpty() ? fromServer : merged;
  }

  /** The resources of the project, read again when the last reading is a few seconds old. */
  private ResourceIndex resourcesNow() {
    synchronized (resourceLock) {
      long now = System.currentTimeMillis();
      if (resources == null || now - resourcesAt > RESOURCES_TTL_MS) {
        resources = ResourceIndex.scan(projectDirectory);
        resourcesAt = now;
      }
      return resources;
    }
  }

  private void renderTabs(EditorState state) {
    List<String> paths = state.tabs().paths();
    String active = state.tabs().activePath();
    if (paths.equals(renderedPaths) && state.dirty().equals(renderedDirty)) {
      selectTab(paths.indexOf(active));
      return;
    }
    for (String old : renderedPaths) {
      JavaLanguageServer closing = serverFor(old);
      if (closing != null && !paths.contains(old)) {
        closing.documentClosed(uriOf(old));
      }
    }
    renderedPaths = paths;
    renderedDirty = state.dirty();

    rendering = true;
    binding.tabs.removeAllTabs();
    for (String path : paths) {
      TabLayout.Tab tab = binding.tabs.newTab();
      tab.setTag(path);
      tab.setCustomView(tabView(path, state.isDirty(path)));
      binding.tabs.addTab(tab, path.equals(active));
    }
    rendering = false;
  }

  private void selectTab(int index) {
    if (index < 0) {
      return;
    }
    TabLayout.Tab tab = binding.tabs.getTabAt(index);
    if (tab != null && !tab.isSelected()) {
      rendering = true;
      tab.select();
      rendering = false;
    }
  }

  private View tabView(String path, boolean dirty) {
    ItemEditorTabBinding item = ItemEditorTabBinding.inflate(getLayoutInflater());
    String name = path.substring(path.lastIndexOf('/') + 1);
    item.title.setText(dirty ? getString(R.string.editor_tab_unsaved, name) : name);
    item.close.setOnClickListener(v -> closeTab(path));
    return item.getRoot();
  }
}
