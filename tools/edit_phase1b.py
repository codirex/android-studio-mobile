import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


STORE = "data/environment/src/main/java/org/codirex/asm/data/environment/FileEnvironmentStore.java"
edit(STORE, [
    (
        """  private final File file;

  FileEnvironmentStore(File file) {
    this.file = file;
  }
""",
        """  /** Moves a file over another; false if it could not. */
  interface Mover {
    boolean move(File from, File to);
  }

  private final File file;
  private final Mover mover;

  FileEnvironmentStore(File file) {
    this(file, File::renameTo);
  }

  FileEnvironmentStore(File file, Mover mover) {
    this.file = file;
    this.mover = mover;
  }
""",
    ),
    (
        """    // Write beside the target, then move over it: a crash never leaves half a file.
    File temporary = new File(file.getPath() + ".tmp");
    try (Writer writer =
        new OutputStreamWriter(new FileOutputStream(temporary), StandardCharsets.UTF_8)) {
      properties.store(writer, "Custom environment variables of the terminal");
    }
    if (!temporary.renameTo(file)) {
      if (file.exists() && !file.delete()) {
        throw new IOException("cannot replace " + file);
      }
      if (!temporary.renameTo(file)) {
        throw new IOException("cannot move " + temporary + " to " + file);
      }
    }
  }
""",
        """    // Write beside the target, then move over it: a crash never leaves half a file.
    File temporary = new File(file.getPath() + ".tmp");
    try {
      try (FileOutputStream out = new FileOutputStream(temporary);
          Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
        properties.store(writer, "Custom environment variables of the terminal");
        writer.flush();
        out.getFD().sync();
      }
      replace(temporary);
    } finally {
      if (temporary.exists() && !temporary.delete()) {
        temporary.deleteOnExit();
      }
    }
  }

  private void replace(File temporary) throws IOException {
    if (mover.move(temporary, file)) {
      return;
    }
    // A rename replaces the target on Linux, so this is a file system that does not, or a real
    // problem. The old file is kept until the new one is in place: deleting it first would leave
    // no file at all if the second move failed too.
    File backup = new File(file.getPath() + ".bak");
    if (file.exists()) {
      if (backup.exists() && !backup.delete()) {
        throw new IOException("cannot clear " + backup);
      }
      if (!mover.move(file, backup)) {
        throw new IOException("cannot replace " + file);
      }
    }
    if (!mover.move(temporary, file)) {
      if (backup.exists() && !mover.move(backup, file)) {
        throw new IOException(
            "cannot move " + temporary + " to " + file + "; the old content is in " + backup);
      }
      throw new IOException("cannot move " + temporary + " to " + file);
    }
    if (backup.exists() && !backup.delete()) {
      backup.deleteOnExit();
    }
  }
""",
    ),
])

STORE_TEST = "data/environment/src/test/java/org/codirex/asm/data/environment/FileEnvironmentStoreTest.java"
edit(STORE_TEST, [
    ("import static org.junit.Assert.assertTrue;\n", "import static org.junit.Assert.assertTrue;\nimport static org.junit.Assert.fail;\n"),
    ("import java.io.File;\n", "import java.io.File;\nimport java.io.IOException;\n"),
    (
        """  @Test
  public void entriesThatBreakTheRulesAreIgnored() throws Exception {""",
        """  private static List<EnvironmentVariable> one(String name, String value) throws Exception {
    List<EnvironmentVariable> list = new ArrayList<>();
    list.add(new EnvironmentVariable(name, value));
    return list;
  }

  private void assertNothingLeftBeside(File file) {
    assertFalse(new File(file.getPath() + ".tmp").exists());
    assertFalse(new File(file.getPath() + ".bak").exists());
  }

  @Test
  public void aFileSystemThatDoesNotReplaceStillGetsTheNewContent() throws Exception {
    File file = new File(tmp.getRoot(), "e.properties");
    // Like a rename that refuses to overwrite.
    FileEnvironmentStore store =
        new FileEnvironmentStore(file, (from, to) -> !to.exists() && from.renameTo(to));
    store.save(one("A", "1"));
    store.save(one("A", "2"));
    assertEquals("2", asMap(store.load()).get("A"));
    assertNothingLeftBeside(file);
  }

  @Test
  public void whenTheNewFileCannotBeMovedInTheOldContentSurvives() throws Exception {
    File file = new File(tmp.getRoot(), "e.properties");
    new FileEnvironmentStore(file).save(one("A", "1"));
    // The first move over the file fails, and so does moving the new file in afterwards; the old
    // file was set aside and has to be put back, not lost.
    FileEnvironmentStore failing =
        new FileEnvironmentStore(file, (from, to) -> !from.getName().endsWith(".tmp") && from.renameTo(to));
    try {
      failing.save(one("A", "2"));
      fail();
    } catch (IOException expected) {
      // Reported.
    }
    assertEquals("1", asMap(new FileEnvironmentStore(file).load()).get("A"));
    assertNothingLeftBeside(file);
  }

  @Test
  public void entriesThatBreakTheRulesAreIgnored() throws Exception {""",
    ),
])

RVM = "core/concurrency/src/main/java/org/codirex/asm/core/concurrency/RealmViewModel.java"
edit(RVM, [
    (
        "    this.realm = factory.open(getClass().getSimpleName());",
        "    // The full name: the simple name is empty for an anonymous subclass and one letter once the\n    // code is shrunk, so realms of different view models would carry the same label.\n    this.realm = factory.open(getClass().getName());",
    ),
])
