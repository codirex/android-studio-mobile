package org.codirex.asm.domain.setup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class SetupPlanTest {

  @Test
  public void recommendedOptionsInstallJdk21AndEverythingElse() {
    SetupPlan plan = SetupPlan.of(SetupOptions.recommended());
    assertEquals(8, plan.steps().size());
    String script = plan.script();
    assertTrue(script.contains("pkg install -y openjdk-21"));
    assertFalse(script.contains("openjdk-17"));
    assertTrue(script.contains("gradle-9.3.1-bin.zip"));
    assertTrue(script.contains("platforms;android-37"));
    assertTrue(script.endsWith("echo '@@ASM|all|done'\n"));
  }

  @Test
  public void switchedOffGroupsLeaveTheirStepsOut() {
    SetupOptions options =
        SetupOptions.recommended().withNative(false).withLanguageServers(false).withFormatters(false);
    assertEquals(5, SetupPlan.of(options).steps().size());
  }

  @Test
  public void everyStepHasItsMarkers() {
    SetupPlan plan = SetupPlan.of(SetupOptions.recommended().withJdk(17));
    String script = plan.script();
    for (int i = 0; i < plan.steps().size(); i++) {
      assertTrue(script.contains("@@ASM|" + i + "|start"));
      assertTrue(script.contains("@@ASM|" + i + "|fail"));
    }
    assertTrue(plan.megabytes() > 0);
  }

  @Test(expected = IllegalArgumentException.class)
  public void aVersionCannotCarryShell() {
    SetupOptions.recommended().withGradle("9.3; rm -rf ~");
  }

  @Test(expected = IllegalArgumentException.class)
  public void onlyJdk17And21Exist() {
    SetupOptions.recommended().withJdk(11);
  }
}
