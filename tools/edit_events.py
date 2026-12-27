import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:60], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


edit("feature/build/build.gradle.kts", [
    ('    implementation(project(":domain:toolchain"))\n',
     '    implementation(project(":domain:toolchain"))\n    implementation(project(":domain:common"))\n'),
])

B = "feature/build/src/main/java/org/codirex/asm/feature/build/BuildViewModel.java"
edit(B, [
    ("import org.codirex.asm.core.preferences.AsmSettings;\nimport org.codirex.asm.domain.toolchain.GradleOutputParser;\n",
     "import org.codirex.asm.core.preferences.AsmSettings;\nimport org.codirex.asm.domain.common.AppEvents;\n"
     "import org.codirex.asm.domain.toolchain.BuildReport;\nimport org.codirex.asm.domain.toolchain.GradleOutputParser;\n"),
    ("    synchronized (lock) {\n      closeOutput();\n    }\n    publish(parser, tail, true, error);\n  }\n",
     "    boolean wasStopped;\n    synchronized (lock) {\n      wasStopped = stopped;\n      closeOutput();\n    }\n"
     "    publish(parser, tail, true, error);\n    if (!wasStopped) {\n"
     "      // The plugins hear about a build that ran to its end, not about one the person stopped (ADR-0049).\n"
     "      AppEvents.shared()\n          .buildFinished(error.isEmpty() && parser.report().status() == BuildReport.Status.SUCCESS);\n"
     "    }\n  }\n"),
])

E = "feature/editor/src/main/java/org/codirex/asm/feature/editor/EditorViewModel.java"
edit(E, [
    ("import org.codirex.asm.core.preferences.AsmSettings;\nimport org.codirex.asm.domain.editor.EditorTabs;\n",
     "import org.codirex.asm.core.preferences.AsmSettings;\nimport org.codirex.asm.domain.common.AppEvents;\nimport org.codirex.asm.domain.editor.EditorTabs;\n"),
    ("          if (outcome.isSuccess()) {\n            int now = edits.containsKey(path) ? edits.get(path) : 0;\n",
     "          if (outcome.isSuccess()) {\n            AppEvents.shared().fileSaved(path);\n            int now = edits.containsKey(path) ? edits.get(path) : 0;\n"),
])

P = "app/src/main/java/org/codirex/asm/PluginSupport.java"
edit(P, [
    ("import java.util.function.Consumer;\n", "import java.util.function.Consumer;\nimport org.codirex.asm.domain.common.AppEvents;\n"),
    (" * project, and a plugin's panels open from the palette. The build and save events are not\n * delivered yet; a plugin that asks for them is told in the log, nothing more.\n",
     " * project, and a plugin's panels open from the palette. Events: the activity reports a project\n * that was opened or closed; a saved file and a finished build arrive through {@link AppEvents}.\n"),
    ("  private final List<Runnable> closed = new ArrayList<>();\n",
     "  private final List<Runnable> closed = new ArrayList<>();\n  private final List<Consumer<String>> saved = new ArrayList<>();\n"
     "  private final List<Consumer<Boolean>> built = new ArrayList<>();\n  private final List<Runnable> eventStops = new ArrayList<>();\n"),
    ("  void start() {\n    for (String problem : host.loadAll()) {\n",
     "  void start() {\n    eventStops.add(AppEvents.shared().onFileSaved(this::fileSaved));\n"
     "    eventStops.add(AppEvents.shared().onBuildFinished(this::buildFinished));\n    for (String problem : host.loadAll()) {\n"),
    ("  void stop() {\n    host.unloadAll();\n",
     "  void stop() {\n    for (Runnable stopListening : eventStops) {\n      stopListening.run();\n    }\n    eventStops.clear();\n    host.unloadAll();\n"),
    ("  void projectClosed() {\n    for (Runnable listener : new ArrayList<>(closed)) {\n      listener.run();\n    }\n  }\n",
     "  void projectClosed() {\n    for (Runnable listener : new ArrayList<>(closed)) {\n      listener.run();\n    }\n  }\n\n"
     "  // The events below can be raised on any thread; the plugins hear them on the main thread.\n"
     "  private void fileSaved(String path) {\n    main.post(\n        () -> {\n          for (Consumer<String> listener : new ArrayList<>(saved)) {\n            listener.accept(path);\n          }\n        });\n  }\n\n"
     "  private void buildFinished(boolean success) {\n    main.post(\n        () -> {\n          for (Consumer<Boolean> listener : new ArrayList<>(built)) {\n            listener.accept(success);\n          }\n        });\n  }\n"),
    ('    Log.i(TAG, "file-saved events are not delivered yet");\n    return () -> {};\n',
     "    saved.add(listener);\n    return () -> saved.remove(listener);\n"),
    ('    Log.i(TAG, "build events are not delivered yet");\n    return () -> {};\n',
     "    built.add(listener);\n    return () -> built.remove(listener);\n"),
])

M = "app/src/main/java/org/codirex/asm/MainActivity.java"
edit(M, [
    ("  private String problemsProject;\n", "  private String problemsProject;\n  // Whether the plugins were told a project is open (they are told when it closes).\n  private boolean pluginProjectOpen;\n"),
    ("    if (plugins != null) {\n      plugins.projectOpened(new File(getFilesDir(), \"projects/\" + name.value()));\n    }\n",
     "    if (plugins != null) {\n      pluginProjectOpen = true;\n      plugins.projectOpened(new File(getFilesDir(), \"projects/\" + name.value()));\n    }\n"),
    ("  private void updateUpButton() {\n    ActionBar bar = getSupportActionBar();\n",
     "  private void updateUpButton() {\n    if (pluginProjectOpen\n        && getSupportFragmentManager().findFragmentById(R.id.container) instanceof ProjectListFragment) {\n"
     "      // Back on the home screen: the project was closed. Other screens of a project (build, settings) keep it open.\n"
     "      pluginProjectOpen = false;\n      if (plugins != null) {\n        plugins.projectClosed();\n      }\n    }\n    ActionBar bar = getSupportActionBar();\n"),
])

D = pathlib.Path("docs/plugins.md")
s = D.read_text()
assert s.endswith("\n")
s += """
## Events

A plugin with the `events` permission can listen through `PluginContext.events()`. The listeners run on
the main thread, and each call is guarded like every other call into a plugin (three failures switch
the plugin off).

| Listener | When | Argument |
|---|---|---|
| `onProjectOpened` | a project was opened from the list | the project's folder |
| `onProjectClosed` | the person went back to the project list | none |
| `onFileSaved` | the editor wrote a file (also an auto-save) | the path relative to the project |
| `onBuildFinished` | a Gradle build of the build screen ran to its end; a build the person stopped is not reported | `true` when it succeeded |

A file the plugin itself writes with `writeProjectFile` is not reported as saved, so a plugin cannot
trigger itself. Saves from the layout designer, the drawable editor and the resources manager are not
reported yet; only the editor's.
"""
D.write_text(s)
print("ok")
