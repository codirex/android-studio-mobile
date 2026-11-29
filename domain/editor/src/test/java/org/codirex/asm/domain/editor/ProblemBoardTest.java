package org.codirex.asm.domain.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class ProblemBoardTest {

  private static Problem error(String path, int line, String message) {
    return new Problem(Problem.Severity.ERROR, "Java", path, line, 1, message);
  }

  private static Problem warning(String path, int line, String message) {
    return new Problem(Problem.Severity.WARNING, "Java", path, line, 1, message);
  }

  @Test
  public void errorsSortFirstThenFileAndLine() {
    ProblemBoard board = new ProblemBoard();
    board.setFile("b/B.java", Arrays.asList(warning("b/B.java", 1, "w"), error("b/B.java", 9, "e2")));
    board.setFile("a/A.java", Arrays.asList(error("a/A.java", 5, "e1")));
    assertEquals(
        Arrays.asList("e1", "e2", "w"),
        Arrays.asList(
            board.snapshot().get(0).message(),
            board.snapshot().get(1).message(),
            board.snapshot().get(2).message()));
  }

  @Test
  public void aFileReportReplacesTheEarlierOne() {
    ProblemBoard board = new ProblemBoard();
    board.setFile("A.java", Arrays.asList(error("A.java", 1, "x")));
    board.setFile("A.java", Arrays.asList(error("A.java", 2, "y")));
    assertEquals(1, board.snapshot().size());
    assertEquals("y", board.snapshot().get(0).message());
    board.setFile("A.java", Collections.<Problem>emptyList());
    assertTrue(board.snapshot().isEmpty());
  }

  @Test
  public void theBuildAndTheServerAreIndependent() {
    ProblemBoard board = new ProblemBoard();
    board.setFile("A.java", Arrays.asList(error("A.java", 1, "x")));
    board.setBuild(Arrays.asList(new Problem(Problem.Severity.ERROR, "Gradle", "B.java", 3, 1, "y")));
    assertEquals(2, board.snapshot().size());
    board.setFile("A.java", Collections.<Problem>emptyList());
    assertEquals(1, board.snapshot().size());
  }

  @Test
  public void theSameProblemFromBothSourcesShowsOnce() {
    ProblemBoard board = new ProblemBoard();
    Problem p = error("A.java", 1, "x");
    board.setFile("A.java", Arrays.asList(p));
    board.setBuild(Arrays.asList(p));
    assertEquals(1, board.snapshot().size());
  }

  @Test
  public void badgeCountsErrorsAndWarningsNotInfo() {
    ProblemBoard board = new ProblemBoard();
    board.setFile(
        "A.java",
        Arrays.asList(
            error("A.java", 1, "e"),
            warning("A.java", 2, "w"),
            new Problem(Problem.Severity.INFO, "Java", "A.java", 3, 1, "i")));
    assertEquals(2, board.badge());
    assertEquals(1, board.count(Problem.Severity.ERROR));
  }

  @Test
  public void listenerHearsRealChangesOnly() {
    ProblemBoard board = new ProblemBoard();
    final AtomicInteger calls = new AtomicInteger();
    board.setListener(
        new Runnable() {
          @Override
          public void run() {
            calls.incrementAndGet();
          }
        });
    board.setFile("A.java", Arrays.asList(error("A.java", 1, "x")));
    board.setFile("A.java", Arrays.asList(error("A.java", 1, "x")));
    board.setFile("B.java", Collections.<Problem>emptyList());
    board.setBuild(Collections.<Problem>emptyList());
    assertEquals(1, calls.get());
    board.clear();
    assertEquals(2, calls.get());
    board.clear();
    assertEquals(2, calls.get());
  }
}
