package org.codirex.asm.domain.git;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The arguments of every git run the app makes (everything after {@code git}), built in one place
 * so that a name typed by a person can never become an option. Names are checked; paths come after
 * {@code --}. The terminal service runs them in a project folder (ADR-0044).
 */
public final class GitCommands {

  /** The record format {@link GitCommit#parse} reads. */
  public static final String LOG_FORMAT = "--format=%H%x1f%h%x1f%an%x1f%ae%x1f%at%x1f%P%x1f%s%x1f%D%x1e";

  /** The line format {@link GitBranch#parse} reads. */
  public static final String BRANCH_FORMAT =
      "--format=%(HEAD)\t%(refname)\t%(refname:short)\t%(upstream:short)\t%(upstream:track)\t%(objectname:short)\t%(contents:subject)";

  private static final Pattern REF = Pattern.compile("^[A-Za-z0-9_][A-Za-z0-9_./@#+-]*$");
  private static final Pattern FOLDER = Pattern.compile("^[A-Za-z0-9_][A-Za-z0-9_.-]*$");

  private GitCommands() {}

  /** Whether {@code name} may be used as a branch, tag, remote or revision. */
  public static boolean isSafeRef(String name) {
    return name != null
        && name.length() <= 200
        && REF.matcher(name).matches()
        && !name.contains("..")
        && !name.endsWith("/")
        && !name.endsWith(".lock");
  }

  /** Whether {@code name} may be the folder of a clone. */
  public static boolean isSafeFolder(String name) {
    return name != null && name.length() <= 100 && FOLDER.matcher(name).matches() && !name.equals("..");
  }

  public static List<String> status() {
    return list("status", "--porcelain=v1", "-b", "-z", "--untracked-files=all");
  }

  /** The newest {@code limit} commits of {@code ref} (null: HEAD), optionally of one file. */
  public static List<String> log(int limit, String ref, String path) {
    List<String> a = list("log", "-n", String.valueOf(Math.max(1, Math.min(limit, 1000))), LOG_FORMAT);
    if (ref != null) {
      a.add(ref(ref));
    }
    if (path != null) {
      a.add("--");
      a.add(path(path));
    }
    return a;
  }

  /** The newest {@code limit} commits of every branch, tag and remote branch. */
  public static List<String> logAll(int limit) {
    return list("log", "--all", "-n", String.valueOf(Math.max(1, Math.min(limit, 1000))), LOG_FORMAT);
  }

  /** The value of a setting that applies in the repository, such as {@code user.email}. */
  public static List<String> configValue(String key) {
    if (key == null || !key.matches("[a-z]+[.][a-z]+")) {
      throw new IllegalArgumentException("not a setting: " + key);
    }
    return list("config", "--get", key);
  }

  /** Who last changed each line of a file (machine readable, one full record per line). */
  public static List<String> blame(String path) {
    return list("blame", "--line-porcelain", "--", path(path));
  }

  /** The changes of one file or, with a null path, of everything, in the work tree or in the index. */
  public static List<String> diff(String path, boolean staged) {
    List<String> a = list("diff", "--no-color", "--no-ext-diff");
    if (staged) {
      a.add("--cached");
    }
    if (path != null) {
      a.add("--");
      a.add(path(path));
    }
    return a;
  }

  /** An untracked file as one big addition (git exits with 1 when the files differ). */
  public static List<String> diffUntracked(String path) {
    return list("diff", "--no-color", "--no-ext-diff", "--no-index", "--", "/dev/null", path(path));
  }

  /** What one commit changed. */
  public static List<String> show(String commit) {
    return list("show", "--no-color", "--no-ext-diff", "--format=", ref(commit));
  }

  public static List<String> stage(List<String> paths) {
    return withPaths(list("add", "-A"), paths);
  }

  public static List<String> unstage(List<String> paths) {
    return withPaths(list("restore", "--staged"), paths);
  }

  /** Throws the changes of tracked files away. */
  public static List<String> discard(List<String> paths) {
    return withPaths(list("restore"), paths);
  }

  /** Deletes untracked files. */
  public static List<String> deleteUntracked(List<String> paths) {
    return withPaths(list("clean", "-f"), paths);
  }

  /** Applies a patch read from standard input to the index ({@code reverse} takes it out again). */
  public static List<String> applyToIndex(boolean reverse) {
    List<String> a = list("apply", "--cached", "--recount", "--whitespace=nowarn");
    if (reverse) {
      a.add("-R");
    }
    a.add("-");
    return a;
  }

  /** Applies a patch read from standard input to the work tree ({@code reverse} undoes a hunk). */
  public static List<String> applyToTree(boolean reverse) {
    List<String> a = list("apply", "--recount", "--whitespace=nowarn");
    if (reverse) {
      a.add("-R");
    }
    a.add("-");
    return a;
  }

  public static List<String> commit(String message, boolean amend, boolean signOff) {
    if ((message == null || message.trim().isEmpty()) && !amend) {
      throw new IllegalArgumentException("the commit message is empty");
    }
    List<String> a = list("commit");
    if (message != null && !message.trim().isEmpty()) {
      a.add("-m");
      a.add(message);
    } else {
      a.add("--no-edit");
    }
    if (amend) {
      a.add("--amend");
    }
    if (signOff) {
      a.add("--signoff");
    }
    return a;
  }

  public static List<String> branches() {
    return list("for-each-ref", BRANCH_FORMAT, "refs/heads", "refs/remotes");
  }

  public static List<String> switchTo(String branch) {
    return list("switch", ref(branch));
  }

  /** Makes a branch and switches to it; {@code startPoint} may be null. */
  public static List<String> createBranch(String name, String startPoint) {
    List<String> a = list("switch", "-c", ref(name));
    if (startPoint != null) {
      a.add(ref(startPoint));
    }
    return a;
  }

  public static List<String> deleteBranch(String name, boolean force) {
    return list("branch", force ? "-D" : "-d", ref(name));
  }

  public static List<String> merge(String branch) {
    return list("merge", "--no-edit", ref(branch));
  }

  public static List<String> rebase(String onto) {
    return list("rebase", ref(onto));
  }

  /** Ends a merge, rebase or cherry-pick that stopped on a conflict. */
  public static List<String> abort(String operation) {
    if (!Arrays.asList("merge", "rebase", "cherry-pick", "revert").contains(operation)) {
      throw new IllegalArgumentException("unknown operation " + operation);
    }
    return list(operation, "--abort");
  }

  /** Finishes an operation that stopped on a conflict once the conflicts are resolved and staged. */
  public static List<String> continueOperation(String operation) {
    if ("merge".equals(operation)) {
      return list("commit", "--no-edit");
    }
    if (Arrays.asList("rebase", "cherry-pick", "revert").contains(operation)) {
      return list(operation, "--continue");
    }
    throw new IllegalArgumentException("unknown operation " + operation);
  }

  /** Takes {@code ours} or {@code theirs} for a file that is in conflict (stage it afterwards). */
  public static List<String> resolveSide(String path, boolean ours) {
    return list("restore", ours ? "--ours" : "--theirs", "--", path(path));
  }

  /** Moves the current branch to {@code commit}; {@code mode} is soft, mixed or hard. */
  public static List<String> reset(String mode, String commit) {
    if (!Arrays.asList("soft", "mixed", "hard").contains(mode)) {
      throw new IllegalArgumentException("unknown reset mode " + mode);
    }
    return list("reset", "--" + mode, ref(commit));
  }

  public static List<String> cherryPick(String commit) {
    return list("cherry-pick", ref(commit));
  }

  public static List<String> revert(String commit) {
    return list("revert", "--no-edit", ref(commit));
  }

  public static List<String> stashPush(String message) {
    List<String> a = list("stash", "push", "--include-untracked");
    if (message != null && !message.trim().isEmpty()) {
      a.add("-m");
      a.add(message);
    }
    return a;
  }

  public static List<String> stashList() {
    return list("stash", "list", "--format=%gd%x09%s");
  }

  public static List<String> stashPop(int index) {
    return list("stash", "pop", "stash@{" + Math.max(0, index) + "}");
  }

  public static List<String> stashDrop(int index) {
    return list("stash", "drop", "stash@{" + Math.max(0, index) + "}");
  }

  /** A lightweight tag, or an annotated one if {@code message} is not empty. */
  public static List<String> tag(String name, String message) {
    if (message == null || message.trim().isEmpty()) {
      return list("tag", ref(name));
    }
    return list("tag", "-a", ref(name), "-m", message);
  }

  /** The tags, newest first. */
  public static List<String> tags() {
    return list("tag", "--list", "--sort=-creatordate");
  }

  public static List<String> deleteTag(String name) {
    return list("tag", "-d", ref(name));
  }

  /** The address of {@code origin}. */
  public static List<String> originUrl() {
    return list("remote", "get-url", "origin");
  }

  public static List<String> remotes() {
    return list("remote", "-v");
  }

  public static List<String> addRemote(String name, String url) {
    return list("remote", "add", ref(name), remoteUrl(url));
  }

  public static List<String> setRemoteUrl(String name, String url) {
    return list("remote", "set-url", ref(name), remoteUrl(url));
  }

  public static List<String> removeRemote(String name) {
    return list("remote", "remove", ref(name));
  }

  /** Fetches one remote, or all of them if {@code remote} is null. */
  public static List<String> fetch(String remote, boolean prune) {
    List<String> a = list("fetch", "--progress");
    if (prune) {
      a.add("--prune");
    }
    a.add(remote == null ? "--all" : ref(remote));
    return a;
  }

  public static List<String> pull(boolean rebase) {
    return list("pull", "--progress", rebase ? "--rebase" : "--no-rebase");
  }

  /** Pushes a branch. A forced push is always "with lease": it refuses to overwrite work it has not seen. */
  public static List<String> push(String remote, String branch, boolean setUpstream, boolean force) {
    List<String> a = list("push", "--progress");
    if (setUpstream) {
      a.add("-u");
    }
    if (force) {
      a.add("--force-with-lease");
    }
    a.add(ref(remote));
    a.add(ref(branch));
    return a;
  }

  /** Publishes a tag. */
  public static List<String> pushTag(String remote, String tag) {
    return list("push", "--progress", ref(remote), ref(tag));
  }

  /** Clones into the folder {@code folder} of the working directory (the projects folder). */
  public static List<String> clone(String url, String folder, String branch, int depth, boolean submodules) {
    String address = remoteUrl(url);
    if (!isSafeFolder(folder)) {
      throw new IllegalArgumentException("not a folder name: " + folder);
    }
    List<String> a = list("clone", "--progress");
    if (branch != null && !branch.isEmpty()) {
      a.add("--branch");
      a.add(ref(branch));
    }
    if (depth > 0) {
      a.add("--depth");
      a.add(String.valueOf(depth));
    }
    if (submodules) {
      a.add("--recurse-submodules");
    }
    a.add("--");
    a.add(address);
    a.add(folder);
    return a;
  }

  /** The branches of a remote, to offer a choice before cloning. */
  public static List<String> listRemoteBranches(String url) {
    return list("ls-remote", "--heads", "--", remoteUrl(url));
  }

  public static List<String> init(String branch) {
    return list("init", "-b", ref(branch));
  }

  /** Sets a value of the global git configuration, for example {@code user.name}. */
  public static List<String> setGlobal(String key, String value) {
    if (!Pattern.matches("[a-z][a-z0-9]*\\.[A-Za-z][A-Za-z0-9.]*", String.valueOf(key))) {
      throw new IllegalArgumentException("not a configuration key: " + key);
    }
    return list("config", "--global", key, value == null ? "" : value);
  }

  public static List<String> getGlobal(String key) {
    return list("config", "--global", "--get", key);
  }

  private static String remoteUrl(String url) {
    GitRemote remote = GitRemote.parse(url);
    if (remote == null) {
      throw new IllegalArgumentException("not a repository address: " + url);
    }
    return remote.url();
  }

  private static String ref(String name) {
    if (!isSafeRef(name)) {
      throw new IllegalArgumentException("not a valid name: " + name);
    }
    return name;
  }

  private static String path(String path) {
    if (path == null || path.isEmpty() || path.indexOf('\0') >= 0) {
      throw new IllegalArgumentException("not a path");
    }
    return path;
  }

  private static List<String> withPaths(List<String> start, List<String> paths) {
    if (paths == null || paths.isEmpty()) {
      throw new IllegalArgumentException("no files");
    }
    start.add("--");
    for (String p : paths) {
      start.add(path(p));
    }
    return start;
  }

  private static List<String> list(String... items) {
    return new ArrayList<>(Arrays.asList(items));
  }
}
