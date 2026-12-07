package org.codirex.asm.feature.onboarding;

import android.app.Application;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.codirex.asm.domain.setup.SetupOptions;
import org.codirex.asm.domain.setup.SetupPlan;
import org.codirex.asm.domain.setup.SetupProgress;
import org.codirex.asm.terminal.protocol.IInstallListener;
import org.codirex.asm.terminal.protocol.ITerminalService;
import org.codirex.asm.terminal.view.TerminalConnection;

/**
 * Holds the choices of the person and runs the setup (ADR-0043): installs the userland if it is
 * missing, then the one script of {@link SetupPlan}, and turns its output into {@link
 * OnboardingState}. It belongs to the activity, so it lives on when the person leaves the screen.
 */
public final class OnboardingViewModel extends AndroidViewModel {

  private static final int TAIL_LINES = 6;
  private static final long PUBLISH_INTERVAL_MS = 150;

  private final MutableLiveData<Integer> page = new MutableLiveData<>(0);
  private final MutableLiveData<OnboardingState> state = new MutableLiveData<>();
  private final ExecutorService reader = Executors.newSingleThreadExecutor();
  private final TerminalConnection connection;
  private final Object lock = new Object();

  private SetupOptions options = SetupOptions.recommended();
  private SetupPlan plan;
  private boolean started;
  private boolean stopped;
  private ParcelFileDescriptor output;

  public OnboardingViewModel(@NonNull Application application) {
    super(application);
    connection =
        new TerminalConnection(
            application,
            new TerminalConnection.Listener() {
              @Override
              public void onConnected(ITerminalService service) {
                reader.execute(() -> run(service));
              }

              @Override
              public void onDisconnected() {
                stop();
              }
            });
  }

  LiveData<Integer> page() {
    return page;
  }

  void goTo(int index) {
    page.setValue(index);
  }

  LiveData<OnboardingState> state() {
    return state;
  }

  SetupOptions options() {
    return options;
  }

  void setOptions(SetupOptions value) {
    options = value;
  }

  /** Starts the setup once; a later call (a rotated screen, a second tap) changes nothing. */
  void start() {
    if (started) {
      return;
    }
    started = true;
    stopped = false;
    plan = SetupPlan.of(options);
    publish(new SetupProgress(plan.steps().size()), OnboardingState.Userland.UNKNOWN, -1, new ArrayList<String>(), "");
    connection.connect();
  }

  /** Lets the person run it again after a failure; finished steps are skipped by the script. */
  void retry() {
    synchronized (lock) {
      closeOutput();
    }
    connection.disconnect();
    started = false;
    start();
  }

  void stop() {
    synchronized (lock) {
      stopped = true;
      closeOutput();
    }
  }

  private void closeOutput() {
    if (output != null) {
      try {
        output.close();
      } catch (IOException ignored) {
        // Already closed.
      }
      output = null;
    }
  }

  private void run(ITerminalService service) {
    SetupProgress progress = new SetupProgress(plan.steps().size());
    List<String> tail = new ArrayList<>();
    try {
      if (!service.isUserlandInstalled() && !installUserland(service, progress, tail)) {
        return;
      }
      publish(progress, OnboardingState.Userland.READY, 100, tail, "");
      ParcelFileDescriptor pfd = service.runSetup(plan.script());
      synchronized (lock) {
        if (stopped) {
          pfd.close();
          return;
        }
        output = pfd;
      }
      BufferedReader in =
          new BufferedReader(
              new InputStreamReader(
                  new ParcelFileDescriptor.AutoCloseInputStream(pfd), StandardCharsets.UTF_8));
      long last = 0;
      String line;
      while ((line = in.readLine()) != null) {
        boolean marker = progress.accept(line);
        if (!marker) {
          tail.add(line);
          if (tail.size() > TAIL_LINES) {
            tail.remove(0);
          }
        }
        long now = System.currentTimeMillis();
        if (marker || now - last >= PUBLISH_INTERVAL_MS) {
          last = now;
          publish(progress, OnboardingState.Userland.READY, 100, tail, "");
        }
      }
      synchronized (lock) {
        closeOutput();
      }
      String error = progress.finished() || progress.failed() ? "" : "interrupted";
      publish(progress, OnboardingState.Userland.READY, 100, tail, error);
    } catch (IOException e) {
      publish(progress, OnboardingState.Userland.READY, 100, tail, "interrupted");
    } catch (RemoteException | RuntimeException e) {
      publish(progress, OnboardingState.Userland.READY, 100, tail, String.valueOf(e.getMessage()));
    }
  }

  /** Installs the userland and waits for the end; false if it failed (the state says why). */
  private boolean installUserland(
      ITerminalService service, SetupProgress progress, List<String> tail) throws RemoteException {
    final Object done = new Object();
    final String[] failure = {null};
    final boolean[] finished = {false};
    service.installUserland(
        new IInstallListener.Stub() {
          @Override
          public void onProgress(int stage, long doneBytes, long total) {
            int percent = total > 0 ? (int) (doneBytes * 100 / total) : -1;
            publish(progress, OnboardingState.Userland.INSTALLING, percent, tail, "");
          }

          @Override
          public void onDone() {
            synchronized (done) {
              finished[0] = true;
              done.notifyAll();
            }
          }

          @Override
          public void onFailed(String reason, String message) {
            synchronized (done) {
              failure[0] = reason + ": " + message;
              finished[0] = true;
              done.notifyAll();
            }
          }
        });
    synchronized (done) {
      while (!finished[0]) {
        try {
          done.wait();
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
          return false;
        }
      }
    }
    if (failure[0] != null) {
      publish(progress, OnboardingState.Userland.INSTALLING, -1, tail, failure[0]);
      return false;
    }
    return true;
  }

  private void publish(
      SetupProgress progress,
      OnboardingState.Userland userland,
      int percent,
      List<String> tail,
      String error) {
    state.postValue(
        new OnboardingState(plan, copy(progress), userland, percent, new ArrayList<>(tail), error));
  }

  /** The progress object is changed by the reader thread, so the UI gets a snapshot. */
  private SetupProgress copy(SetupProgress source) {
    SetupProgress snapshot = new SetupProgress(source.steps());
    for (int i = 0; i < source.steps(); i++) {
      switch (source.state(i)) {
        case RUNNING:
          snapshot.accept("@@ASM|" + i + "|start");
          break;
        case DONE:
          snapshot.accept("@@ASM|" + i + "|done");
          break;
        case FAILED:
          snapshot.accept("@@ASM|" + i + "|fail");
          break;
        default:
          break;
      }
    }
    if (source.finished()) {
      snapshot.accept("@@ASM|all|done");
    }
    return snapshot;
  }

  @Override
  protected void onCleared() {
    stop();
    connection.disconnect();
    reader.shutdown();
  }
}
