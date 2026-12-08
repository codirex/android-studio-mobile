import pathlib
def edit(path, pairs):
    p = pathlib.Path(path); s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old)
        s = s.replace(old, new)
    p.write_text(s)
V = "feature/git/src/main/java/org/codirex/asm/feature/git/GitViewModel.java"
edit(V, [
("  void initialise() {",
"""  /** Gets the branches of the repository. */
  interface BranchCallback {
    void done(List<org.codirex.asm.domain.git.GitBranch> branches);
  }

  void loadBranches(BranchCallback callback) {
    runner.run(
        directory,
        GitCommands.branches(),
        null,
        out ->
            callback.done(
                out.ok()
                    ? org.codirex.asm.domain.git.GitBranch.parse(out.text())
                    : Collections.<org.codirex.asm.domain.git.GitBranch>emptyList()));
  }

  void switchTo(String branch) {
    act("switch", GitCommands.switchTo(branch), null);
  }

  void createBranch(String name) {
    act("branch", GitCommands.createBranch(name, null), null);
  }

  void deleteBranch(String name, boolean force) {
    act("branch", GitCommands.deleteBranch(name, force), null);
  }

  void merge(String branch) {
    act("merge", GitCommands.merge(branch), null);
  }

  void stash() {
    act("stash", GitCommands.stashPush(null), null);
  }

  void stashPop() {
    act("stash", GitCommands.stashPop(0), null);
  }

  void initialise() {"""),
])
edit("feature/git/src/main/java/org/codirex/asm/feature/git/GitFragment.java", [
("    binding.fetch.setOnClickListener(v -> model.fetch());",
 "    binding.branch.setOnClickListener(\n        v -> new GitBranchesSheet().show(getChildFragmentManager(), \"branches\"));\n    binding.fetch.setOnClickListener(v -> model.fetch());")])
