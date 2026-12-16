package org.codirex.asm.feature.git;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import java.io.File;
import org.codirex.asm.core.preferences.GitCredentials;
import org.codirex.asm.domain.git.GitCommands;

/** Clones a repository into the projects folder and tells how far it is (ADR-0044). */
public final class CloneViewModel extends AndroidViewModel {

  /** What the clone screen shows. */
  static final class State {
    final boolean running;
    final String progress;
    final String error;
    final boolean authFailed;
    /** The folder that was cloned, once it is done. */
    final String doneFolder;
    /** The step git is in: the ordinal of a {@code CloneProgress.Step}. */
    final int step;
    /** How far the step is (0 to 100), or -1 when git does not say. */
    final int percent;
    /** The numbers of the step, such as "13 of 21 · 41.20 MiB · 9.80 MiB/s". */
    final String detail;
    final String repo;
    final String branch;
    final boolean priv;

    State(boolean running, String progress, String error, boolean authFailed, String doneFolder) {
      this(running, progress, error, authFailed, doneFolder, 0, -1, "", "", "", false);
    }

    State(
        boolean running,
        String progress,
        String error,
        boolean authFailed,
        String doneFolder,
        int step,
        int percent,
        String detail,
        String repo,
        String branch,
        boolean priv) {
      this.running = running;
      this.progress = progress;
      this.error = error;
      this.authFailed = authFailed;
      this.doneFolder = doneFolder;
      this.step = step;
      this.percent = percent;
      this.detail = detail;
      this.repo = repo;
      this.branch = branch;
      this.priv = priv;
    }

    /** The same run, in a later step or further along. */
    State progressed(String line, int newStep, int newPercent, String newDetail) {
      return new State(true, line, null, false, null, newStep, newPercent, newDetail, repo, branch, priv);
    }
  }

  private final MutableLiveData<State> state = new MutableLiveData<>(new State(false, "", null, false, null));
  private final GitRunner runner;
  private final GitCredentials credentials;
  private GitRunner.Handle handle;

  public CloneViewModel(@NonNull Application application) {
    super(application);
    runner = new GitRunner(application);
    credentials = new GitCredentials(application);
  }

  LiveData<State> state() {
    return state;
  }

  GitCredentials credentials() {
    return credentials;
  }

  /** The projects folder of the app (ADR-0012). */
  File projects() {
    return new File(getApplication().getFilesDir(), "projects");
  }

  /**
   * Starts a clone.
   *
   * @param authenticated the repository is private: a token is used
   * @param token the token that was typed, or empty to use the saved one of the host
   * @param remember keep a typed token for the host after a successful clone
   */
  void start(
      String url,
      String folder,
      String branch,
      boolean shallow,
      boolean submodules,
      boolean authenticated,
      String token,
      boolean remember,
      String host) {
    State now = state.getValue();
    if (now != null && now.running) {
      return;
    }
    File projects = projects();
    if (!projects.isDirectory() && !projects.mkdirs()) {
      state.setValue(new State(false, "", "cannot create " + projects, false, null));
      return;
    }
    String typed = authenticated && token != null ? token.trim() : "";
    String secret = typed;
    if (secret.isEmpty() && authenticated && host != null) {
      String saved = credentials.token(host);
      secret = saved == null ? "" : saved;
    }
    final String used = secret;
    // Built first: a name that is not allowed throws before anything has started.
    final java.util.List<String> command = GitCommands.clone(url, folder, branch, shallow ? 1 : 0, submodules);
    org.codirex.asm.domain.git.GitRemote remote = org.codirex.asm.domain.git.GitRemote.parse(url);
    String name = remote == null ? url : remote.owner() + "/" + remote.repo();
    state.setValue(new State(true, "", null, false, null, 0, -1, "", name, branch == null ? "" : branch, authenticated));
    handle =
        runner.runStreaming(
            projects.getPath(),
            command,
            used,
            line -> {
              State s = state.getValue();
              if (s != null && s.running) {
                org.codirex.asm.domain.git.CloneProgress p = org.codirex.asm.domain.git.CloneProgress.parse(line);
                if (p == null) {
                  state.setValue(s.progressed(line, s.step, s.percent, s.detail));
                } else {
                  // A step never goes back: git prints the lines of the steps in order.
                  int step = Math.max(s.step, p.step().ordinal());
                  boolean same = step == p.step().ordinal();
                  state.setValue(
                      s.progressed(line, step, same ? p.percent() : s.percent, same ? p.detail() : s.detail));
                }
              }
            },
            out -> {
              handle = null;
              if (out.ok()) {
                if (remember && !typed.isEmpty() && host != null) {
                  credentials.save(host, typed);
                }
                state.setValue(new State(false, "", null, false, folder));
              } else if (out.exitCode() == -3) {
                state.setValue(new State(false, "", null, false, null));
              } else {
                String text = out.text().trim();
                String lower = text.toLowerCase(java.util.Locale.ROOT);
                boolean auth =
                    lower.contains("authentication failed")
                        || lower.contains("could not read username")
                        || lower.contains("terminal prompts disabled")
                        || lower.contains("repository not found")
                        || lower.contains("403");
                state.setValue(new State(false, "", lastLines(text, 6), auth, null));
              }
            });
  }

  void cancel() {
    GitRunner.Handle h = handle;
    if (h != null) {
      h.cancel();
    }
  }

  /** Forgets a finished or failed clone so that the screen can start over. */
  void reset() {
    State now = state.getValue();
    if (now != null && !now.running) {
      state.setValue(new State(false, "", null, false, null));
    }
  }

  static String lastLines(String text, int count) {
    String[] lines = text.split("[\\r\\n]+");
    int from = Math.max(0, lines.length - count);
    StringBuilder out = new StringBuilder();
    for (int i = from; i < lines.length; i++) {
      if (out.length() > 0) {
        out.append('\n');
      }
      out.append(lines[i]);
    }
    return out.toString();
  }

  @Override
  protected void onCleared() {
    cancel();
    runner.close();
  }
}
