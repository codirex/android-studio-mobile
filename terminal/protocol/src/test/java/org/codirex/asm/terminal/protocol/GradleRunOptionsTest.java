package org.codirex.asm.terminal.protocol;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import org.junit.Test;

public class GradleRunOptionsTest {

  @Test
  public void defaultsBuildTheExpectedOptions() {
    String[] options = GradleRunOptions.of(true, true, false, true, true, 1024, 21, "");
    assertArrayEquals(
        new String[] {
          "--daemon",
          "--parallel",
          "--build-cache",
          "-Dorg.gradle.jvmargs=-Xmx1024m",
          "asm.jdk=21"
        },
        options);
  }

  @Test
  public void toolchainsAreAnInstructionNotAGradleArgument() {
    String[] options = GradleRunOptions.of(true, true, false, true, true, 1024, 21, "", true);
    assertTrue(Arrays.asList(options).contains(GradleRunOptions.TOOLCHAINS_ON));
    assertTrue(GradleRunOptions.toolchainsOn(options));
    assertFalse(GradleRunOptions.gradleArguments(options).contains(GradleRunOptions.TOOLCHAINS_ON));
    assertFalse(
        GradleRunOptions.toolchainsOn(
            GradleRunOptions.of(true, true, false, true, true, 1024, 21, "")));
  }

  @Test
  public void everyOptionTheUiBuildsIsAllowed() {
    String[] options =
        GradleRunOptions.of(
            false, false, true, false, false, 2048, 17, "-Dfile.encoding=UTF-8 -XX:+UseG1GC");
    for (String option : options) {
      assertTrue(option, GradleRunOptions.isAllowed(option));
    }
    assertTrue(Arrays.asList(options).contains("--offline"));
    assertTrue(Arrays.asList(options).contains("--no-daemon"));
    assertTrue(GradleRunOptions.wrapperOff(options));
    assertEquals(17, GradleRunOptions.jdkOf(options));
  }

  @Test
  public void heapIsClamped() {
    String low = GradleRunOptions.of(true, true, false, true, true, 1, 21, "")[3];
    String high = GradleRunOptions.of(true, true, false, true, true, 999999, 21, "")[3];
    assertEquals("-Dorg.gradle.jvmargs=-Xmx256m", low);
    assertEquals("-Dorg.gradle.jvmargs=-Xmx8192m", high);
  }

  @Test
  public void unsafeJvmArgumentsAreDropped() {
    assertEquals("-Xms64m", GradleRunOptions.safeJvmArguments("-Xms64m ;rm $(id) `x` -Dbad=$(id)"));
    assertEquals("", GradleRunOptions.safeJvmArguments("echo hi && ls"));
    assertEquals("", GradleRunOptions.safeJvmArguments(null));
    assertEquals("-Da=b", GradleRunOptions.safeJvmArguments("  -Da=b  \"-Dq=1\" "));
  }

  @Test
  public void unknownOptionsAreRefused() {
    assertFalse(GradleRunOptions.isAllowed("--init-script=/x"));
    assertFalse(GradleRunOptions.isAllowed("-Dorg.gradle.jvmargs=-Xmx1g;id"));
    assertFalse(GradleRunOptions.isAllowed("-Dorg.gradle.jvmargs="));
    assertFalse(GradleRunOptions.isAllowed("asm.jdk=abc"));
    assertFalse(GradleRunOptions.isAllowed("asm.jdk=0"));
    assertFalse(GradleRunOptions.isAllowed("asm.wrapper=on"));
    assertFalse(GradleRunOptions.isAllowed(null));
  }

  @Test
  public void gradleArgumentsLeaveOutTheInstructions() {
    String[] options = GradleRunOptions.of(true, false, false, true, false, 512, 21, "");
    assertEquals(
        Arrays.asList(
            "--daemon", "--no-parallel", "--build-cache", "-Dorg.gradle.jvmargs=-Xmx512m"),
        GradleRunOptions.gradleArguments(options));
  }

  @Test(expected = IllegalArgumentException.class)
  public void gradleArgumentsRefuseAnUnknownOption() {
    GradleRunOptions.gradleArguments(new String[] {"--daemon", "--evil"});
  }
}
