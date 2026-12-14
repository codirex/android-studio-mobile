package org.codirex.asm.domain.lsp;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClangdConfigOptionsTest {

  @Test
  public void indexingAndHeaderInsertionAreOnByDefault() {
    String yaml = new ClangdConfig("/data/p").render();
    assertTrue(yaml.contains("Index:\n  Background: Build\n"));
    assertTrue(yaml.contains("Completion:\n  HeaderInsertion: IWYU\n"));
  }

  @Test
  public void bothCanBeTurnedOff() {
    String yaml =
        new ClangdConfig("/data/p").backgroundIndex(false).headerInsertion(false).render();
    assertTrue(yaml.contains("Index:\n  Background: Skip\n"));
    assertTrue(yaml.contains("Completion:\n  HeaderInsertion: Never\n"));
  }

  @Test
  public void exceptionsAndRttiStayOnUnlessTurnedOff() {
    assertFalse(new ClangdConfig("/data/p").render().contains("-fno-exceptions"));
    String yaml = new ClangdConfig("/data/p").exceptionsAndRtti(false).render();
    assertTrue(yaml.contains("Add: ['-fno-exceptions', '-fno-rtti']"));
    assertTrue(yaml.contains("PathMatch: '/data/p/.*\\.(h|cc|cpp|cxx|hpp|hh|hxx)'"));
  }

  @Test
  public void withADatabaseTheFlagsStillApplyToCppFiles() {
    String yaml =
        new ClangdConfig("/data/p").database("/data/p/db").exceptionsAndRtti(false).render();
    assertTrue(yaml.contains("-fno-rtti"));
    assertFalse(yaml.contains("-std="));
  }

  @Test
  public void c23IsAKnownStandard() {
    assertTrue(new ClangdConfig("/data/p").standards("c23", "c++23").render().contains("-std=c23"));
  }
}
