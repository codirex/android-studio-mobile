import pathlib

p = pathlib.Path(
    "terminal/service/src/test/java/org/codirex/asm/terminal/service/UserlandSetupTest.java")
s = p.read_text()
anchor = "  @Test\n  public void aListenerThatThrowsDoesNotStopTheOthers() throws Exception {"
assert s.count(anchor) == 1
new = '''  @Test
  public void cancellingDuringTheInstallationReachesTheInstaller() throws Exception {
    final CountDownLatch inInstaller = new CountDownLatch(1);
    UserlandSetup setup =
        new UserlandSetup(
            files,
            work,
            new String[] {"arm64-v8a"},
            (arch, directory, progress, cancelled) -> {
              try {
                return fakeDownload(arch, directory, progress, cancelled);
              } catch (InterruptedException | java.io.IOException e) {
                throw new BootstrapException(Reason.STORAGE, String.valueOf(e));
              }
            },
            new UserlandSetup.Installing() {
              @Override
              public boolean isInstalled(File directory) {
                return new File(directory, "usr").isDirectory();
              }

              @Override
              public void install(
                  InputStream archive,
                  File directory,
                  org.codirex.asm.terminal.bootstrap.BootstrapInstaller.Progress progress) {
                throw new AssertionError("the installer was not given the cancel signal");
              }

              @Override
              public void install(
                  InputStream archive,
                  File directory,
                  org.codirex.asm.terminal.bootstrap.BootstrapInstaller.Progress progress,
                  java.util.function.BooleanSupplier cancelled)
                  throws BootstrapException {
                inInstaller.countDown();
                long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
                while (!cancelled.getAsBoolean()) {
                  if (System.nanoTime() > end) {
                    throw new BootstrapException(Reason.UNAVAILABLE, "never told to stop");
                  }
                  try {
                    Thread.sleep(10);
                  } catch (InterruptedException e) {
                    throw new BootstrapException(Reason.STORAGE, "interrupted");
                  }
                }
                throw new BootstrapException(Reason.CANCELLED, "cancelled");
              }
            });
    Recorder listener = new Recorder();
    setup.start(listener);
    assertTrue("the installer never started", inInstaller.await(3, TimeUnit.SECONDS));
    setup.cancel();
    listener.await();
    assertEquals("CANCELLED", listener.reason);
    assertFalse(setup.isInstalled());
    assertFalse("the archive is removed", new File(work, BootstrapArch.forAbis(new String[] {"arm64-v8a"}).archiveName()).exists());
  }

'''
s = s.replace(anchor, new + anchor)
p.write_text(s)
