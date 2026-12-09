package org.codirex.asm.domain.lsp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ClangdConfigTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  private File database(String path) throws IOException {
    File folder = temp.newFolder(path.split("/"));
    Files.write(new File(folder, "compile_commands.json").toPath(), "[]".getBytes(StandardCharsets.UTF_8));
    return folder;
  }

  @Test
  public void aProjectWithADatabaseLeavesTheStandardsToIt() {
    String yaml = new ClangdConfig("/data/p").database("/data/p/app/.cxx/db").render();
    assertTrue(yaml.contains("CompilationDatabase: '/data/p/app/.cxx/db'"));
    assertTrue(yaml.contains("PathMatch: '/data/p/.*'"));
    assertFalse(yaml.contains("-std="));
  }

  @Test
  public void aProjectWithoutOneGetsTheChosenStandards() {
    String yaml = new ClangdConfig("/data/p").standards("gnu17", "c++20").render();
    assertTrue(yaml.contains("PathMatch: '/data/p/.*\\.c'"));
    assertTrue(yaml.contains("Add: ['-std=gnu17']"));
    assertTrue(yaml.contains("Add: ['-std=c++20']"));
    assertTrue(yaml.contains("(h|cc|cpp|cxx|hpp|hh|hxx)"));
  }

  @Test
  public void anUnknownStandardKeepsTheDefault() {
    String yaml = new ClangdConfig("/p").standards("c17; rm -rf", "").render();
    assertTrue(yaml.contains("'-std=c17'"));
    assertTrue(yaml.contains("'-std=c++17'"));
  }

  @Test
  public void tidyIsSwitchedOffWithTheCheckGlobAndOnWithChecks() {
    assertTrue(new ClangdConfig("/p").tidy(false).render().contains("Remove: ['*']"));
    String on = new ClangdConfig("/p").tidy(true).render();
    assertTrue(on.contains("'bugprone-*'"));
    assertFalse(on.contains("Remove: ['*']"));
  }

  @Test
  public void foldersWithoutADatabaseBecomeIncludeFlags() {
    String yaml = new ClangdConfig("/p").include("/p/app/src/main/cpp").systemInclude("/ndk/usr/include").render();
    assertTrue(yaml.contains("Add: ['-I/p/app/src/main/cpp', '-isystem', '/ndk/usr/include']"));
  }

  @Test
  public void aPathIsEscapedForYamlAndForTheRegularExpression() {
    assertEquals("'it''s'", ClangdConfig.quote("it's"));
    assertEquals("/a/b\\.c\\+\\+", ClangdConfig.regex("/a/b.c++"));
  }

  @Test
  public void findsNothingInAProjectWithoutADatabase() throws IOException {
    temp.newFolder("app", "src", "main", "cpp");
    assertNull(ClangdConfig.findDatabase(temp.getRoot(), "Debug", Arrays.asList("arm64-v8a")));
  }

  @Test
  public void prefersTheBuildTypeThenTheAbi() throws IOException {
    database("app/.cxx/Release/h1/arm64-v8a");
    File wanted = database("app/.cxx/Debug/h2/arm64-v8a");
    database("app/.cxx/Debug/h2/x86_64");
    assertEquals(
        wanted.getPath(),
        ClangdConfig.findDatabase(temp.getRoot(), "Debug", Arrays.asList("arm64-v8a", "x86_64")));
    File x86 = new File(temp.getRoot(), "app/.cxx/Debug/h2/x86_64");
    assertEquals(
        x86.getPath(), ClangdConfig.findDatabase(temp.getRoot(), "Debug", Arrays.asList("x86_64")));
  }

  @Test
  public void aPlainCMakeBuildFolderIsFound() throws IOException {
    File build = database("build");
    assertEquals(build.getPath(), ClangdConfig.findDatabase(temp.getRoot(), "Debug", null));
  }

  @Test
  public void sourcesAreNotSearched() throws IOException {
    database("app/src/main/cpp");
    assertNull(ClangdConfig.findDatabase(temp.getRoot(), "Debug", null));
  }

  @Test
  public void collectsTheNativeSourceFolders() throws IOException {
    temp.newFolder("app", "src", "main", "cpp", "util");
    temp.newFolder("jni");
    List<String> found = ClangdConfig.sourceFolders(temp.getRoot());
    assertTrue(found.contains(new File(temp.getRoot(), "app/src/main/cpp").getPath()));
    assertTrue(found.contains(new File(temp.getRoot(), "app/src/main/cpp/util").getPath()));
    assertTrue(found.contains(new File(temp.getRoot(), "jni").getPath()));
  }

  @Test
  public void takesTheHeadersOfTheNewestNdk() throws IOException {
    temp.newFolder("ndk", "25.2.9519653", "toolchains", "llvm", "prebuilt", "linux-x86_64", "sysroot", "usr", "include");
    File newest =
        temp.newFolder("ndk", "26.1.10909125", "toolchains", "llvm", "prebuilt", "linux-x86_64", "sysroot", "usr", "include");
    assertEquals(newest.getPath(), ClangdConfig.ndkHeaders(temp.getRoot()));
    assertNull(ClangdConfig.ndkHeaders(new File(temp.getRoot(), "none")));
  }

  @Test
  public void versionsAreComparedByNumber() {
    assertTrue(ClangdConfig.compareVersions("26.1.1", "25.2.9") > 0);
    assertTrue(ClangdConfig.compareVersions("9.0", "10.0") < 0);
    assertEquals(0, ClangdConfig.compareVersions("1.0", "1"));
  }
}
