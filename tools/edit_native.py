import pathlib
def edit(path, pairs):
    p = pathlib.Path(path); s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)
edit("domain/editor/src/main/java/org/codirex/asm/domain/editor/ProblemBoard.java", [
("  private List<Problem> build = Collections.emptyList();\n  private Runnable listener;",
 "  private List<Problem> build = Collections.emptyList();\n  private List<Problem> analysis = Collections.emptyList();\n  private Runnable listener;"),
("  /** Forgets everything, for another project. */",
 """  /** Replaces the problems of the last whole-project analysis (clang-tidy). */
  public void setAnalysis(List<Problem> problems) {
    Runnable toCall;
    synchronized (lock) {
      if (problems.equals(analysis)) {
        return;
      }
      analysis = new ArrayList<>(problems);
      toCall = listener;
    }
    if (toCall != null) {
      toCall.run();
    }
  }

  /** Forgets everything, for another project. */"""),
("      if (byFile.isEmpty() && build.isEmpty()) {\n        return;\n      }\n      byFile.clear();\n      build = Collections.emptyList();",
 "      if (byFile.isEmpty() && build.isEmpty() && analysis.isEmpty()) {\n        return;\n      }\n      byFile.clear();\n      build = Collections.emptyList();\n      analysis = Collections.emptyList();"),
("      for (Problem problem : build) {\n        if (!all.contains(problem)) {\n          all.add(problem);\n        }\n      }",
 "      for (Problem problem : build) {\n        if (!all.contains(problem)) {\n          all.add(problem);\n        }\n      }\n      for (Problem problem : analysis) {\n        if (!all.contains(problem)) {\n          all.add(problem);\n        }\n      }")])
edit("terminal/protocol/src/main/aidl/org/codirex/asm/terminal/protocol/ITerminalService.aidl", [
("    /**\n     * Links the layout of a preview into an overlay package (ADR-0040)",
 """    /**
     * Runs a native analysis tool of the userland (ADR-0045; {@code arguments[0]} names it, for
     * example "clang-tidy") in {@code projectDirectory}, a project directly inside the projects
     * folder of the app. Returns the output, standard error joined, as a socket that ends with the
     * run and has a last line {@code @@ASM|exit|<code>}. Closing the descriptor stops the tool.
     * Throws IllegalStateException with the reason if it cannot start, for example because it is
     * not installed, and IllegalArgumentException for a folder or a tool that is not allowed.
     */
    ParcelFileDescriptor runNativeTool(String projectDirectory, in String[] arguments);

    /**
     * Links the layout of a preview into an overlay package (ADR-0040)""")])
T = "terminal/service/src/main/java/org/codirex/asm/terminal/service/"
edit(T + "TerminalBinder.java", [
("  private final GitLauncher git;\n  private final Runnable onIdle;", "  private final GitLauncher git;\n  private final NativeToolLauncher nativeTools;\n  private final Runnable onIdle;"),
("      GitLauncher git,\n      Runnable onIdle) {", "      GitLauncher git,\n      NativeToolLauncher nativeTools,\n      Runnable onIdle) {"),
("    this.git = git;\n    this.onIdle = onIdle;", "    this.git = git;\n    this.nativeTools = nativeTools;\n    this.onIdle = onIdle;"),
("  @Override\n  public String buildOverlay(String workDirectory, String baseApk) {",
 """  @Override
  public ParcelFileDescriptor runNativeTool(String projectDirectory, String[] arguments) {
    try {
      return bridge(nativeTools.start(projectDirectory, java.util.Arrays.asList(arguments)));
    } catch (IOException e) {
      throw new IllegalStateException(e.getMessage(), e);
    }
  }

  @Override
  public String buildOverlay(String workDirectory, String baseApk) {""")])
edit(T + "TerminalService.java", [
("            new GitLauncher(getFilesDir()),\n", "            new GitLauncher(getFilesDir()),\n            new NativeToolLauncher(getFilesDir()),\n")])
E = "feature/editor/src/main/java/org/codirex/asm/feature/editor/"
edit(E + "ClangdSupport.java", [
("""    String buildType =
        AsmSettings.choice(context, AsmSettings.NATIVE_CMAKE_TYPE, "Debug", "Debug", "Release", "RelWithDebInfo");
    Set<String> chosen = AsmSettings.preferences(context).getStringSet(AsmSettings.NATIVE_ABIS, null);
    List<String> abis = new ArrayList<>();
    for (String abi : ABI_ORDER) {
      if (chosen == null ? "arm64-v8a".equals(abi) : chosen.contains(abi)) {
        abis.add(abi);
      }
    }
    String database = ClangdConfig.findDatabase(project, buildType, abis);
""", "    String database = database(context, project);\n"),
("  private static void write(File file, String text) throws IOException {",
"""  /** The folder of the compilation database that fits the build type and ABIs of the settings, or null. */
  static String database(Context context, File project) {
    String buildType =
        AsmSettings.choice(context, AsmSettings.NATIVE_CMAKE_TYPE, "Debug", "Debug", "Release", "RelWithDebInfo");
    Set<String> chosen = AsmSettings.preferences(context).getStringSet(AsmSettings.NATIVE_ABIS, null);
    List<String> abis = new ArrayList<>();
    for (String abi : ABI_ORDER) {
      if (chosen == null ? "arm64-v8a".equals(abi) : chosen.contains(abi)) {
        abis.add(abi);
      }
    }
    return ClangdConfig.findDatabase(project, buildType, abis);
  }

  private static void write(File file, String text) throws IOException {""")])
edit(E + "EditorNavigator.java", [
("  void reportProblems(String relativePath, java.util.List<org.codirex.asm.domain.editor.Problem> problems);",
 """  void reportProblems(String relativePath, java.util.List<org.codirex.asm.domain.editor.Problem> problems);

  /** The problems clang-tidy found in the whole project (an empty list: none). */
  void reportAnalysis(java.util.List<org.codirex.asm.domain.editor.Problem> problems);""")])
edit(E + "EditorFragment.java", [
("  /** Format the shown file (the palette and the selection menu share this). */",
"""  private NativeAnalyzer analyzer;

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

  /** Format the shown file (the palette and the selection menu share this). */"""),
("  public void onDestroyView() {\n    handler.removeCallbacks(autoSave);",
 "  public void onDestroyView() {\n    if (analyzer != null) {\n      analyzer.close();\n      analyzer = null;\n    }\n    handler.removeCallbacks(autoSave);")])
edit("app/src/main/java/org/codirex/asm/WorkspaceFragment.java", [
("  /** Formats the shown file. */",
 """  /** Checks the C and C++ sources of the project with clang-tidy. */
  void analyzeNative() {
    EditorFragment editor = editor();
    if (editor != null) {
      editor.runNativeAnalysis();
    }
  }

  /** Formats the shown file. */""")])
edit("app/src/main/java/org/codirex/asm/MainActivity.java", [
("  @Override\n  public void buildProblems(List<org.codirex.asm.domain.toolchain.BuildProblem> found) {",
 "  @Override\n  public void reportAnalysis(List<org.codirex.asm.domain.editor.Problem> found) {\n    problems.setAnalysis(found);\n  }\n\n  @Override\n  public void buildProblems(List<org.codirex.asm.domain.toolchain.BuildProblem> found) {"),
("    items.add(\n        new PaletteItem(\n            getString(R.string.palette_definition),",
 """    items.add(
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
            getString(R.string.palette_definition),""")])
