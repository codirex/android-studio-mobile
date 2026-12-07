package org.codirex.asm.domain.git;

import java.util.ArrayList;
import java.util.List;

/** A local or remote branch, from {@link GitCommands#branches()}. */
public final class GitBranch {

  private final String name;
  private final boolean remote;
  private final boolean current;
  private final String upstream;
  private final String track;
  private final String shortHash;
  private final String subject;

  private GitBranch(String name, boolean remote, boolean current, String upstream, String track, String shortHash, String subject) {
    this.name = name;
    this.remote = remote;
    this.current = current;
    this.upstream = upstream;
    this.track = track;
    this.shortHash = shortHash;
    this.subject = subject;
  }

  /** Reads the lines of {@code for-each-ref} with {@link GitCommands#BRANCH_FORMAT}; {@code origin/HEAD} is skipped. */
  public static List<GitBranch> parse(String output) {
    List<GitBranch> branches = new ArrayList<>();
    if (output == null) {
      return branches;
    }
    for (String line : output.split("\n")) {
      String[] f = line.split("\t", -1);
      if (f.length < 7) {
        continue;
      }
      boolean remote = f[1].startsWith("refs/remotes/");
      if (remote && f[1].endsWith("/HEAD")) {
        continue;
      }
      branches.add(new GitBranch(f[2], remote, "*".equals(f[0]), f[3], f[4], f[5], f[6]));
    }
    return branches;
  }

  /** {@code main} or, for a remote branch, {@code origin/main}. */
  public String name() {
    return name;
  }

  public boolean isRemote() {
    return remote;
  }

  public boolean isCurrent() {
    return current;
  }

  /** The branch this one tracks, or an empty string. */
  public String upstream() {
    return upstream;
  }

  /** Git's own words for the distance to the upstream, such as {@code [ahead 1]}; may be empty. */
  public String track() {
    return track;
  }

  public String shortHash() {
    return shortHash;
  }

  public String subject() {
    return subject;
  }
}
