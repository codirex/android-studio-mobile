import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


VM = "feature/editor/src/main/java/org/codirex/asm/feature/editor/EditorViewModel.java"
edit(VM, [
    ("import java.util.HashSet;\n", ""),
    ("import java.util.Set;\n", ""),
    (
        """  /** Documents with a save running, and the newest text waiting behind it. */
  private final Set<String> saving = new HashSet<>();

  private final Map<String, String> queued = new HashMap<>();
""",
        """  /**
   * The saves that run and the text waiting behind each, and whether a save is still about the
   * document it started with (a delete, a rename or a rewrite on disk makes it stale).
   */
  private final SaveBook saves = new SaveBook();
""",
    ),
    (
        """    String prefix = path + "/";
    boolean changed = false;
    for (String open : new ArrayList<>(s.tabs().paths())) {
      if (open.equals(path) || open.startsWith(prefix)) {
        queued.remove(open);
        s = removeTab(s, open);""",
        """    String prefix = path + "/";
    boolean changed = false;
    // A save that is queued or running must not write the deleted file again.
    saves.invalidateUnder(path, s.tabs().paths());
    for (String open : new ArrayList<>(s.tabs().paths())) {
      if (open.equals(path) || open.startsWith(prefix)) {
        s = removeTab(s, open);""",
    ),
    (
        """    List<String> reload = new ArrayList<>();
    for (String path : before.tabs().paths()) {
      String moved = EditorTabs.remapPath(path, from, to);
      if (!moved.equals(path) && before.isLoading(path)) {
        reload.add(moved);
      }
    }
    remapKeys(buffers, from, to);
    remapKeys(edits, from, to);
    remapKeys(queued, from, to);
    setState(before.renamed(from, to));
    for (String path : reload) {
      load(path, false);
    }""",
        """    List<String> reload = new ArrayList<>();
    // The texts that waited for the old names start again under the new ones; whatever is running
    // for an old name is stale and must not write it again.
    Map<String, String> carried = saves.takeWaitingUnder(from);
    saves.invalidateUnder(from, before.tabs().paths());
    for (String path : before.tabs().paths()) {
      String moved = EditorTabs.remapPath(path, from, to);
      if (!moved.equals(path)) {
        saves.invalidate(moved);
        if (before.isLoading(path)) {
          reload.add(moved);
        }
      }
    }
    remapKeys(buffers, from, to);
    remapKeys(edits, from, to);
    setState(before.renamed(from, to));
    for (Map.Entry<String, String> entry : carried.entrySet()) {
      save(EditorTabs.remapPath(entry.getKey(), from, to), entry.getValue());
    }
    for (String path : reload) {
      load(path, false);
    }""",
    ),
    (
        """    buffers.remove(path);
    edits.remove(path);
    queued.remove(path);
    setState(s.loadingStarted(path));""",
        """    buffers.remove(path);
    edits.remove(path);
    saves.invalidate(path);
    setState(s.loadingStarted(path));""",
    ),
    (
        """  private void save(String path, String text) {
    if (saving.contains(path)) {
      queued.put(path, text);
      return;
    }
    saving.add(path);
    final int version = edits.containsKey(path) ? edits.get(path) : 0;
    this.<Boolean>runAsync(
        checkpoint -> {
          documents.write(project, path, text);
          return Boolean.TRUE;
        },
        outcome -> {
          saving.remove(path);
          EditorState s = state.get();""",
        """  private void save(String path, String text) {
    final int generation = saves.request(path, text);
    if (generation == SaveBook.NOT_NOW) {
      return;
    }
    final int version = edits.containsKey(path) ? edits.get(path) : 0;
    this.<Boolean>runAsync(
        checkpoint -> {
          // Asked where the write happens: a delete or a rename that came in meanwhile wins.
          if (!saves.isCurrent(path, generation)) {
            return Boolean.FALSE;
          }
          documents.write(project, path, text);
          return Boolean.TRUE;
        },
        outcome -> {
          String next = saves.finish(path, generation);
          if (!saves.isCurrent(path, generation)) {
            // The document is not the one this save started with: nothing here is about it.
            return;
          }
          EditorState s = state.get();""",
    ),
    (
        """          String next = queued.remove(path);
          if (next != null) {
            save(path, next);
          }
        });
  }
}""",
        """          if (next != null) {
            save(path, next);
          }
        });
  }
}""",
    ),
])
