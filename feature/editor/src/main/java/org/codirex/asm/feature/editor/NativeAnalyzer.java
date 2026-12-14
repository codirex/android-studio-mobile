package org.codirex.asm.feature.editor;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.codirex.asm.core.preferences.AsmSettings;
import org.codirex.asm.domain.editor.ClangTidy;
import org.codirex.asm.domain.editor.Problem;
import org.codirex.asm.domain.lsp.ClangdConfig;
import org.codirex.asm.terminal.protocol.ITerminalService;
import org.codirex.asm.terminal.view.TerminalConnection;

/**
 * Checks all the C and C++ sources of a project with clang-tidy (ADR-0045), not only the files that
 * are open, and hands back what it found. One run at a time; {@link #cancel} stops it.
 */
final class NativeAnalyzer {

  /** Receives the progress and the end of a run, on the main thread. */
  interface Listener {
    void progress(int done, int total);

    /** @param error why nothing could be checked, or null */
    void finished(List<Problem> problems, String error);
  }

  private static final int MAX_OUTPUT = 8 * 1024 * 1024;
  private static final long CONNECT_TIMEOUT_MS = 10_000;

  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService pool = Executors.newSingleThreadExecutor();
  private final Object lock = new Object();
  private final Context context;
  private final TerminalConnection connection;
  private ITerminalService service;
  private volatile boolean cancelled;
  private volatile boolean running;
  private volatile ParcelFileDescriptor current;

  NativeAnalyzer(Context context) {
    this.context = context.getApplicationContext();
    this.connection =
        new TerminalConnection(
            this.context,
            new TerminalConnection.Listener() {
              @Override
              public void onConnected(ITerminalService connected) {
                synchronized (lock) {
                  service = connected;
                  lock.notifyAll();
                }
              }

              @Override
              public void onDisconnected() {
                synchronized (lock) {
                  service = null;
                }
              }
            });
  }

  boolean isRunning() {
    return running;
  }

  /** Starts a run; main thread only, and not while one is going on. */
  void run(final File project, final Listener listener) {
    if (running) {
      return;
    }
    running = true;
    cancelled = false;
    pool.execute(
        new Runnable() {
          @Override
          public void run() {
            Result result = analyse(project, listener);
            running = false;
            post(listener, result);
          }
        });
  }

  void cancel() {
    cancelled = true;
    ParcelFileDescriptor pfd = current;
    if (pfd != null) {
      try {
        pfd.close();
      } catch (IOException ignored) {
        // Already closed.
      }
    }
  }

  void close() {
    cancel();
    connection.disconnect();
    pool.shutdown();
  }

  private static final class Result {
    final List<Problem> problems;
    final String error;

    Result(List<Problem> problems, String error) {
      this.problems = problems;
      this.error = error;
    }
  }

  private void post(final Listener listener, final Result result) {
    main.post(
        new Runnable() {
          @Override
          public void run() {
            listener.finished(result.problems, result.error);
          }
        });
  }

  private Result analyse(File project, final Listener listener) {
    List<String> files = ClangTidy.sources(project);
    if (files.isEmpty()) {
      return new Result(Collections.<Problem>emptyList(), "no-sources");
    }
    String database = ClangdSupport.database(context, project);
    List<String> includes =
        database == null ? ClangdConfig.sourceFolders(project) : Collections.<String>emptyList();
    String cStandard = AsmSettings.choice(context, AsmSettings.NATIVE_C_STD, "c17", "c11", "c17", "gnu17", "c23");
    String cppStandard =
        AsmSettings.choice(context, AsmSettings.NATIVE_CPP_STD, "c++17", "c++14", "c++17", "c++20", "c++23");
    List<List<String>> runs =
        ClangTidy.runs(
            project.getAbsolutePath(),
            files,
            database,
            cStandard,
            cppStandard,
            includes,
            new File(project, ".clang-tidy").isFile());
    ITerminalService target = await();
    if (target == null) {
      return new Result(Collections.<Problem>emptyList(), "no-service");
    }
    Set<Problem> found = new LinkedHashSet<>();
    for (int i = 0; i < runs.size() && !cancelled; i++) {
      final int done = i;
      final int total = runs.size();
      main.post(
          new Runnable() {
            @Override
            public void run() {
              listener.progress(done, total);
            }
          });
      try {
        String text = execute(target, project.getAbsolutePath(), runs.get(i));
        found.addAll(ClangTidy.parse(text, project.getAbsolutePath()));
      } catch (IOException | android.os.RemoteException | RuntimeException e) {
        if (cancelled) {
          break;
        }
        String reason = String.valueOf(e.getMessage());
        return new Result(new ArrayList<>(found), reason.contains("not installed") ? "not-installed" : reason);
      }
    }
    return new Result(new ArrayList<>(found), null);
  }

  private ITerminalService await() {
    connection.connect();
    synchronized (lock) {
      long end = System.currentTimeMillis() + CONNECT_TIMEOUT_MS;
      while (service == null) {
        long left = end - System.currentTimeMillis();
        if (left <= 0) {
          break;
        }
        try {
          lock.wait(left);
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          break;
        }
      }
      return service;
    }
  }

  private String execute(ITerminalService target, String project, List<String> arguments)
      throws IOException, android.os.RemoteException {
    ParcelFileDescriptor pfd = target.runNativeTool(project, arguments.toArray(new String[0]));
    current = pfd;
    ByteArrayOutputStream text = new ByteArrayOutputStream();
    try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd)) {
      byte[] buffer = new byte[16 * 1024];
      int count;
      while ((count = in.read(buffer)) >= 0 && text.size() < MAX_OUTPUT) {
        text.write(buffer, 0, count);
      }
    } finally {
      current = null;
    }
    return new String(text.toByteArray(), StandardCharsets.UTF_8);
  }
}
