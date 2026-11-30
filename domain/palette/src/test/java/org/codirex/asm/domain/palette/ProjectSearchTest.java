package org.codirex.asm.domain.palette;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.regex.PatternSyntaxException;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ProjectSearchTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  private File write(String path, String text) throws IOException {
    File file = new File(temp.getRoot(), path);
    file.getParentFile().mkdirs();
    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    return file;
  }

  private List<ProjectSearch.Hit> find(String query, boolean matchCase, boolean regex) {
    return ProjectSearch.search(temp.getRoot(), query, matchCase, regex, 100, () -> false);
  }

  @Test
  public void findsLinesWithTheirPosition() throws IOException {
    write("src/A.java", "class A {\n    int count = 0;\n}\n");
    List<ProjectSearch.Hit> hits = find("count", false, false);
    assertEquals(1, hits.size());
    ProjectSearch.Hit hit = hits.get(0);
    assertEquals("src/A.java", hit.path());
    assertEquals(2, hit.line());
    assertEquals(9, hit.column());
    assertEquals("int count = 0;", hit.text());
    assertEquals("count", hit.text().substring(hit.matchStart(), hit.matchEnd()));
  }

  @Test
  public void caseIsIgnoredUnlessAsked() throws IOException {
    write("a.txt", "Hello\nhello\n");
    assertEquals(2, find("HELLO", false, false).size());
    assertEquals(1, find("Hello", true, false).size());
  }

  @Test
  public void plainTextIsNotAnExpression() throws IOException {
    write("a.txt", "a.b\naxb\n");
    assertEquals(1, find("a.b", false, false).size());
    assertEquals(2, find("a.b", false, true).size());
  }

  @Test(expected = PatternSyntaxException.class)
  public void badExpressionsAreReported() throws IOException {
    write("a.txt", "x");
    find("(", false, true);
  }

  @Test
  public void binaryFilesAndBuildOutputAreSkipped() throws IOException {
    Files.write(new File(temp.getRoot(), "bin.dat").toPath(), new byte[] {'n', 'e', 'e', 'd', 'l', 'e', 0, 1});
    write("build.gradle", "");
    write("build/out.txt", "needle");
    write(".git/config", "needle");
    write("real.txt", "needle");
    List<ProjectSearch.Hit> hits = find("needle", false, false);
    assertEquals(1, hits.size());
    assertEquals("real.txt", hits.get(0).path());
  }

  @Test
  public void stopsAtTheLimitAndWhenCancelled() throws IOException {
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < 50; i++) {
      text.append("x\n");
    }
    write("a.txt", text.toString());
    assertEquals(10, ProjectSearch.search(temp.getRoot(), "x", false, false, 10, () -> false).size());
    assertTrue(ProjectSearch.search(temp.getRoot(), "x", false, false, 10, () -> true).isEmpty());
  }

  @Test
  public void longLinesAreCutAroundTheMatch() throws IOException {
    StringBuilder text = new StringBuilder();
    for (int i = 0; i < 300; i++) {
      text.append('a');
    }
    text.append("needle");
    write("a.txt", text.toString());
    ProjectSearch.Hit hit = find("needle", false, false).get(0);
    assertTrue(hit.text().startsWith("…"));
    assertEquals("needle", hit.text().substring(hit.matchStart(), hit.matchEnd()));
    assertEquals(301, hit.column());
  }

  @Test
  public void emptyQueryFindsNothing() throws IOException {
    write("a.txt", "x");
    assertTrue(find("", false, false).isEmpty());
  }
}
