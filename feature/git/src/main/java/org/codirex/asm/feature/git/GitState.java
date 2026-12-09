package org.codirex.asm.feature.git;

import java.util.Collections;
import java.util.List;
import org.codirex.asm.domain.git.GitCommit;
import org.codirex.asm.domain.git.GitStatus;

/** What the git screen shows: the status, the history, and whether something is running. */
final class GitState {

  final GitStatus status;
  final List<GitCommit> commits;
  /** The folder is not a git repository (yet). */
  final boolean notRepository;
  /** Text of what is running ("push"), or null. */
  final String busy;
  /** The output of the last run that failed, or null. */
  final String error;
  /** The operation that stopped halfway ("merge", "rebase", "cherry-pick", "revert"), or null. */
  final String operation;

  GitState(GitStatus status, List<GitCommit> commits, boolean notRepository, String busy, String error) {
    this(status, commits, notRepository, busy, error, null);
  }

  GitState(
      GitStatus status,
      List<GitCommit> commits,
      boolean notRepository,
      String busy,
      String error,
      String operation) {
    this.status = status;
    this.commits = commits == null ? Collections.<GitCommit>emptyList() : commits;
    this.notRepository = notRepository;
    this.busy = busy;
    this.error = error;
    this.operation = operation;
  }

  GitState withBusy(String text) {
    return new GitState(status, commits, notRepository, text, null, operation);
  }

  GitState withError(String text) {
    return new GitState(status, commits, notRepository, null, text, operation);
  }
}
