import pathlib


def edit(path, pairs):
    p = pathlib.Path(path)
    s = p.read_text()
    for old, new in pairs:
        assert s.count(old) == 1, (path, old[:70], s.count(old))
        s = s.replace(old, new)
    p.write_text(s)


MGR = "terminal/service/src/main/java/org/codirex/asm/terminal/service/SessionManager.java"
edit(MGR, [
    ("import java.util.ArrayList;\n", "import java.util.ArrayList;\nimport java.util.Iterator;\n"),
    (
        "  static final int DEFAULT_BUFFER = 1024 * 1024;\n",
        """  static final int DEFAULT_BUFFER = 1024 * 1024;

  /**
   * The most sessions at once: each keeps up to a buffer of output, and a session that has ended
   * stays until the screen closes it, so without a limit they pile up.
   */
  static final int MAX_SESSIONS = 32;
""",
    ),
    (
        """  /** Opens a session and returns its id. */
  synchronized int open(String directory, int rows, int columns) throws IOException {
    TerminalProcess process = launcher.start(directory, rows, columns);
    Session session = new Session(nextId++, process, bufferCapacity);
    sessions.put(session.id(), session);
    session.start();
    return session.id();
  }
""",
        """  /**
   * Opens a session and returns its id. At {@link #MAX_SESSIONS} the oldest session that has ended
   * is dropped to make room.
   *
   * @throws IOException if the program cannot start, or every session still runs at the limit
   */
  int open(String directory, int rows, int columns) throws IOException {
    Session dropped = null;
    try {
      synchronized (this) {
        dropped = dropOldestEnded();
        TerminalProcess process = launcher.start(directory, rows, columns);
        Session session = new Session(nextId++, process, bufferCapacity);
        sessions.put(session.id(), session);
        session.start();
        return session.id();
      }
    } finally {
      // Outside the lock, like close(): ending a session takes its own lock.
      if (dropped != null) {
        dropped.close();
      }
    }
  }

  /** Must hold the lock. Returns the session that was removed, or null if there was room. */
  private Session dropOldestEnded() throws IOException {
    if (sessions.size() < MAX_SESSIONS) {
      return null;
    }
    for (Iterator<Session> it = sessions.values().iterator(); it.hasNext(); ) {
      Session candidate = it.next();
      if (candidate.hasExited()) {
        it.remove();
        return candidate;
      }
    }
    throw new IOException("too many terminal sessions (" + MAX_SESSIONS + ")");
  }
""",
    ),
])

TEST = "terminal/service/src/test/java/org/codirex/asm/terminal/service/SessionManagerTest.java"
edit(TEST, [
    (
        """  @Test
  public void closeAllEndsEverySession() throws Exception {""",
        """  private void waitUntilEnded(int id) throws Exception {
    long end = System.currentTimeMillis() + 5_000;
    while (!manager.get(id).hasExited()) {
      assertTrue("the session did not end", System.currentTimeMillis() < end);
      Thread.sleep(10);
    }
  }

  @Test
  public void atTheLimitTheOldestEndedSessionMakesRoom() throws Exception {
    int[] ids = new int[SessionManager.MAX_SESSIONS];
    for (int i = 0; i < ids.length; i++) {
      ids[i] = manager.open("/s" + i, 24, 80);
    }
    started.get(3).exit(0);
    started.get(7).exit(0);
    waitUntilEnded(ids[3]);
    waitUntilEnded(ids[7]);
    int added = manager.open("/new", 24, 80);
    assertNull("the oldest ended session goes", manager.get(ids[3]));
    assertTrue(started.get(3).closed);
    assertNotNull("a later ended one stays", manager.get(ids[7]));
    assertNotNull(manager.get(added));
    assertEquals(SessionManager.MAX_SESSIONS, manager.ids().length);
  }

  @Test
  public void atTheLimitWithEverySessionRunningOpeningIsRefused() throws Exception {
    for (int i = 0; i < SessionManager.MAX_SESSIONS; i++) {
      manager.open("/s" + i, 24, 80);
    }
    try {
      manager.open("/one-too-many", 24, 80);
      fail();
    } catch (IOException expected) {
      assertEquals(SessionManager.MAX_SESSIONS, manager.ids().length);
      assertEquals(SessionManager.MAX_SESSIONS, started.size());
    }
  }

  @Test
  public void closeAllEndsEverySession() throws Exception {""",
    ),
])
