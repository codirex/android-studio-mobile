import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


BOOT = "terminal/bootstrap/src/main/java/org/codirex/asm/terminal/bootstrap/BootstrapInstaller.java"
edit(BOOT, [
    ("import java.util.Objects;\n", "import java.util.Objects;\nimport java.util.function.BooleanSupplier;\n"),
    (
        """  public void install(InputStream stream, File filesDirectory, Progress progress)
      throws BootstrapException {
    if (isInstalled(filesDirectory)) {""",
        """  public void install(InputStream stream, File filesDirectory, Progress progress)
      throws BootstrapException {
    install(stream, filesDirectory, progress, () -> false);
  }

  /**
   * Like {@link #install(InputStream, File, Progress)}, and stops when {@code cancelled} turns
   * true: between entries and while a large file is copied. The staging folder is removed and
   * {@code CANCELLED} is thrown, so a cancelled installation leaves nothing behind.
   */
  public void install(
      InputStream stream, File filesDirectory, Progress progress, BooleanSupplier cancelled)
      throws BootstrapException {
    if (isInstalled(filesDirectory)) {""",
    ),
    (
        "      String symlinks = extract(stream, staging, progress == null ? Progress.NONE : progress);",
        "      String symlinks =\n          extract(stream, staging, progress == null ? Progress.NONE : progress, cancelled);",
    ),
    (
        "  private String extract(InputStream stream, File staging, Progress progress)\n      throws IOException, BootstrapException {",
        "  private String extract(\n      InputStream stream, File staging, Progress progress, BooleanSupplier cancelled)\n      throws IOException, BootstrapException {",
    ),
    (
        "    while ((entry = zip.getNextEntry()) != null) {\n      if (++entries > MAX_ENTRIES) {",
        "    while ((entry = zip.getNextEntry()) != null) {\n      checkCancelled(cancelled);\n      if (++entries > MAX_ENTRIES) {",
    ),
    (
        "        while ((read = zip.read(buffer)) > 0) {\n          total += read;",
        "        while ((read = zip.read(buffer)) > 0) {\n          checkCancelled(cancelled);\n          total += read;",
    ),
    (
        "  private void createSymlinks(String text, File staging)",
        """  private static void checkCancelled(BooleanSupplier cancelled) throws BootstrapException {
    if (cancelled.getAsBoolean()) {
      throw new BootstrapException(Reason.CANCELLED, "cancelled");
    }
  }

  private void createSymlinks(String text, File staging)""",
    ),
])

SETUP = "terminal/service/src/main/java/org/codirex/asm/terminal/service/UserlandSetup.java"
edit(SETUP, [
    (
        """    void install(InputStream archive, File filesDirectory, BootstrapInstaller.Progress progress)
        throws BootstrapException;
  }""",
        """    void install(InputStream archive, File filesDirectory, BootstrapInstaller.Progress progress)
        throws BootstrapException;

    /** Like {@link #install(InputStream, File, BootstrapInstaller.Progress)}, stopping when cancelled. */
    default void install(
        InputStream archive,
        File filesDirectory,
        BootstrapInstaller.Progress progress,
        BooleanSupplier cancelled)
        throws BootstrapException {
      install(archive, filesDirectory, progress);
    }
  }""",
    ),
    (
        """            installer.install(archive, directory, progress);
          }
        });""",
        """            installer.install(archive, directory, progress);
          }

          @Override
          public void install(
              InputStream archive,
              File directory,
              BootstrapInstaller.Progress progress,
              BooleanSupplier cancelled)
              throws BootstrapException {
            installer.install(archive, directory, progress, cancelled);
          }
        });""",
    ),
    (
        """            (entries, bytes) -> tell(l -> l.onProgress(STAGE_INSTALL, entries, -1)));""",
        """            (entries, bytes) -> tell(l -> l.onProgress(STAGE_INSTALL, entries, -1)),
            () -> cancelled);""",
    ),
])

BINDER = "terminal/service/src/main/java/org/codirex/asm/terminal/service/TerminalBinder.java"
edit(BINDER, [
    (
        "import java.util.HashMap;\nimport java.util.Map;\n",
        "import java.util.ArrayList;\nimport java.util.HashMap;\nimport java.util.Iterator;\nimport java.util.List;\nimport java.util.Map;\n",
    ),
    (
        """    sessions.close(session);
    synchronized (relays) {
      relays.keySet().removeIf(key -> key.session == session);
    }""",
        """    sessions.close(session);
    List<OutputRelay> dropped = new ArrayList<>();
    synchronized (relays) {
      for (Iterator<Map.Entry<Key, OutputRelay>> it = relays.entrySet().iterator(); it.hasNext(); ) {
        Map.Entry<Key, OutputRelay> entry = it.next();
        if (entry.getKey().session == session) {
          dropped.add(entry.getValue());
          it.remove();
        }
      }
    }
    // Outside the lock, as in attach: a session holds its own lock while it calls a relay.
    for (OutputRelay relay : dropped) {
      relay.unlink();
    }""",
    ),
])

TEST = "terminal/bootstrap/src/test/java/org/codirex/asm/terminal/bootstrap/BootstrapInstallerTest.java"
edit(TEST, [
    (
        """  @Test
  public void extractsFilesAndCreatesTheHome() throws Exception {""",
        """  @Test
  public void aCancelledInstallationStopsBetweenEntriesAndLeavesNothing() throws Exception {
    int[] asked = {0};
    assertInstallFails(
        () -> {
          try {
            installer.install(valid().build(), filesDir, null, () -> ++asked[0] > 2);
          } catch (IOException e) {
            throw new AssertionError(e);
          }
        },
        Reason.CANCELLED);
    assertFalse(installer.isInstalled(filesDir));
    assertFalse(new File(filesDir, BootstrapInstaller.STAGING_NAME).exists());
  }

  @Test
  public void aCancelInTheMiddleOfALargeFileStopsThere() throws Exception {
    Archive archive =
        new Archive()
            .dir("bin/")
            .file("bin/dash", new String(new byte[1024 * 1024], StandardCharsets.ISO_8859_1))
            .file("SYMLINKS.txt", "");
    // One check per entry, then one for every 64 KiB that is copied.
    int[] asked = {0};
    assertInstallFails(
        () -> {
          try {
            installer.install(archive.build(), filesDir, null, () -> ++asked[0] > 5);
          } catch (IOException e) {
            throw new AssertionError(e);
          }
        },
        Reason.CANCELLED);
    assertEquals(6, asked[0]);
    assertFalse(installer.isInstalled(filesDir));
    assertFalse(new File(filesDir, BootstrapInstaller.STAGING_NAME).exists());
  }

  @Test
  public void extractsFilesAndCreatesTheHome() throws Exception {""",
    ),
])
