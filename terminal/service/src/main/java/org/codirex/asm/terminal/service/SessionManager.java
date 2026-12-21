package org.codirex.asm.terminal.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The sessions of the terminal service, by id (ADR-0024). */
public final class SessionManager {

  /** Starts the program of a new session. */
  interface Launcher {
    TerminalProcess start(String directory, int rows, int columns) throws IOException;
  }

  static final int DEFAULT_BUFFER = 1024 * 1024;

  /**
   * The most sessions at once: each keeps up to a buffer of output, and a session that has ended
   * stays until the screen closes it, so without a limit they pile up.
   */
  static final int MAX_SESSIONS = 32;

  private final Launcher launcher;
  private final int bufferCapacity;
  private final Map<Integer, Session> sessions = new LinkedHashMap<>();
  private int nextId = 1;

  SessionManager(Launcher launcher, int bufferCapacity) {
    this.launcher = launcher;
    this.bufferCapacity = bufferCapacity;
  }

  /**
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

  synchronized int[] ids() {
    int[] out = new int[sessions.size()];
    int i = 0;
    for (Integer id : sessions.keySet()) {
      out[i++] = id;
    }
    return out;
  }

  /** The session, or null if there is none with this id. */
  synchronized Session get(int id) {
    return sessions.get(id);
  }

  /** Ends the session if it runs and forgets it. Unknown ids are ignored. */
  void close(int id) {
    Session session;
    synchronized (this) {
      session = sessions.remove(id);
    }
    if (session != null) {
      session.close();
    }
  }

  /** Ends every session (the service is going away). */
  void closeAll() {
    List<Session> all;
    synchronized (this) {
      all = new ArrayList<>(sessions.values());
      sessions.clear();
    }
    for (Session session : all) {
      session.close();
    }
  }
}
