package org.codirex.asm.domain.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The problems of the open project from every source: the language servers, which report per file,
 * and the last Gradle build, which reports all at once. A source replaces only its own earlier
 * report. Safe to use from any thread; the listener is called on the thread that made the change.
 */
public final class ProblemBoard {

  private static final Comparator<Problem> ORDER =
      new Comparator<Problem>() {
        @Override
        public int compare(Problem a, Problem b) {
          int bySeverity = a.severity().compareTo(b.severity());
          if (bySeverity != 0) {
            return bySeverity;
          }
          int byPath = a.path().compareTo(b.path());
          if (byPath != 0) {
            return byPath;
          }
          return Integer.compare(a.line(), b.line());
        }
      };

  private final Object lock = new Object();
  private final Map<String, List<Problem>> byFile = new HashMap<>();
  private List<Problem> build = Collections.emptyList();
  private List<Problem> analysis = Collections.emptyList();
  private Runnable listener;

  /** Called after each change of the board; one listener at a time. */
  public void setListener(Runnable listener) {
    synchronized (lock) {
      this.listener = listener;
    }
  }

  /** Replaces what a language server said about one file; an empty list clears the file. */
  public void setFile(String path, List<Problem> problems) {
    Runnable toCall;
    synchronized (lock) {
      List<Problem> before = byFile.get(path);
      if (problems.isEmpty()) {
        if (before == null) {
          return;
        }
        byFile.remove(path);
      } else {
        if (problems.equals(before)) {
          return;
        }
        byFile.put(path, new ArrayList<>(problems));
      }
      toCall = listener;
    }
    if (toCall != null) {
      toCall.run();
    }
  }

  /** Replaces the problems of the last build. */
  public void setBuild(List<Problem> problems) {
    Runnable toCall;
    synchronized (lock) {
      if (problems.equals(build)) {
        return;
      }
      build = new ArrayList<>(problems);
      toCall = listener;
    }
    if (toCall != null) {
      toCall.run();
    }
  }

  /** Replaces the problems of the last whole-project analysis (clang-tidy). */
  public void setAnalysis(List<Problem> problems) {
    Runnable toCall;
    synchronized (lock) {
      if (problems.equals(analysis)) {
        return;
      }
      analysis = new ArrayList<>(problems);
      toCall = listener;
    }
    if (toCall != null) {
      toCall.run();
    }
  }

  /** Forgets everything, for another project. */
  public void clear() {
    Runnable toCall;
    synchronized (lock) {
      if (byFile.isEmpty() && build.isEmpty() && analysis.isEmpty()) {
        return;
      }
      byFile.clear();
      build = Collections.emptyList();
      analysis = Collections.emptyList();
      toCall = listener;
    }
    if (toCall != null) {
      toCall.run();
    }
  }

  /** All problems, errors first, then by file and line. A problem both sources found shows once. */
  public List<Problem> snapshot() {
    List<Problem> all = new ArrayList<>();
    synchronized (lock) {
      for (List<Problem> list : byFile.values()) {
        all.addAll(list);
      }
      for (Problem problem : build) {
        if (!all.contains(problem)) {
          all.add(problem);
        }
      }
      for (Problem problem : analysis) {
        if (!all.contains(problem)) {
          all.add(problem);
        }
      }
    }
    Collections.sort(all, ORDER);
    return all;
  }

  public int count(Problem.Severity severity) {
    int count = 0;
    for (Problem problem : snapshot()) {
      if (problem.severity() == severity) {
        count++;
      }
    }
    return count;
  }

  /** Errors and warnings; what the badge counts. */
  public int badge() {
    return count(Problem.Severity.ERROR) + count(Problem.Severity.WARNING);
  }
}
