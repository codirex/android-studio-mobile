package org.codirex.asm.domain.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ClangTidyTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  @Test
  public void onlyTranslationUnitsAreChecked() {
    assertTrue(ClangTidy.isSource("a.c"));
    assertTrue(ClangTidy.isSource("a/B.CPP"));
    assertTrue(ClangTidy.isSource("x.cc"));
    assertFalse(ClangTidy.isSource("a.h"));
    assertFalse(ClangTidy.isSource("a.hpp"));
    assertFalse(ClangTidy.isSource("a.java"));
  }

  @Test
  public void findsTheSourcesAndSkipsBuildFolders() throws IOException {
    temp.newFolder("app", "src", "main", "cpp");
    temp.newFolder("app", ".cxx", "Debug");
    temp.newFolder("build");
    temp.newFile("app/src/main/cpp/native.cpp");
    temp.newFile("app/src/main/cpp/native.h");
    temp.newFile("app/.cxx/Debug/generated.cpp");
    temp.newFile("build/other.c");
    temp.newFile("main.c");
    assertEquals(Arrays.asList("app/src/main/cpp/native.cpp", "main.c"), ClangTidy.sources(temp.getRoot()));
  }

  @Test
  public void aDatabaseRunPointsAtItAndKeepsTheFilesTogetherInBatches() {
    List<String> files = new ArrayList<>();
    for (int i = 0; i < ClangTidy.BATCH + 1; i++) {
      files.add("f" + i + ".cpp");
    }
    List<List<String>> runs =
        ClangTidy.runs("/p", files, "/p/build", "c17", "c++17", Collections.<String>emptyList(), false);
    assertEquals(2, runs.size());
    List<String> first = runs.get(0);
    assertEquals("clang-tidy", first.get(0));
    assertTrue(first.contains("--quiet"));
    assertTrue(first.contains("--header-filter=^/p/"));
    assertTrue(first.contains("-p"));
    assertEquals("/p/build", first.get(first.indexOf("-p") + 1));
    assertTrue(first.contains("f0.cpp"));
    assertFalse(first.contains("--"));
    assertTrue(runs.get(1).contains("f" + ClangTidy.BATCH + ".cpp"));
  }

  @Test
  public void withoutADatabaseCAndCppGetTheirOwnStandard() {
    List<List<String>> runs =
        ClangTidy.runs(
            "/p", Arrays.asList("a.c", "b.cpp"), null, "c11", "c++20", Arrays.asList("/p/inc"), false);
    assertEquals(2, runs.size());
    assertTrue(runs.get(0).contains("a.c"));
    assertEquals(Arrays.asList("--", "-std=c11", "-I/p/inc"), runs.get(0).subList(runs.get(0).indexOf("--"), runs.get(0).size()));
    assertTrue(runs.get(1).contains("b.cpp"));
    assertTrue(runs.get(1).contains("-std=c++20"));
  }

  @Test
  public void aProjectClangTidyFileDecidesTheChecks() {
    List<String> withFile =
        ClangTidy.runs("/p", Arrays.asList("a.cpp"), "/p/b", "c17", "c++17", Collections.<String>emptyList(), true).get(0);
    List<String> without =
        ClangTidy.runs("/p", Arrays.asList("a.cpp"), "/p/b", "c17", "c++17", Collections.<String>emptyList(), false).get(0);
    for (String argument : withFile) {
      assertFalse(argument.startsWith("--checks="));
    }
    boolean has = false;
    for (String argument : without) {
      has |= argument.startsWith("--checks=");
    }
    assertTrue(has);
  }

  @Test
  public void noFilesNeedNoRun() {
    assertTrue(ClangTidy.runs("/p", Collections.<String>emptyList(), null, "c17", "c++17", Collections.<String>emptyList(), false).isEmpty());
  }

  @Test
  public void readsWarningsAndErrorsOfTheProjectOnly() {
    String output =
        "/p/app/native.cpp:12:5: warning: narrowing conversion [bugprone-narrowing-conversions]\n"
            + "    int x = 1.5;\n"
            + "        ^\n"
            + "/p/app/native.cpp:12:5: note: because of this\n"
            + "/ndk/usr/include/jni.h:5:1: warning: elsewhere [misc-x]\n"
            + "/p/main.c:3:10: error: 'missing.h' file not found [clang-diagnostic-error]\n"
            + "@@ASM|exit|1\n";
    List<Problem> problems = ClangTidy.parse(output, "/p");
    assertEquals(2, problems.size());
    Problem warning = problems.get(0);
    assertEquals(Problem.Severity.WARNING, warning.severity());
    assertEquals("clang-tidy", warning.source());
    assertEquals("app/native.cpp", warning.path());
    assertEquals(12, warning.line());
    assertEquals(5, warning.column());
    assertEquals("narrowing conversion [bugprone-narrowing-conversions]", warning.message());
    assertEquals(Problem.Severity.ERROR, problems.get(1).severity());
    assertEquals("main.c", problems.get(1).path());
  }

  @Test
  public void aProblemOfAHeaderFoundThroughSeveralFilesShowsOnce() {
    String line = "/p/inc/a.h:1:1: warning: same [x]\n";
    assertEquals(1, ClangTidy.parse(line + line, "/p").size());
  }

  @Test
  public void nothingGivesNoProblems() {
    assertTrue(ClangTidy.parse(null, "/p").isEmpty());
    assertTrue(ClangTidy.parse("", "/p").isEmpty());
  }
}
