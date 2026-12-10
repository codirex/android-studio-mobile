package org.codirex.asm.domain.editor;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * clang-tidy over a whole project (ADR-0045): which files to check, the runs (arguments) that check
 * them in small batches, and what its output means as {@link Problem}s. Pure Java: the UI process
 * builds the arguments and reads the output, the terminal service runs the program.
 */
public final class ClangTidy {

  /** Who found the problem, for the person to read. */
  public static final String SOURCE = "clang-tidy";

  /** Files per run: few enough to cancel soon and to keep the argument list short. */
  static final int BATCH = 25;

  private static final String CHECKS =
      "bugprone-*,clang-analyzer-*,performance-*,-bugprone-easily-swappable-parameters";
  private static final List<String> SKIPPED =
      Arrays.asList(".git", ".gradle", ".idea", ".cxx", ".cache", "build", "node_modules", "cmake-build-debug");
  private static final int MAX_DEPTH = 8;
  private static final int MAX_FILES = 2000;
  private static final Pattern LINE =
      Pattern.compile("^(/[^\\n]*?):(\\d+):(\\d+): (warning|error): (.*)$");

  private ClangTidy() {}

  /** Whether clang-tidy checks the file itself: a translation unit, not a header. */
  public static boolean isSource(String path) {
    String name = path.toLowerCase(Locale.ROOT);
    return name.endsWith(".c") || name.endsWith(".cc") || name.endsWith(".cpp") || name.endsWith(".cxx");
  }

  /** The C and C++ sources of a project, relative to it and sorted; build folders are skipped. */
  public static List<String> sources(File project) {
    List<String> found = new ArrayList<>();
    Deque<File> pending = new ArrayDeque<>();
    Deque<Integer> depths = new ArrayDeque<>();
    pending.add(project);
    depths.add(0);
    String root = project.getPath();
    while (!pending.isEmpty() && found.size() < MAX_FILES) {
      File folder = pending.poll();
      int depth = depths.poll();
      File[] children = folder.listFiles();
      if (children == null) {
        continue;
      }
      for (File child : children) {
        if (child.isDirectory()) {
          if (depth < MAX_DEPTH && !SKIPPED.contains(child.getName())) {
            pending.add(child);
            depths.add(depth + 1);
          }
        } else if (isSource(child.getName())) {
          String path = child.getPath();
          found.add(path.startsWith(root + "/") ? path.substring(root.length() + 1) : path);
        }
      }
    }
    java.util.Collections.sort(found);
    return found;
  }

  /**
   * The runs that check {@code files} (relative to {@code project}). Each is the argument list of
   * one clang-tidy, program name first.
   *
   * @param database the folder of {@code compile_commands.json}, or null: the files are then checked
   *     with the standards and include folders given
   * @param projectChecks whether the project has a {@code .clang-tidy} file, which then decides the checks
   */
  public static List<List<String>> runs(
      String project,
      List<String> files,
      String database,
      String cStandard,
      String cppStandard,
      List<String> includes,
      boolean projectChecks) {
    List<List<String>> runs = new ArrayList<>();
    if (database != null) {
      batches(runs, project, files, database, null, includes, projectChecks);
    } else {
      List<String> c = new ArrayList<>();
      List<String> cpp = new ArrayList<>();
      for (String file : files) {
        (file.toLowerCase(Locale.ROOT).endsWith(".c") ? c : cpp).add(file);
      }
      batches(runs, project, c, null, "-std=" + cStandard, includes, projectChecks);
      batches(runs, project, cpp, null, "-std=" + cppStandard, includes, projectChecks);
    }
    return runs;
  }

  private static void batches(
      List<List<String>> runs,
      String project,
      List<String> files,
      String database,
      String standard,
      List<String> includes,
      boolean projectChecks) {
    for (int from = 0; from < files.size(); from += BATCH) {
      List<String> run = new ArrayList<>();
      run.add("clang-tidy");
      run.add("--quiet");
      run.add("--header-filter=^" + regex(project) + "/");
      if (!projectChecks) {
        run.add("--checks=" + CHECKS);
      }
      if (database != null) {
        run.add("-p");
        run.add(database);
      }
      run.addAll(files.subList(from, Math.min(files.size(), from + BATCH)));
      if (database == null) {
        run.add("--");
        run.add(standard);
        for (String folder : includes) {
          run.add("-I" + folder);
        }
      }
      runs.add(run);
    }
  }

  /**
   * The problems in the output of clang-tidy for files inside {@code project} (an absolute path).
   * Notes are left out, and a problem found through several files shows once.
   */
  public static List<Problem> parse(String output, String project) {
    Set<Problem> found = new LinkedHashSet<>();
    String prefix = project.endsWith("/") ? project : project + "/";
    if (output == null) {
      return new ArrayList<>(found);
    }
    for (String line : output.split("\n")) {
      Matcher m = LINE.matcher(line);
      if (!m.matches() || !m.group(1).startsWith(prefix)) {
        continue;
      }
      found.add(
          new Problem(
              "error".equals(m.group(4)) ? Problem.Severity.ERROR : Problem.Severity.WARNING,
              SOURCE,
              m.group(1).substring(prefix.length()),
              Integer.parseInt(m.group(2)),
              Integer.parseInt(m.group(3)),
              m.group(5)));
    }
    return new ArrayList<>(found);
  }

  /** A path as a regular expression of clang-tidy (POSIX extended). */
  static String regex(String path) {
    StringBuilder out = new StringBuilder();
    for (int i = 0; i < path.length(); i++) {
      char c = path.charAt(i);
      if ("\\.^$|?*+()[]{}".indexOf(c) >= 0) {
        out.append('\\');
      }
      out.append(c);
    }
    return out.toString();
  }
}
