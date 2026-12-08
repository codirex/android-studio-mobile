package org.codirex.asm.feature.git;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.codirex.asm.domain.git.GitOutput;
import org.codirex.asm.terminal.protocol.ITerminalService;
import org.codirex.asm.terminal.view.TerminalConnection;

/**
 * Runs git through the terminal service (ADR-0044) and hands the output back on the main thread.
 * Runs that are asked for before the service is connected wait for it. Call {@link #close()} when
 * the owner goes away.
 */
final class GitRunner {

  /** Receives the output of one run. */
  interface Callback {
    void done(GitOutput output);
  }

  /** Receives the progress lines of a run while it is going on (git rewrites them with a carriage return). */
  interface LineListener {
    void line(String text);
  }

  /** A run that can be stopped. */
  static final class Handle {
    private volatile ParcelFileDescriptor descriptor;
    private volatile boolean cancelled;

    /** Stops git; the run then ends with the exit code -3. */
    void cancel() {
      cancelled = true;
      ParcelFileDescriptor pfd = descriptor;
      if (pfd != null) {
        try {
          pfd.close();
        } catch (IOException ignored) {
          // Already closed.
        }
      }
    }
  }

  private static final int MAX_OUTPUT = 8 * 1024 * 1024;

  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService pool = Executors.newFixedThreadPool(3);
  private final List<Runnable> waiting = new ArrayList<>();
  private final TerminalConnection connection;
  private ITerminalService service;

  GitRunner(Context context) {
    connection =
        new TerminalConnection(
            context,
            new TerminalConnection.Listener() {
              @Override
              public void onConnected(ITerminalService connected) {
                service = connected;
                List<Runnable> jobs = new ArrayList<>(waiting);
                waiting.clear();
                for (Runnable job : jobs) {
                  job.run();
                }
              }

              @Override
              public void onDisconnected() {
                service = null;
              }
            });
  }

  /** Runs {@code arguments} in {@code directory}; {@code input} (a patch) may be null. Main thread only. */
  void run(String directory, List<String> arguments, String input, Callback callback) {
    run(directory, arguments, "", input, callback);
  }

  /** As above, with an access token for the host of the repository ("" for none). */
  void run(String directory, List<String> arguments, String token, String input, Callback callback) {
    start(directory, arguments, token, input, null, new Handle(), callback);
  }

  /** Runs git and reports its progress lines while it runs; the handle stops it. */
  Handle runStreaming(
      String directory, List<String> arguments, String token, LineListener lines, Callback callback) {
    Handle handle = new Handle();
    start(directory, arguments, token, null, lines, handle, callback);
    return handle;
  }

  private void start(
      String directory,
      List<String> arguments,
      String token,
      String input,
      LineListener lines,
      Handle handle,
      Callback callback) {
    final String[] args = arguments.toArray(new String[0]);
    final String secret = token == null ? "" : token;
    Runnable job =
        () -> {
          final ITerminalService target = service;
          pool.execute(
              () -> {
                GitOutput output = execute(target, directory, args, secret, input, lines, handle);
                main.post(() -> callback.done(output));
              });
        };
    if (service != null) {
      job.run();
    } else {
      waiting.add(job);
      connection.connect();
    }
  }

  private GitOutput execute(
      ITerminalService target,
      String directory,
      String[] args,
      String token,
      String input,
      LineListener lines,
      Handle handle) {
    if (target == null) {
      return GitOutput.of("error: the terminal service is not connected\n@@ASM|exit|-2\n");
    }
    try {
      if (handle.cancelled) {
        return GitOutput.of("\n@@ASM|exit|-3\n");
      }
      ParcelFileDescriptor pfd = target.runGit(directory, args, token, input);
      handle.descriptor = pfd;
      ByteArrayOutputStream text = new ByteArrayOutputStream();
      ByteArrayOutputStream line = new ByteArrayOutputStream();
      try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd)) {
        byte[] buffer = new byte[16 * 1024];
        int count;
        while ((count = in.read(buffer)) >= 0 && text.size() < MAX_OUTPUT) {
          text.write(buffer, 0, count);
          if (lines != null) {
            for (int i = 0; i < count; i++) {
              byte b = buffer[i];
              if (b == '\r' || b == '\n') {
                emit(lines, line);
              } else {
                line.write(b);
              }
            }
          }
        }
        if (lines != null) {
          emit(lines, line);
        }
      } catch (IOException e) {
        if (handle.cancelled) {
          return GitOutput.of("\n@@ASM|exit|-3\n");
        }
        throw e;
      }
      if (handle.cancelled) {
        return GitOutput.of("\n@@ASM|exit|-3\n");
      }
      return GitOutput.of(new String(text.toByteArray(), StandardCharsets.UTF_8));
    } catch (IOException | android.os.RemoteException | RuntimeException e) {
      return GitOutput.of("error: " + e.getMessage() + "\n@@ASM|exit|-2\n");
    }
  }

  private void emit(LineListener lines, ByteArrayOutputStream line) {
    if (line.size() == 0) {
      return;
    }
    final String text = new String(line.toByteArray(), StandardCharsets.UTF_8);
    line.reset();
    if (!text.startsWith("@@ASM|exit|")) {
      main.post(() -> lines.line(text));
    }
  }

  void close() {
    connection.disconnect();
    pool.shutdown();
  }
}
