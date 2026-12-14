package org.codirex.asm.domain.lsp;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The user configuration of clangd for the project that is open (ADR-0045): where its compilation
 * database is, which language standards apply when there is none, and whether clang-tidy runs.
 * Written to {@code ~/.config/clangd/config.yaml}, so the server needs no command line switch for
 * any of it.
 */
public final class ClangdConfig {

  private static final Pattern STANDARD = Pattern.compile("[a-z0-9+]{3,8}");
  private static final String DATABASE = "compile_commands.json";
  private static final int MAX_DEPTH = 6;
  private static final int MAX_FOLDERS = 2000;
  private static final List<String> SKIPPED =
      Arrays.asList(".git", ".gradle", ".idea", "node_modules", ".cache", "src");
  /** Checks that find real problems without drowning a small project in style remarks. */
  private static final List<String> CHECKS =
      Arrays.asList("bugprone-*", "clang-analyzer-*", "performance-*");
  /** A check of those that flags nearly every function with two parameters of one type. */
  private static final String NOISY = "bugprone-easily-swappable-parameters";

  private final String project;
  private String database;
  private String cStandard = "c17";
  private String cppStandard = "c++17";
  private boolean tidy;
  private boolean backgroundIndex = true;
  private boolean headerInsertion = true;
  private boolean exceptionsAndRtti = true;
  private final List<String> includes = new ArrayList<>();
  private final List<String> systemIncludes = new ArrayList<>();

  /** @param project the absolute path of the project folder */
  public ClangdConfig(String project) {
    this.project = project;
  }

  /** The folder of the compilation database; with one, the language standards are left to it. */
  public ClangdConfig database(String folder) {
    this.database = folder;
    return this;
  }

  /** The standards used for files without a compilation database entry; unknown names are ignored. */
  public ClangdConfig standards(String c, String cpp) {
    if (c != null && STANDARD.matcher(c).matches()) {
      this.cStandard = c;
    }
    if (cpp != null && STANDARD.matcher(cpp).matches()) {
      this.cppStandard = cpp;
    }
    return this;
  }

  public ClangdConfig tidy(boolean on) {
    this.tidy = on;
    return this;
  }

  /** Whether clangd indexes the whole project in the background, not only the open files. */
  public ClangdConfig backgroundIndex(boolean on) {
    this.backgroundIndex = on;
    return this;
  }

  /** Whether a completion that needs a header adds its #include. */
  public ClangdConfig headerInsertion(boolean on) {
    this.headerInsertion = on;
    return this;
  }

  /** Off: C++ files are analysed with -fno-exceptions and -fno-rtti. */
  public ClangdConfig exceptionsAndRtti(boolean on) {
    this.exceptionsAndRtti = on;
    return this;
  }

  public ClangdConfig include(String folder) {
    includes.add(folder);
    return this;
  }

  public ClangdConfig systemInclude(String folder) {
    systemIncludes.add(folder);
    return this;
  }

  public String render() {
    String where = quote(regex(project) + "/.*");
    StringBuilder out = new StringBuilder();
    out.append("# Written by Android Studio Mobile for the open project; do not edit.\n");
    out.append("If:\n  PathMatch: ").append(where).append('\n');
    boolean withFlags = database == null && (!includes.isEmpty() || !systemIncludes.isEmpty());
    if (database != null || withFlags) {
      out.append("CompileFlags:\n");
      if (database != null) {
        out.append("  CompilationDatabase: ").append(quote(database)).append('\n');
      }
      if (withFlags) {
        List<String> flags = new ArrayList<>();
        for (String folder : includes) {
          flags.add("-I" + folder);
        }
        for (String folder : systemIncludes) {
          flags.add("-isystem");
          flags.add(folder);
        }
        out.append("  Add: ").append(list(flags)).append('\n');
      }
    }
    out.append("Index:\n  Background: ").append(backgroundIndex ? "Build" : "Skip").append('\n');
    out.append("Completion:\n  HeaderInsertion: ")
        .append(headerInsertion ? "IWYU" : "Never")
        .append('\n');
    out.append("Diagnostics:\n  ClangTidy:\n");
    if (tidy) {
      out.append("    Add: ").append(list(CHECKS)).append('\n');
      out.append("    Remove: ").append(list(Collections.singletonList(NOISY))).append('\n');
    } else {
      out.append("    Remove: ").append(list(Collections.singletonList("*"))).append('\n');
    }
    if (database == null) {
      out.append("---\nIf:\n  PathMatch: ")
          .append(quote(regex(project) + "/.*\\.c"))
          .append("\nCompileFlags:\n  Add: ")
          .append(list(Collections.singletonList("-std=" + cStandard)))
          .append('\n');
      out.append("---\nIf:\n  PathMatch: ")
          .append(quote(regex(project) + "/.*\\.(h|cc|cpp|cxx|hpp|hh|hxx)"))
          .append("\nCompileFlags:\n  Add: ")
          .append(list(Collections.singletonList("-std=" + cppStandard)))
          .append('\n');
    }
    if (!exceptionsAndRtti) {
      out.append("---\nIf:\n  PathMatch: ")
          .append(quote(regex(project) + "/.*\\.(h|cc|cpp|cxx|hpp|hh|hxx)"))
          .append("\nCompileFlags:\n  Add: ")
          .append(list(Arrays.asList("-fno-exceptions", "-fno-rtti")))
          .append('\n');
    }
    return out.toString();
  }

  /** A string that may hold anything, as a YAML single quoted scalar. */
  static String quote(String text) {
    return "'" + text.replace("'", "''") + "'";
  }

  private static String list(List<String> items) {
    StringBuilder out = new StringBuilder("[");
    for (int i = 0; i < items.size(); i++) {
      if (i > 0) {
        out.append(", ");
      }
      out.append(quote(items.get(i)));
    }
    return out.append(']').toString();
  }

  /** A path as a regular expression of clangd (POSIX extended). */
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

  // ---- what the project holds ----

  /**
   * The folder of the best {@code compile_commands.json} under {@code project}, or null. A match
   * for the build type comes first, then the earlier ABI of {@code abis}, then the shallower folder,
   * then the newer file.
   */
  public static String findDatabase(File project, String buildType, List<String> abis) {
    List<File> found = new ArrayList<>();
    Deque<File> pending = new ArrayDeque<>();
    Deque<Integer> depths = new ArrayDeque<>();
    pending.add(project);
    depths.add(0);
    int visited = 0;
    while (!pending.isEmpty() && visited < MAX_FOLDERS) {
      File folder = pending.poll();
      int depth = depths.poll();
      visited++;
      if (new File(folder, DATABASE).isFile()) {
        found.add(folder);
      }
      File[] children = folder.listFiles();
      if (children == null || depth >= MAX_DEPTH) {
        continue;
      }
      for (File child : children) {
        if (child.isDirectory() && !SKIPPED.contains(child.getName())) {
          pending.add(child);
          depths.add(depth + 1);
        }
      }
    }
    if (found.isEmpty()) {
      return null;
    }
    final String type = buildType == null ? "" : buildType.toLowerCase(Locale.ROOT);
    final String root = project.getPath();
    final List<String> order = abis == null ? Collections.<String>emptyList() : abis;
    Collections.sort(
        found,
        new Comparator<File>() {
          @Override
          public int compare(File a, File b) {
            int byType = Integer.compare(typeRank(a), typeRank(b));
            if (byType != 0) {
              return byType;
            }
            int byAbi = Integer.compare(abiRank(a), abiRank(b));
            if (byAbi != 0) {
              return byAbi;
            }
            int byDepth = Integer.compare(depthOf(a), depthOf(b));
            if (byDepth != 0) {
              return byDepth;
            }
            return Long.compare(
                new File(b, DATABASE).lastModified(), new File(a, DATABASE).lastModified());
          }

          private int typeRank(File f) {
            return type.isEmpty() || !("/" + relative(f).toLowerCase(Locale.ROOT) + "/").contains("/" + type + "/")
                ? 1
                : 0;
          }

          private int abiRank(File f) {
            int index = order.indexOf(f.getName());
            return index < 0 ? order.size() : index;
          }

          private int depthOf(File f) {
            return relative(f).split("/").length;
          }

          private String relative(File f) {
            String path = f.getPath();
            return path.startsWith(root) ? path.substring(root.length()) : path;
          }
        });
    return found.get(0).getPath();
  }

  /**
   * The folders with the native sources of a project, for a project that has no compilation
   * database yet: the usual {@code src/main/cpp} and {@code jni} of the project and of its modules,
   * each with its direct subfolders.
   */
  public static List<String> sourceFolders(File project) {
    List<File> roots = new ArrayList<>();
    roots.add(project);
    File[] modules = project.listFiles();
    if (modules != null) {
      Arrays.sort(modules);
      for (File module : modules) {
        if (module.isDirectory() && !SKIPPED.contains(module.getName())) {
          roots.add(module);
        }
      }
    }
    List<String> found = new ArrayList<>();
    for (File root : roots) {
      for (String name : new String[] {"src/main/cpp", "src/main/jni", "jni"}) {
        File folder = new File(root, name);
        if (!folder.isDirectory()) {
          continue;
        }
        found.add(folder.getPath());
        File[] inside = folder.listFiles();
        if (inside == null) {
          continue;
        }
        Arrays.sort(inside);
        for (File sub : inside) {
          if (sub.isDirectory() && found.size() < 30) {
            found.add(sub.getPath());
          }
        }
      }
    }
    return found;
  }

  /**
   * The {@code usr/include} of the newest NDK sysroot under {@code sdk/ndk}, or null. Only the
   * headers are used (jni.h, android/log.h); the compiler is the one of the userland.
   */
  public static String ndkHeaders(File sdkRoot) {
    File[] versions = new File(sdkRoot, "ndk").listFiles();
    if (versions == null) {
      return null;
    }
    Arrays.sort(
        versions,
        new Comparator<File>() {
          @Override
          public int compare(File a, File b) {
            return compareVersions(b.getName(), a.getName());
          }
        });
    for (File version : versions) {
      File[] hosts = new File(version, "toolchains/llvm/prebuilt").listFiles();
      if (hosts == null) {
        continue;
      }
      Arrays.sort(hosts);
      for (File host : hosts) {
        File include = new File(host, "sysroot/usr/include");
        if (include.isDirectory()) {
          return include.getPath();
        }
      }
    }
    return null;
  }

  /** Orders dotted version names by their numbers: 26.1.1 is after 25.2.9. */
  static int compareVersions(String a, String b) {
    String[] x = a.split("\\.");
    String[] y = b.split("\\.");
    for (int i = 0; i < Math.max(x.length, y.length); i++) {
      int p = i < x.length ? number(x[i]) : 0;
      int q = i < y.length ? number(y[i]) : 0;
      if (p != q) {
        return Integer.compare(p, q);
      }
    }
    return 0;
  }

  private static int number(String part) {
    try {
      return Integer.parseInt(part);
    } catch (NumberFormatException e) {
      return 0;
    }
  }
}
