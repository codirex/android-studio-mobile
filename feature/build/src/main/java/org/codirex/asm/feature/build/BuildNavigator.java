package org.codirex.asm.feature.build;

/** What the build screen needs from the app (ADR-0010). The activity implements it. */
public interface BuildNavigator {

  /**
   * Shows a file the compiler complained about, in the editor of the project it belongs to.
   *
   * @param absolutePath the path as the compiler printed it
   * @param line the 1-based line of the problem
   */
  void openBuildFile(String absolutePath, int line);

  /** The build of the screen started or ended (the toolbar shows it and turns Run into Stop). */
  void buildRunning(boolean running);

  /** The compiler's errors and warnings of the build so far; replaces the earlier ones. */
  void buildProblems(java.util.List<org.codirex.asm.domain.toolchain.BuildProblem> problems);
}
