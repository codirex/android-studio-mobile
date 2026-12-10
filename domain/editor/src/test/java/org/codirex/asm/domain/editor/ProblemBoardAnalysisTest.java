package org.codirex.asm.domain.editor;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class ProblemBoardAnalysisTest {

  private static Problem problem(String source, String path, int line) {
    return new Problem(Problem.Severity.WARNING, source, path, line, 1, "m");
  }

  @Test
  public void anAnalysisIsKeptBesideTheFilesOfTheServers() {
    ProblemBoard board = new ProblemBoard();
    board.setFile("a.cpp", Arrays.asList(problem("C/C++", "a.cpp", 1)));
    board.setAnalysis(Arrays.asList(problem("clang-tidy", "a.cpp", 2)));
    assertEquals(2, board.snapshot().size());
    board.setFile("a.cpp", Collections.<Problem>emptyList());
    assertEquals(1, board.snapshot().size());
    board.setAnalysis(Collections.<Problem>emptyList());
    assertEquals(0, board.snapshot().size());
  }

  @Test
  public void clearForgetsTheAnalysisAndTellsTheListener() {
    ProblemBoard board = new ProblemBoard();
    final AtomicInteger calls = new AtomicInteger();
    board.setListener(
        new Runnable() {
          @Override
          public void run() {
            calls.incrementAndGet();
          }
        });
    board.setAnalysis(Arrays.asList(problem("clang-tidy", "a.c", 1)));
    board.clear();
    assertEquals(0, board.snapshot().size());
    assertEquals(2, calls.get());
  }

  @Test
  public void theSameAnalysisAgainDoesNotNotify() {
    ProblemBoard board = new ProblemBoard();
    final AtomicInteger calls = new AtomicInteger();
    board.setListener(
        new Runnable() {
          @Override
          public void run() {
            calls.incrementAndGet();
          }
        });
    board.setAnalysis(Arrays.asList(problem("clang-tidy", "a.c", 1)));
    board.setAnalysis(Arrays.asList(problem("clang-tidy", "a.c", 1)));
    assertEquals(1, calls.get());
  }
}
