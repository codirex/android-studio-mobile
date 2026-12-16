package org.codirex.asm.feature.git;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.codirex.asm.core.preferences.GitCredentials;
import org.codirex.asm.domain.git.GitCommands;
import org.codirex.asm.domain.git.GitCommit;
import org.codirex.asm.domain.git.GitDiff;
import org.codirex.asm.domain.git.GitRemote;
import org.codirex.asm.domain.git.GitStatus;

/** The state and the actions of the git screen for one project folder (ADR-0044). */
public final class GitViewModel extends AndroidViewModel {

  /** Gets the files of a diff. */
  interface DiffCallback {
    void done(List<GitDiff.FileDiff> files, String error);
  }

  private final MutableLiveData<GitState> state = new MutableLiveData<>();
  private final GitRunner runner;
  private final GitCredentials credentials;
  private String directory = "";
  private GitState current = new GitState(null, null, false, null, null);

  public GitViewModel(@NonNull Application application) {
    super(application);
    runner = new GitRunner(application);
    credentials = new GitCredentials(application);
  }

  LiveData<GitState> state() {
    return state;
  }

  String directory() {
    return directory;
  }

  /** Sets the project folder; a second call with the same folder changes nothing. */
  void attach(String projectDirectory) {
    if (!projectDirectory.equals(directory)) {
      directory = projectDirectory;
      refresh();
    }
  }

  void refresh() {
    refresh(null);
  }

  /** Reads the status and the history again; {@code message} (a failure to show) stays visible. */
  private void refresh(String message) {
    runner.run(
        directory,
        GitCommands.status(),
        null,
        out -> {
          if (!out.ok()) {
            boolean none = out.text().contains("not a git repository");
            publish(new GitState(null, null, none, null, none ? null : out.text()));
            return;
          }
          final GitStatus status = GitStatus.parse(out.text());
          runner.run(
              directory,
              allBranches ? GitCommands.logAll(100) : GitCommands.log(100, null, null),
              null,
              log -> {
                List<GitCommit> commits = log.ok() ? GitCommit.parse(log.text()) : Collections.<GitCommit>emptyList();
                publish(new GitState(status, commits, false, null, message, detectOperation()));
                loadUserEmail();
              });
        });
  }

  private boolean allBranches;
  private String userEmail = "";

  /** Whether the history lists every branch, not only the one that is checked out. */
  boolean allBranches() {
    return allBranches;
  }

  void setAllBranches(boolean all) {
    if (allBranches != all) {
      allBranches = all;
      refresh();
    }
  }

  /** The email of the person in the git settings, to tell their commits; empty until it is read. */
  String userEmail() {
    return userEmail;
  }

  private void loadUserEmail() {
    if (!userEmail.isEmpty()) {
      return;
    }
    runner.run(
        directory,
        GitCommands.configValue("user.email"),
        null,
        out -> {
          if (out.ok() && !out.text().trim().isEmpty()) {
            userEmail = out.text().trim();
            // The "Mine" filter may be on and waiting for it.
            publish(current);
          }
        });
  }

  /** Gets the branches of the repository. */
  interface BranchCallback {
    void done(List<org.codirex.asm.domain.git.GitBranch> branches);
  }

  void loadBranches(BranchCallback callback) {
    runner.run(
        directory,
        GitCommands.branches(),
        null,
        out ->
            callback.done(
                out.ok()
                    ? org.codirex.asm.domain.git.GitBranch.parse(out.text())
                    : Collections.<org.codirex.asm.domain.git.GitBranch>emptyList()));
  }

  void switchTo(String branch) {
    act("switch", GitCommands.switchTo(branch), null);
  }

  void createBranch(String name) {
    act("branch", GitCommands.createBranch(name, null), null);
  }

  void deleteBranch(String name, boolean force) {
    act("branch", GitCommands.deleteBranch(name, force), null);
  }

  void merge(String branch) {
    act("merge", GitCommands.merge(branch), null);
  }

  void stash() {
    act("stash", GitCommands.stashPush(null), null);
  }

  void stashPop() {
    act("stash", GitCommands.stashPop(0), null);
  }

  /** Gets a list of texts. */
  interface ListCallback {
    void done(List<String> items);
  }

  /** Gets the remotes, each as {name, address}. */
  interface RemotesCallback {
    void done(List<String[]> remotes);
  }

  void loadRemotes(RemotesCallback callback) {
    runner.run(
        directory,
        GitCommands.remotes(),
        null,
        out ->
            callback.done(
                out.ok()
                    ? org.codirex.asm.domain.git.GitRemoteList.parse(out.text())
                    : Collections.<String[]>emptyList()));
  }

  void loadTags(ListCallback callback) {
    runner.run(
        directory,
        GitCommands.tags(),
        null,
        out ->
            callback.done(
                out.ok()
                    ? org.codirex.asm.domain.git.GitRemoteList.parseTags(out.text())
                    : Collections.<String>emptyList()));
  }

  void addRemote(String name, String url) {
    act("remote", GitCommands.addRemote(name, url), null);
  }

  void setRemoteUrl(String name, String url) {
    act("remote", GitCommands.setRemoteUrl(name, url), null);
  }

  void removeRemote(String name) {
    act("remote", GitCommands.removeRemote(name), null);
  }

  void createTag(String name, String message) {
    act("tag", GitCommands.tag(name, message), null);
  }

  void deleteTag(String name) {
    act("tag", GitCommands.deleteTag(name), null);
  }

  void pushTag(String name) {
    network("push", GitCommands.pushTag("origin", name));
  }

  /**
   * Makes the repository {@code name} on GitHub with the saved token of github.com, sets it as
   * {@code origin} and pushes the current branch to it.
   */
  void publishToGitHub(String name, boolean isPrivate) {
    final String token = credentials.token("github.com");
    if (token == null || token.isEmpty()) {
      publish(current.withError(getApplication().getString(R.string.git_gh_no_token)));
      return;
    }
    final GitStatus status = current.status;
    if (status == null || status.isDetached()) {
      return;
    }
    publish(current.withBusy("publish"));
    new Thread(
            () -> {
              final GitHubClient.Result made = GitHubClient.createRepository(token, name, isPrivate);
              new android.os.Handler(android.os.Looper.getMainLooper())
                  .post(
                      () -> {
                        if (made.url == null) {
                          publish(current.withError(made.error));
                          return;
                        }
                        runner.run(
                            directory,
                            GitCommands.addRemote("origin", made.url),
                            null,
                            added -> {
                              if (added.ok()) {
                                pushNew(status.branch());
                              } else {
                                runner.run(
                                    directory,
                                    GitCommands.setRemoteUrl("origin", made.url),
                                    null,
                                    set -> {
                                      if (set.ok()) {
                                        pushNew(status.branch());
                                      } else {
                                        refresh(set.text());
                                      }
                                    });
                              }
                            });
                      });
            },
            "github-publish")
        .start();
  }

  private void pushNew(String branch) {
    network("push", GitCommands.push("origin", branch, true, false));
  }

  /** The operation that stopped halfway in this repository, or null. */
  private String detectOperation() {
    java.io.File git = new java.io.File(directory, ".git");
    if (new java.io.File(git, "MERGE_HEAD").exists()) {
      return "merge";
    }
    if (new java.io.File(git, "rebase-merge").exists() || new java.io.File(git, "rebase-apply").exists()) {
      return "rebase";
    }
    if (new java.io.File(git, "CHERRY_PICK_HEAD").exists()) {
      return "cherry-pick";
    }
    if (new java.io.File(git, "REVERT_HEAD").exists()) {
      return "revert";
    }
    return null;
  }

  void continueOperation() {
    String op = current.operation;
    if (op != null) {
      act("continue", GitCommands.continueOperation(op), null);
    }
  }

  void abortOperation() {
    String op = current.operation;
    if (op != null) {
      act("abort", GitCommands.abort(op), null);
    }
  }

  /** Resolves a conflicted file: {@code "ours"}, {@code "theirs"} (both then staged) or {@code "mark"}. */
  void resolve(String path, String how) {
    final List<String> one = Collections.singletonList(path);
    if ("mark".equals(how)) {
      act("stage", GitCommands.stage(one), null);
      return;
    }
    publish(current.withBusy("resolve"));
    runner.run(
        directory,
        GitCommands.resolveSide(path, "ours".equals(how)),
        null,
        side -> {
          if (!side.ok()) {
            refresh(side.text());
            return;
          }
          runner.run(
              directory,
              GitCommands.stage(one),
              null,
              staged -> refresh(staged.ok() ? null : staged.text()));
        });
  }

  void cherryPick(String commit) {
    act("cherry-pick", GitCommands.cherryPick(commit), null);
  }

  void revertCommit(String commit) {
    act("revert", GitCommands.revert(commit), null);
  }

  void resetTo(String mode, String commit) {
    act("reset", GitCommands.reset(mode, commit), null);
  }

  void branchAt(String name, String commit) {
    act("branch", GitCommands.createBranch(name, commit), null);
  }

  void rebaseOnto(String branch) {
    act("rebase", GitCommands.rebase(branch), null);
  }

  void initialise() {
    act("init", GitCommands.init("main"), null);
  }

  void stage(List<String> paths) {
    act("stage", GitCommands.stage(paths), null);
  }

  void unstage(List<String> paths) {
    act("unstage", GitCommands.unstage(paths), null);
  }

  void discard(String path, boolean untracked) {
    List<String> one = Collections.singletonList(path);
    act("discard", untracked ? GitCommands.deleteUntracked(one) : GitCommands.discard(one), null);
  }

  void commit(String message, boolean amend, boolean signOff) {
    act("commit", GitCommands.commit(message, amend, signOff), null);
  }

  void fetch() {
    network("fetch", GitCommands.fetch(null, true));
  }

  void pull(boolean rebase) {
    network("pull", GitCommands.pull(rebase));
  }

  /** Pushes the current branch; one without an upstream is published to {@code origin}. */
  void push() {
    GitStatus status = current.status;
    if (status == null || status.isDetached()) {
      return;
    }
    boolean publish = status.upstream() == null;
    network("push", GitCommands.push("origin", status.branch(), publish, false));
  }

  /** Loads the diff of a file (changes in the work tree or in the index), or of a commit. */
  void loadDiff(String path, boolean staged, boolean untracked, String commit, DiffCallback callback) {
    List<String> command;
    if (commit != null) {
      command = GitCommands.show(commit);
    } else if (untracked) {
      command = GitCommands.diffUntracked(path);
    } else {
      command = GitCommands.diff(path, staged);
    }
    runner.run(
        directory,
        command,
        null,
        out -> {
          // git diff --no-index exits with 1 when the files differ.
          boolean fine = out.exitCode() == 0 || (untracked && out.exitCode() == 1);
          callback.done(fine ? GitDiff.parse(out.text()) : Collections.<GitDiff.FileDiff>emptyList(), fine ? null : out.text());
        });
  }

  /** Loads who last changed each line of a file. */
  void loadBlame(
      String path,
      java.util.function.BiConsumer<List<org.codirex.asm.domain.git.GitBlame.Line>, String> done) {
    runner.run(
        directory,
        GitCommands.blame(path),
        null,
        out ->
            done.accept(
                out.ok()
                    ? org.codirex.asm.domain.git.GitBlame.parse(out.text())
                    : Collections.<org.codirex.asm.domain.git.GitBlame.Line>emptyList(),
                out.ok() ? null : out.text()));
  }

  /** Loads the commits that changed one file. */
  void loadFileHistory(
      String path,
      java.util.function.BiConsumer<List<org.codirex.asm.domain.git.GitCommit>, String> done) {
    runner.run(
        directory,
        GitCommands.log(200, null, path),
        null,
        out ->
            done.accept(
                out.ok()
                    ? org.codirex.asm.domain.git.GitCommit.parse(out.text())
                    : Collections.<org.codirex.asm.domain.git.GitCommit>emptyList(),
                out.ok() ? null : out.text()));
  }

  /** Stages (or, with {@code reverse}, unstages) one hunk of a file. */
  void applyHunk(GitDiff.FileDiff file, GitDiff.Hunk hunk, boolean reverse, Runnable done) {
    runner.run(
        directory,
        GitCommands.applyToIndex(reverse),
        file.patchOf(hunk),
        out -> {
          refresh(out.ok() ? null : out.text());
          done.run();
        });
  }

  private void act(String what, List<String> command, Runnable after) {
    publish(current.withBusy(what));
    runner.run(
        directory,
        command,
        null,
        out -> {
          if (out.ok() && after != null) {
            after.run();
          }
          refresh(out.ok() ? null : out.text());
        });
  }

  /** Runs a command that talks to the remote, with the saved token of the host of {@code origin}. */
  private void network(String what, List<String> command) {
    publish(current.withBusy(what));
    runner.run(
        directory,
        GitCommands.originUrl(),
        null,
        found -> {
          String token = "";
          GitRemote remote = found.ok() ? GitRemote.parse(found.text().trim()) : null;
          if (remote != null && !remote.isSsh()) {
            String saved = credentials.token(remote.host());
            token = saved == null ? "" : saved;
          }
          runner.run(
              directory,
              command,
              token,
              null,
              out -> refresh(out.ok() ? null : out.text()));
        });
  }

  private void publish(GitState next) {
    current = next;
    state.setValue(next);
  }

  /** The names of the files of a list of entries. */
  static List<String> paths(List<GitStatus.Entry> entries) {
    List<String> out = new ArrayList<>();
    for (GitStatus.Entry e : entries) {
      out.add(e.path());
    }
    return out;
  }

  @Override
  protected void onCleared() {
    runner.close();
  }
}
