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
    final String[] args = arguments.toArray(new String[0]);
    Runnable job =
        () -> {
          final ITerminalService target = service;
          pool.execute(
              () -> {
                GitOutput output = execute(target, directory, args, input);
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

  private static GitOutput execute(ITerminalService target, String directory, String[] args, String input) {
    if (target == null) {
      return GitOutput.of("error: the terminal service is not connected\n@@ASM|exit|-2\n");
    }
    try {
      ParcelFileDescriptor pfd = target.runGit(directory, args, "", input);
      ByteArrayOutputStream text = new ByteArrayOutputStream();
      try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(pfd)) {
        byte[] buffer = new byte[16 * 1024];
        int count;
        while ((count = in.read(buffer)) >= 0 && text.size() < MAX_OUTPUT) {
          text.write(buffer, 0, count);
        }
      }
      return GitOutput.of(new String(text.toByteArray(), StandardCharsets.UTF_8));
    } catch (IOException | android.os.RemoteException | RuntimeException e) {
      return GitOutput.of("error: " + e.getMessage() + "\n@@ASM|exit|-2\n");
    }
  }

  void close() {
    connection.disconnect();
    pool.shutdown();
  }
}
