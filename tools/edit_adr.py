import pathlib
p = pathlib.Path("docs/adr/0045-clangd-and-native-analysis.md")
s = p.read_text()
old = "open at once would take turns. Changing a setting applies at the next start of the server. clang-tidy\nfor the whole project (not only the open files) and the clang-format formatter are later steps."
assert s.count(old) == 1
new = """open at once would take turns. Changing a setting applies at the next start of the server.

## Whole-project analysis

The palette item "Check C and C++ (clang-tidy)" checks every `.c`, `.cc`, `.cpp` and `.cxx` file of
the project, not only the open ones:

- `ClangTidy` (`domain:editor`) finds the sources (build folders skipped), builds the runs in batches
  of 25 files and reads the output. With a compilation database it passes `-p`; without one, C and
  C++ files get their own `-std` and the `-I` folders. A `.clang-tidy` file of the project decides
  the checks, otherwise the same set as the clangd configuration is used.
- The terminal service gets `runNativeTool(projectDirectory, arguments)`. `NativeToolLauncher`
  allows only `clang-tidy`, only in a project directly inside the projects folder, and joins
  standard error to the output like `GitLauncher`.
- `NativeAnalyzer` (`feature:editor`) runs the batches one after another and can be cancelled. The
  result goes to `ProblemBoard.setAnalysis`, a bucket of its own, so the per-file reports of clangd do
  not replace it. The source name is `clang-tidy`.

Formatting needs no second path: clangd formats through LSP and reads the `.clang-format` file of the
project itself.
"""
p.write_text(s.replace(old, new))
