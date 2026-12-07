package org.codirex.asm.domain.git;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The result of {@code git status --porcelain=v1 -b -z}: the branch and the changed files. */
public final class GitStatus {

  /** One changed file with its two status letters (index, work tree), as git prints them. */
  public static final class Entry {
    private final char index;
    private final char worktree;
    private final String path;
    private final String originalPath;

    Entry(char index, char worktree, String path, String originalPath) {
      this.index = index;
      this.worktree = worktree;
      this.path = path;
      this.originalPath = originalPath;
    }

    public String path() {
      return path;
    }

    /** The old name of a renamed or copied file, else null. */
    public String originalPath() {
      return originalPath;
    }

    public char index() {
      return index;
    }

    public char worktree() {
      return worktree;
    }

    public boolean isUntracked() {
      return index == '?' && worktree == '?';
    }

    public boolean isIgnored() {
      return index == '!' && worktree == '!';
    }

    public boolean isConflict() {
      return index == 'U'
          || worktree == 'U'
          || (index == 'A' && worktree == 'A')
          || (index == 'D' && worktree == 'D');
    }

    /** Whether part of the change is in the index, ready to commit. */
    public boolean isStaged() {
      return !isUntracked() && !isIgnored() && !isConflict() && index != ' ';
    }

    /** Whether part of the change is only in the work tree. */
    public boolean isUnstaged() {
      return isUntracked() || (!isIgnored() && !isConflict() && worktree != ' ');
    }
  }

  private final String branch;
  private final String upstream;
  private final int ahead;
  private final int behind;
  private final boolean detached;
  private final List<Entry> entries;

  private GitStatus(String branch, String upstream, int ahead, int behind, boolean detached, List<Entry> entries) {
    this.branch = branch;
    this.upstream = upstream;
    this.ahead = ahead;
    this.behind = behind;
    this.detached = detached;
    this.entries = Collections.unmodifiableList(entries);
  }

  /** Reads the output of {@code git status --porcelain=v1 -b -z}. */
  public static GitStatus parse(String output) {
    String branch = "";
    String upstream = null;
    int ahead = 0;
    int behind = 0;
    boolean detached = false;
    List<Entry> entries = new ArrayList<>();
    if (output == null) {
      return new GitStatus(branch, null, 0, 0, false, entries);
    }
    String[] records = output.split("\0");
    for (int i = 0; i < records.length; i++) {
      String r = records[i];
      if (r.startsWith("## ")) {
        String line = r.substring(3);
        int bracket = line.indexOf(" [");
        if (bracket >= 0 && line.endsWith("]")) {
          String track = line.substring(bracket + 2, line.length() - 1);
          for (String part : track.split(", ")) {
            if (part.startsWith("ahead ")) {
              ahead = number(part.substring(6));
            } else if (part.startsWith("behind ")) {
              behind = number(part.substring(7));
            }
          }
          line = line.substring(0, bracket);
        }
        if (line.startsWith("No commits yet on ")) {
          branch = line.substring("No commits yet on ".length());
        } else if (line.startsWith("HEAD (no branch)")) {
          detached = true;
          branch = "HEAD";
        } else {
          int dots = line.indexOf("...");
          if (dots >= 0) {
            branch = line.substring(0, dots);
            upstream = line.substring(dots + 3);
          } else {
            branch = line;
          }
        }
        continue;
      }
      if (r.length() < 4 || r.charAt(2) != ' ') {
        continue;
      }
      char x = r.charAt(0);
      char y = r.charAt(1);
      String path = r.substring(3);
      String original = null;
      if ((x == 'R' || x == 'C' || y == 'R' || y == 'C') && i + 1 < records.length) {
        original = records[++i];
      }
      entries.add(new Entry(x, y, path, original));
    }
    return new GitStatus(branch, upstream, ahead, behind, detached, entries);
  }

  private static int number(String text) {
    try {
      return Integer.parseInt(text.trim());
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  public String branch() {
    return branch;
  }

  /** The tracked remote branch such as {@code origin/main}, or null. */
  public String upstream() {
    return upstream;
  }

  public int ahead() {
    return ahead;
  }

  public int behind() {
    return behind;
  }

  public boolean isDetached() {
    return detached;
  }

  public List<Entry> entries() {
    return entries;
  }

  public boolean isClean() {
    return entries.isEmpty();
  }

  public List<Entry> staged() {
    return pick(0);
  }

  public List<Entry> unstaged() {
    return pick(1);
  }

  public List<Entry> conflicts() {
    return pick(2);
  }

  private List<Entry> pick(int kind) {
    List<Entry> out = new ArrayList<>();
    for (Entry e : entries) {
      boolean take = kind == 0 ? e.isStaged() : kind == 1 ? e.isUnstaged() && !e.isConflict() : e.isConflict();
      if (take) {
        out.add(e);
      }
    }
    return out;
  }
}
