package org.codirex.asm.domain.git;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** One commit of the history, as printed by {@link GitCommands#log}. */
public final class GitCommit {

  private final String hash;
  private final String shortHash;
  private final String author;
  private final String email;
  private final long time;
  private final List<String> parents;
  private final String subject;
  private final String refs;

  private GitCommit(String[] f) {
    this.hash = f[0];
    this.shortHash = f[1];
    this.author = f[2];
    this.email = f[3];
    long t = 0;
    try {
      t = Long.parseLong(f[4]);
    } catch (NumberFormatException ignored) {
      // Keep 0.
    }
    this.time = t;
    this.parents = f[5].isEmpty() ? Collections.<String>emptyList() : java.util.Arrays.asList(f[5].split(" "));
    this.subject = f[6];
    this.refs = f.length > 7 ? f[7] : "";
  }

  /** Reads the records of {@code git log} with {@link GitCommands#LOG_FORMAT}. */
  public static List<GitCommit> parse(String output) {
    List<GitCommit> commits = new ArrayList<>();
    if (output == null) {
      return commits;
    }
    for (String record : output.split("\u001e")) {
      String r = record.startsWith("\n") ? record.substring(1) : record;
      if (r.trim().isEmpty()) {
        continue;
      }
      String[] f = r.split("\u001f", -1);
      if (f.length >= 7) {
        commits.add(new GitCommit(f));
      }
    }
    return commits;
  }

  public String hash() {
    return hash;
  }

  public String shortHash() {
    return shortHash;
  }

  public String author() {
    return author;
  }

  public String email() {
    return email;
  }

  /** Seconds since 1970. */
  public long time() {
    return time;
  }

  public List<String> parents() {
    return parents;
  }

  public boolean isMerge() {
    return parents.size() > 1;
  }

  public String subject() {
    return subject;
  }

  /** The branches and tags that point here, as git prints them ({@code HEAD -> main, tag: v1}). */
  public String refs() {
    return refs;
  }
}
