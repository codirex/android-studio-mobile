package org.codirex.asm;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.Menu;
import android.view.View;
import android.view.MenuItem;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.fragment.app.Fragment;
import dagger.hilt.android.AndroidEntryPoint;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import org.codirex.asm.databinding.ActivityMainBinding;
import org.codirex.asm.domain.project.ProjectName;
import org.codirex.asm.domain.toolchain.GradleTask;
import org.codirex.asm.feature.build.BuildFragment;
import org.codirex.asm.feature.build.BuildNavigator;
import org.codirex.asm.feature.editor.EditorNavigator;
import org.codirex.asm.feature.filetree.FileTreeNavigator;
import org.codirex.asm.feature.git.CloneFragment;
import org.codirex.asm.feature.git.GitFragment;
import org.codirex.asm.feature.git.GitNavigator;
import org.codirex.asm.feature.git.GitSettingsFragment;
import org.codirex.asm.feature.project.CreateProjectFragment;
import org.codirex.asm.feature.project.ProjectListFragment;
import org.codirex.asm.feature.project.ProjectNavigator;
import org.codirex.asm.feature.project.TemplateEditFragment;
import org.codirex.asm.feature.project.TemplateListFragment;
import org.codirex.asm.feature.sdk.SdkFragment;
import org.codirex.asm.feature.onboarding.OnboardingFragment;
import org.codirex.asm.feature.onboarding.OnboardingNavigator;
import org.codirex.asm.feature.settings.SettingsHomeFragment;
import org.codirex.asm.feature.settings.SettingsNavigator;
import org.codirex.asm.feature.terminal.TerminalFragment;
import org.codirex.asm.feature.environment.EnvironmentFragment;
import org.codirex.asm.feature.plugins.PluginsFragment;
import org.codirex.asm.feature.toolchain.ToolchainFragment;
import org.codirex.asm.feature.toolchain.ToolchainNavigator;

/**
 * The single activity. It hosts the screens of the features and implements their navigation
 * contracts (ADR-0010), so features never reference each other.
 */
@AndroidEntryPoint
public final class MainActivity extends AppCompatActivity
    implements ProjectNavigator,
        GitNavigator,
        FileTreeNavigator,
        EditorNavigator,
        ToolchainNavigator,
        SettingsNavigator,
        OnboardingNavigator,
        BuildNavigator,
        ProblemsFragment.Host,
        SearchFragment.Host,
        ResourcesFragment.Host,
        DesignerFragment.Host,
        CommandPaletteFragment.Host,
        PluginsFragment.Host {

  private static final String TASK_BUILD = "build";

  private ActivityMainBinding binding;

  /** The problems of the open project, from the language servers and the last build. */
  private final org.codirex.asm.domain.editor.ProblemBoard problems =
      new org.codirex.asm.domain.editor.ProblemBoard();

  private String problemsProject;
  // Whether the plugins were told a project is open (they are told when it closes).
  private boolean pluginProjectOpen;

  /** The plugins (ADR-0049): their commands show in the palette. */
  private PluginSupport plugins;

  private PluginsController pluginsController;
  private CatalogController catalogController;

  /** The tasks that are working now (a build, a Gradle sync); the toolbar runs while there is one. */
  private final Set<String> busy = new HashSet<>();

  @Override
  protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    problems.setListener(() -> runOnUiThread(this::problemsChanged));
    binding = ActivityMainBinding.inflate(getLayoutInflater());
    setContentView(binding.getRoot());
    setSupportActionBar(binding.toolbar);
    binding.projectChip.setOnClickListener(v -> showPalette());

    getSupportFragmentManager().addOnBackStackChangedListener(this::updateUpButton);
    // The home screen draws its own header (the design has no toolbar there); the rest keep it.
    getSupportFragmentManager()
        .registerFragmentLifecycleCallbacks(
            new androidx.fragment.app.FragmentManager.FragmentLifecycleCallbacks() {
              @Override
              public void onFragmentStarted(
                  androidx.fragment.app.FragmentManager manager, Fragment fragment) {
                if (fragment.getId() == R.id.container) {
                  setHomeChrome(fragment instanceof ProjectListFragment);
                }
              }
            },
            false);
    if (savedInstanceState == null) {
      getSupportFragmentManager()
          .beginTransaction()
          .replace(
              R.id.container,
              org.codirex.asm.core.preferences.AsmSettings.onboardingDone(this)
                  ? new ProjectListFragment()
                  : new OnboardingFragment())
          .commit();
    }
    updateUpButton();
    plugins =
        new PluginSupport(
            this,
            new PluginSupport.Screen() {
              @Override
              public WorkspaceFragment workspace() {
                return MainActivity.this.workspace();
              }

              @Override
              public File projectDirectory() {
                return problemsProject == null
                    ? null
                    : new File(getFilesDir(), "projects/" + problemsProject);
              }

              @Override
              public void changed() {}

              @Override
              public void showPanel(String pluginId, String panelId, String title) {
                getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.container, PluginPanelFragment.of(pluginId, panelId, title))
                    .addToBackStack(null)
                    .commit();
              }
            });
    plugins.start();
  }

  @Override
  protected void onDestroy() {
    if (plugins != null) {
      plugins.stop();
    }
    super.onDestroy();
  }

  @Override
  public boolean onCreateOptionsMenu(Menu menu) {
    getMenuInflater().inflate(R.menu.main, menu);
    return true;
  }

  @Override
  public boolean onPrepareOptionsMenu(Menu menu) {
    // The terminal opens in the folder of the open project, so it is offered only inside one.
    MenuItem terminal = menu.findItem(R.id.action_terminal);
    if (terminal != null) {
      terminal.setVisible(workspace() != null);
    }
    MenuItem palette = menu.findItem(R.id.action_palette);
    if (palette != null) {
      palette.setVisible(workspace() != null);
    }
    MenuItem run = menu.findItem(R.id.action_run);
    if (run != null) {
      run.setVisible(workspace() != null);
      showRunState(run);
    }
    // Gradle tasks run in the folder of the open project, like the terminal.
    MenuItem gradle = menu.findItem(R.id.action_gradle);
    if (gradle != null) {
      gradle.setVisible(workspace() != null);
    }
    // The template manager is offered on the project list, where a new project starts.
    MenuItem templates = menu.findItem(R.id.action_templates);
    if (templates != null) {
      Fragment current = getSupportFragmentManager().findFragmentById(R.id.container);
      templates.setVisible(current instanceof ProjectListFragment);
    }
    MenuItem toolchain = menu.findItem(R.id.action_toolchain);
    if (toolchain != null) {
      Fragment current = getSupportFragmentManager().findFragmentById(R.id.container);
      toolchain.setVisible(current instanceof ProjectListFragment);
    }
    MenuItem sdk = menu.findItem(R.id.action_sdk);
    if (sdk != null) {
      Fragment current = getSupportFragmentManager().findFragmentById(R.id.container);
      sdk.setVisible(current instanceof ProjectListFragment);
    }
    MenuItem environment = menu.findItem(R.id.action_environment);
    if (environment != null) {
      Fragment current = getSupportFragmentManager().findFragmentById(R.id.container);
      environment.setVisible(current instanceof ProjectListFragment);
    }
    return super.onPrepareOptionsMenu(menu);
  }

  @Override
  public boolean onOptionsItemSelected(MenuItem item) {
    if (item.getItemId() == R.id.action_terminal) {
      showTerminal();
      return true;
    }
    if (item.getItemId() == R.id.action_palette) {
      showPalette();
      return true;
    }
    if (item.getItemId() == R.id.action_run) {
      Fragment current = getSupportFragmentManager().findFragmentById(R.id.container);
      if (busy.contains(TASK_BUILD) && current instanceof BuildFragment) {
        ((BuildFragment) current).stopBuild();
      } else {
        runProject();
      }
      return true;
    }
    if (item.getItemId() == R.id.action_gradle) {
      showGradleTasks();
      return true;
    }
    if (item.getItemId() == R.id.action_templates) {
      showTemplates();
      return true;
    }
    if (item.getItemId() == R.id.action_toolchain) {
      showToolchain();
      return true;
    }
    if (item.getItemId() == R.id.action_sdk) {
      showSdk();
      return true;
    }
    if (item.getItemId() == R.id.action_environment) {
      showEnvironment();
      return true;
    }
    if (item.getItemId() == R.id.action_settings) {
      showSettings();
      return true;
    }
    return super.onOptionsItemSelected(item);
  }

  @Override
  public boolean onSupportNavigateUp() {
    if (getSupportFragmentManager().popBackStackImmediate()) {
      return true;
    }
    return super.onSupportNavigateUp();
  }

  @Override
  public void showCreateProject() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new CreateProjectFragment())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void showCloneProject() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new CloneFragment())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void onCloned(String folderName) {
    getSupportFragmentManager().popBackStack();
    if (ProjectName.validate(folderName).isValid()) {
      showProject(ProjectName.of(folderName));
    }
  }

  @Override
  public void showProject(ProjectName name) {
    if (!name.value().equals(problemsProject)) {
      problems.clear();
      problemsProject = name.value();
    }
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, WorkspaceFragment.newInstance(name))
        .addToBackStack(null)
        .commit();
    if (plugins != null) {
      pluginProjectOpen = true;
      plugins.projectOpened(new File(getFilesDir(), "projects/" + name.value()));
    }
  }

  @Override
  public void onProjectCreated() {
    getSupportFragmentManager().popBackStack();
  }

  @Override
  public void showTemplates() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new TemplateListFragment())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void showTemplateEditor(String templateId) {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, TemplateEditFragment.newInstance(templateId))
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void onTemplateSaved() {
    getSupportFragmentManager().popBackStack();
  }

  @Override
  public void onOnboardingFinished() {
    showProjectList();
  }

  @Override
  public void onOnboardingCreateProject() {
    showProjectList();
    showCreateProject();
  }

  @Override
  public void onOnboardingOpenSettings() {
    showProjectList();
    showSettings();
  }

  /** The start screen, replacing whatever is shown (the onboarding is not a place to go back to). */
  private void showProjectList() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new ProjectListFragment())
        .commit();
    getSupportFragmentManager().executePendingTransactions();
  }

  /** The settings: a list of groups, each of which opens its own page (ADR-0042). */
  @Override
  public void showSettings() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new SettingsHomeFragment())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void showGitSettings() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new GitSettingsFragment())
        .addToBackStack(null)
        .commit();
  }

  /** The plugins screen: install, switch off and remove plugins (ADR-0049). */
  void showPlugins() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new PluginsFragment())
        .addToBackStack(null)
        .commit();
  }

  /** The plugins, for a panel to ask for its fragment. */
  PluginSupport pluginSupport() {
    return plugins;
  }

  @Override
  public void showPluginSettings(String pluginId) {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, org.codirex.asm.feature.plugins.PluginSettingsFragment.of(pluginId))
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void showCatalog() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new org.codirex.asm.feature.plugins.CatalogFragment())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public org.codirex.asm.feature.plugins.CatalogHost catalogHost() {
    if (catalogController == null) {
      catalogController = new CatalogController(this, plugins);
    }
    return catalogController;
  }

  @Override
  public org.codirex.asm.feature.plugins.PluginsHost pluginsHost() {
    if (pluginsController == null) {
      pluginsController = new PluginsController(this, plugins);
    }
    return pluginsController;
  }

  @Override
  public void showEnvironment() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new EnvironmentFragment())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void showSdk() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new SdkFragment())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void showToolchain() {
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new ToolchainFragment())
        .addToBackStack(null)
        .commit();
  }

  /** Installs a package of the userland by running the package manager in a terminal (ADR-0027). */
  @Override
  public void installPackage(String packageName) {
    // The names come from the domain's offers; the check keeps anything else out of the command.
    if (!packageName.matches("[a-z0-9][a-z0-9.+-]*")) {
      return;
    }
    File home = new File(getFilesDir(), "home");
    getSupportFragmentManager()
        .beginTransaction()
        .replace(
            R.id.container,
            TerminalFragment.newInstance(home.getPath(), "pkg install -y " + packageName))
        .addToBackStack(null)
        .commit();
  }

  @Override
  public void openFile(ProjectName project, String relativePath) {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.openFile(relativePath);
    }
  }

  @Override
  public void pathDeleted(ProjectName project, String relativePath) {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.pathDeleted(relativePath);
    }
  }

  @Override
  public void pathRenamed(ProjectName project, String oldPath, String newPath) {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.pathRenamed(oldPath, newPath);
    }
  }

  @Override
  public void reportProblems(
      String relativePath, List<org.codirex.asm.domain.editor.Problem> found) {
    problems.setFile(relativePath, found);
  }

  @Override
  public void reportAnalysis(List<org.codirex.asm.domain.editor.Problem> found) {
    problems.setAnalysis(found);
  }

  @Override
  public void buildProblems(List<org.codirex.asm.domain.toolchain.BuildProblem> found) {
    String root =
        problemsProject == null
            ? null
            : new File(getFilesDir(), "projects/" + problemsProject).getPath() + "/";
    List<org.codirex.asm.domain.editor.Problem> converted = new ArrayList<>();
    for (org.codirex.asm.domain.toolchain.BuildProblem b : found) {
      String path = b.file();
      if (root != null && path.startsWith(root)) {
        path = path.substring(root.length());
      }
      converted.add(
          new org.codirex.asm.domain.editor.Problem(
              b.severity() == org.codirex.asm.domain.toolchain.BuildProblem.Severity.ERROR
                  ? org.codirex.asm.domain.editor.Problem.Severity.ERROR
                  : org.codirex.asm.domain.editor.Problem.Severity.WARNING,
              "Gradle",
              path,
              b.line(),
              b.column(),
              b.message()));
    }
    problems.setBuild(converted);
  }

  /** The board changed: the dock's badge and the Problems screen, when shown, follow. */
  private void problemsChanged() {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.setProblemCount(problems.badge());
    }
    Fragment current = getSupportFragmentManager().findFragmentById(R.id.container);
    if (current instanceof ProblemsFragment) {
      ((ProblemsFragment) current).refresh();
    }
  }

  /** What the dock's badge shows now. */
  int problemBadge() {
    return problems.badge();
  }

  /** Shows the problems of the open project on their own screen. */
  void showProblems() {
    if (workspace() == null) {
      return;
    }
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new ProblemsFragment())
        .addToBackStack(null)
        .commit();
  }

  /** Shows the search of the text of the open project on its own screen. */
  void showSearch() {
    if (workspace() == null) {
      return;
    }
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new SearchFragment())
        .addToBackStack(null)
        .commit();
  }

  /** Shows the resources manager: the strings, colors and other values of the open project. */
  void showResources() {
    WorkspaceFragment workspace = workspace();
    if (workspace == null) {
      return;
    }
    workspace.saveOpenFiles();
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, new ResourcesFragment())
        .addToBackStack(null)
        .commit();
  }

  /** Shows the layout designer for the layout file that is open in the editor. */
  void showDesigner() {
    WorkspaceFragment workspace = workspace();
    if (workspace == null) {
      return;
    }
    String shown = workspace.shownFile();
    if (shown == null || !shown.endsWith(".xml") || !shown.contains("/res/layout")) {
      android.widget.Toast.makeText(this, R.string.designer_not_layout, android.widget.Toast.LENGTH_SHORT).show();
      return;
    }
    workspace.saveOpenFiles();
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, DesignerFragment.newInstance(shown))
        .addToBackStack(null)
        .commit();
  }

  /** Shows the drawables of the project, with their editor. */
  void showDrawables() {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.saveOpenFiles();
    }
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, DrawablesFragment.newInstance())
        .addToBackStack(null)
        .commit();
  }

  @Override
  public File designerProjectDirectory() {
    return new File(getFilesDir(), "projects/" + problemsProject);
  }

  @Override
  public void designerChanged(String relativePath) {
    resourcesChanged(java.util.Collections.singletonList(relativePath));
  }

  @Override
  public File resourcesProjectDirectory() {
    return new File(getFilesDir(), "projects/" + problemsProject);
  }

  @Override
  public void resourcesChanged(java.util.List<String> files) {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.filesChanged(files);
    }
  }

  @Override
  public File searchProjectDirectory() {
    return new File(getFilesDir(), "projects/" + problemsProject);
  }

  /** Goes back from the search screen to the project and opens the file at the line. */
  @Override
  public void searchOpen(String relativePath, int line) {
    problemOpen(relativePath, line);
  }

  @Override
  public org.codirex.asm.domain.editor.ProblemBoard problemBoard() {
    return problems;
  }

  /** Goes back from the problems screen to the project and opens the file at the line. */
  @Override
  public void problemOpen(String relativePath, int line) {
    getSupportFragmentManager().popBackStackImmediate();
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.openFile(relativePath, line);
    }
  }

  @Override
  public void buildRunning(boolean running) {
    taskChanged(TASK_BUILD, running);
  }

  @Override
  public void taskChanged(String task, boolean running) {
    boolean changed = running ? busy.add(task) : busy.remove(task);
    if (!changed) {
      return;
    }
    binding.toolbarProgress.setVisibility(busy.isEmpty() ? View.INVISIBLE : View.VISIBLE);
    invalidateOptionsMenu();
  }

  /** The Run button is checked, and a red square, while a build runs: it then stops the build. */
  private void showRunState(MenuItem run) {
    boolean building = busy.contains(TASK_BUILD);
    run.setChecked(building);
    run.setTitle(building ? R.string.action_stop : R.string.action_run);
    Drawable icon = AppCompatResources.getDrawable(this, R.drawable.ic_action_run);
    if (icon != null) {
      icon.setState(building ? new int[] {android.R.attr.state_checked} : new int[0]);
      run.setIcon(icon.getCurrent());
    }
  }

  @Override
  public void showBuild(String task) {
    if (workspace() != null && GradleTask.isValidName(task)) {
      runGradle(new GradleTask(task));
    }
  }

  @Override
  public void showFileTree() {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.showFiles();
    }
  }

  /** Opens a terminal in the folder of the open project (ADR-0012: files/projects/&lt;name&gt;). */
  void showTerminal() {
    WorkspaceFragment workspace = workspace();
    if (workspace == null) {
      return;
    }
    File directory = new File(getFilesDir(), "projects/" + workspace.project().value());
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, TerminalFragment.newInstance(directory.getPath()))
        .addToBackStack(null)
        .commit();
  }

  /** Opens git for the open project: changes, commit, history (ADR-0044). */
  void showGit() {
    WorkspaceFragment workspace = workspace();
    if (workspace == null) {
      return;
    }
    File directory = new File(getFilesDir(), "projects/" + workspace.project().value());
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, GitFragment.newInstance(directory.getPath()))
        .addToBackStack(null)
        .commit();
  }

  /**
   * Offers the common Gradle tasks of the open project and runs the chosen one on the build screen,
   * which shows the parsed output (ADR-0032).
   */
  void showGradleTasks() {
    if (workspace() == null) {
      return;
    }
    final List<GradleTask> tasks = GradleTask.common();
    CharSequence[] labels = new CharSequence[tasks.size()];
    for (int i = 0; i < labels.length; i++) {
      labels[i] = tasks.get(i).name();
    }
    new AlertDialog.Builder(this)
        .setTitle(R.string.gradle_title)
        .setItems(labels, (dialog, which) -> runGradle(tasks.get(which)))
        .show();
  }

  private void runGradle(GradleTask task) {
    WorkspaceFragment workspace = workspace();
    if (workspace == null) {
      return;
    }
    File directory = new File(getFilesDir(), "projects/" + workspace.project().value());
    getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, BuildFragment.newInstance(directory.getPath(), task.name()))
        .addToBackStack(null)
        .commit();
  }

  /** Goes back from the build screen to the project that owns the file and opens it there. */
  @Override
  public void openBuildFile(String absolutePath, int line) {
    String root = new File(getFilesDir(), "projects").getPath() + "/";
    if (!absolutePath.startsWith(root)) {
      return;
    }
    String inside = absolutePath.substring(root.length());
    int slash = inside.indexOf('/');
    if (slash <= 0 || slash == inside.length() - 1) {
      return;
    }
    getSupportFragmentManager().popBackStackImmediate();
    WorkspaceFragment workspace = workspace();
    if (workspace != null && workspace.project().value().equals(inside.substring(0, slash))) {
      workspace.openFile(inside.substring(slash + 1), line);
    }
  }

  /** The Run button: builds the debug APK of the open project on the build screen. */
  private void runProject() {
    GradleTask chosen = null;
    for (GradleTask task : GradleTask.common()) {
      if (task.name().equals("assembleDebug")) {
        chosen = task;
        break;
      }
    }
    if (chosen != null) {
      runGradle(chosen);
    } else {
      showGradleTasks();
    }
  }

  /** Opens the command palette over the open project. */
  private void showPalette() {
    if (workspace() == null) {
      return;
    }
    new CommandPaletteFragment().show(getSupportFragmentManager(), "palette");
  }

  @Override
  public void paletteSymbols(
      java.util.function.Consumer<java.util.List<org.codirex.asm.domain.lsp.DocumentSymbol>> done) {
    WorkspaceFragment workspace = workspace();
    if (workspace == null) {
      done.accept(null);
    } else {
      workspace.symbols(done);
    }
  }

  @Override
  public void paletteWorkspaceSymbols(
      String query,
      java.util.function.Consumer<java.util.List<org.codirex.asm.domain.lsp.WorkspaceSymbol>> done) {
    WorkspaceFragment workspace = workspace();
    if (workspace == null) {
      done.accept(null);
    } else {
      workspace.workspaceSymbols(query, done);
    }
  }

  @Override
  public void paletteOpenFileAt(String relativePath, int line) {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.openFile(relativePath, line);
    }
  }

  @Override
  public void paletteGoTo(int line, int column) {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.goTo(line, column);
    }
  }

  @Override
  public File paletteProjectDirectory() {
    WorkspaceFragment workspace = workspace();
    return workspace == null
        ? null
        : new File(getFilesDir(), "projects/" + workspace.project().value());
  }

  @Override
  public void paletteOpenFile(String relativePath) {
    WorkspaceFragment workspace = workspace();
    if (workspace != null) {
      workspace.openFile(relativePath);
    }
  }

  /** The commands of the palette. The editor commands do nothing when no file is shown. */
  @Override
  public List<PaletteItem> paletteCommands() {
    String server = getString(R.string.palette_language_server);
    List<PaletteItem> items = new ArrayList<>();
    items.add(
        new PaletteItem(
            getString(R.string.palette_run), "assembleDebug", R.drawable.ic_palette_run, this::runProject));
    items.add(
        new PaletteItem(
            getString(R.string.palette_format),
            server,
            R.drawable.ic_palette_format,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.format();
              }
            }));
    items.add(
        new PaletteItem(
            getString(R.string.palette_native_analyze),
            server,
            R.drawable.ic_dock_problems,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.analyzeNative();
              }
            }));
    items.add(
        new PaletteItem(
            getString(R.string.palette_definition),
            server,
            R.drawable.ic_palette_definition,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.definition();
              }
            }));
    items.add(
        new PaletteItem(
            getString(R.string.palette_quickfix),
            server,
            R.drawable.ic_palette_info,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.quickFix();
              }
            }));
    items.add(
        new PaletteItem(
            getString(R.string.palette_generate),
            server,
            R.drawable.ic_palette_symbol,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.generate();
              }
            }));
    items.add(
        new PaletteItem(
            getString(R.string.palette_organize),
            server,
            R.drawable.ic_palette_format,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.organizeImports();
              }
            }));
    items.add(
        new PaletteItem(
            getString(R.string.palette_rename),
            server,
            R.drawable.ic_palette_info,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.rename();
              }
            }));
    items.add(
        new PaletteItem(
            getString(R.string.palette_info),
            server,
            R.drawable.ic_palette_info,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.info();
              }
            }));
    items.add(
        new PaletteItem(
            getString(R.string.palette_search), "", R.drawable.ic_palette_search, this::showSearch));
    items.add(
        new PaletteItem(
            getString(R.string.palette_designer),
            "",
            R.drawable.ic_palette_resources,
            this::showDesigner));
    items.add(
        new PaletteItem(
            getString(R.string.palette_drawables),
            "",
            R.drawable.ic_palette_resources,
            this::showDrawables));
    items.add(
        new PaletteItem(
            getString(R.string.palette_resources),
            "",
            R.drawable.ic_palette_resources,
            this::showResources));
    items.add(
        new PaletteItem(
            getString(R.string.palette_problems), "", R.drawable.ic_dock_problems, this::showProblems));
    items.add(
        new PaletteItem(
            getString(R.string.palette_gradle), "", R.drawable.ic_dock_build, this::showGradleTasks));
    items.add(
        new PaletteItem(
            getString(R.string.palette_sync),
            "",
            R.drawable.ic_dock_build,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.sync();
              }
            }));
    items.add(
        new PaletteItem(
            getString(R.string.palette_terminal), "", R.drawable.ic_dock_terminal, this::showTerminal));
    items.add(new PaletteItem(getString(R.string.palette_git), "", R.drawable.ic_git, this::showGit));
    items.add(
        new PaletteItem(
            getString(R.string.palette_files),
            "",
            R.drawable.ic_dock_files,
            () -> {
              WorkspaceFragment workspace = workspace();
              if (workspace != null) {
                workspace.showFiles();
              }
            }));
    items.add(new PaletteItem(getString(R.string.palette_sdk), "", R.drawable.ic_dock_build, this::showSdk));
    items.add(
        new PaletteItem(
            getString(R.string.palette_toolchain), "", R.drawable.ic_dock_build, this::showToolchain));
    items.add(
        new PaletteItem(
            getString(R.string.palette_environment),
            "",
            R.drawable.ic_dock_terminal,
            this::showEnvironment));
    items.add(
        new PaletteItem(
            getString(R.string.palette_settings), "", R.drawable.ic_dock_build, this::showSettings));
    items.add(
        new PaletteItem(
            getString(R.string.palette_plugins), "", R.drawable.ic_palette_plugins, this::showPlugins));
    if (plugins != null) {
      items.addAll(plugins.paletteItems(R.drawable.ic_palette_run));
    }
    return items;
  }

  /** The open project's workspace, or null when another screen is shown. */
  private WorkspaceFragment workspace() {
    Fragment current = getSupportFragmentManager().findFragmentById(R.id.container);
    return current instanceof WorkspaceFragment ? (WorkspaceFragment) current : null;
  }

  /** Hides the toolbar and the line under it on the home screen, shows them elsewhere. */
  private void setHomeChrome(boolean home) {
    int visibility = home ? View.GONE : View.VISIBLE;
    binding.toolbar.setVisibility(visibility);
    binding.toolbarLine.setVisibility(visibility);
  }

  private void updateUpButton() {
    if (pluginProjectOpen
        && getSupportFragmentManager().findFragmentById(R.id.container) instanceof ProjectListFragment) {
      // Back on the home screen: the project was closed. Other screens of a project (build, settings) keep it open.
      pluginProjectOpen = false;
      if (plugins != null) {
        plugins.projectClosed();
      }
    }
    ActionBar bar = getSupportActionBar();
    if (bar != null) {
      bar.setDisplayHomeAsUpEnabled(getSupportFragmentManager().getBackStackEntryCount() > 0);
      WorkspaceFragment open = workspace();
      bar.setTitle(open != null ? "" : getString(R.string.app_name));
      binding.projectChip.setVisibility(open != null ? View.VISIBLE : View.GONE);
      if (open != null) {
        binding.projectChip.setText(open.project().value());
      }
    }
    invalidateOptionsMenu();
  }
}
