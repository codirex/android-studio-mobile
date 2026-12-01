package org.codirex.asm.domain.gradleassist;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public final class GradleAssistTest {

  private static final String CATALOG =
      "[versions]\nagp = \"9.3.1\"\n\n[libraries]\nandroidx-core-ktx = { module = \"androidx.core:core-ktx\", version.ref = \"agp\" }\n"
          + "androidx-appcompat = \"androidx.appcompat:appcompat:1.7.1\"\nmaterial = { group = \"com.google.android.material\", name = \"material\", version = \"1.12.0\" }\n"
          + "\n[plugins]\nandroid-application = { id = \"com.android.application\", version.ref = \"agp\" }\n";

  /** The labels proposed at the caret, which is marked by '|' in the text. */
  private static List<String> labels(String marked, boolean kotlin) {
    int at = marked.indexOf('|');
    String text = marked.substring(0, at) + marked.substring(at + 1);
    List<String> out = new ArrayList<>();
    for (GradleCompleter.Proposal p :
        new GradleCompleter(VersionCatalog.parse(CATALOG), kotlin).complete(text, at)) {
      out.add(p.label());
    }
    return out;
  }

  private static GradleCompleter.Proposal first(String marked, String label) {
    int at = marked.indexOf('|');
    String text = marked.substring(0, at) + marked.substring(at + 1);
    for (GradleCompleter.Proposal p : new GradleCompleter(VersionCatalog.parse(CATALOG), false).complete(text, at)) {
      if (p.label().equals(label)) {
        return p;
      }
    }
    throw new AssertionError(label + " not proposed");
  }

  @Test
  public void blocksAreNamedByTheirWordOrTheirArgument() {
    String text = "android {\n  buildTypes {\n    getByName(\"release\") {\n      x\n    }\n  }\n}\n";
    GradleScan scan = GradleScan.of(text);
    assertEquals(Arrays.asList("android", "buildTypes", "release"), scan.blocksAt(text.indexOf("x")));
    assertTrue(scan.blocksAt(text.length()).isEmpty());
  }

  @Test
  public void bracesInStringsAndCommentsDoNotCount() {
    String text = "android {\n  // }\n  def s = '}' /* { */\n  x\n}\n";
    assertEquals(Arrays.asList("android"), GradleScan.of(text).blocksAt(text.indexOf("x")));
    assertTrue(GradleScan.of(text).flaws.isEmpty());
  }

  @Test
  public void androidBlockProposesItsMembers() {
    List<String> l = labels("android {\n    comp|\n}", false);
    assertTrue(l.contains("compileSdk"));
    assertTrue(l.contains("compileOptions"));
    assertFalse(l.contains("minSdk"));
  }

  @Test
  public void aBlockComesWithBodyAndCaretInside() {
    GradleCompleter.Proposal p = first("android {\n    defaultC|\n}", "defaultConfig");
    assertEquals("defaultConfig {\n        \n    }", p.insertText());
    assertEquals(p.insertText().indexOf("\n        ") + 9, p.caret());
    assertEquals(8, p.replaceLength());
  }

  @Test
  public void aPropertyComesWithEquals() {
    assertEquals("minSdk = ", first("android {\n  defaultConfig {\n    minS|\n  }\n}", "minSdk").insertText());
  }

  @Test
  public void buildTypesNamedBlocksProposeBuildTypeMembers() {
    List<String> l = labels("android {\n  buildTypes {\n    release {\n      mini|\n    }\n  }\n}", false);
    assertEquals(Arrays.asList("minifyEnabled"), l);
    assertEquals(Arrays.asList("isMinifyEnabled"), labels("android {\n  buildTypes {\n    release {\n      mini|\n    }\n  }\n}", true));
  }

  @Test
  public void booleansAndSdkLevelsAreProposedAfterTheName() {
    assertEquals(Arrays.asList("true"), labels("android {\n  buildFeatures {\n    viewBinding = t|\n  }\n}", false));
    assertTrue(labels("android {\n  defaultConfig {\n    minSdk = |\n  }\n}", false).contains("24"));
    assertTrue(labels("android {\n  compileOptions {\n    sourceCompatibility = |\n  }\n}", false).contains("JavaVersion.VERSION_17"));
    assertTrue(labels("android {\n  compileOptions {\n    sourceCompatibility = JavaVersion.|\n  }\n}", false).contains("VERSION_17"));
  }

  @Test
  public void configurationsAndCoordinates() {
    assertTrue(labels("dependencies {\n  impl|\n}", false).contains("implementation"));
    List<String> l = labels("dependencies {\n  implementation \"androidx.core:core|\"\n}", false);
    assertTrue(l.contains("androidx.core:core-ktx"));
    GradleCompleter.Proposal p = first("dependencies {\n  implementation(\"junit|\")\n}", "junit:junit");
    assertEquals("junit:junit:4.13.2", p.insertText());
    assertEquals(5, p.replaceLength());
    assertEquals(
        Arrays.asList("4.13.2"), labels("dependencies {\n  testImplementation 'junit:junit:4|'\n}", false));
  }

  @Test
  public void catalogAliasesAreWalkedSegmentBySegment() {
    assertTrue(labels("dependencies {\n  implementation(libs.|)\n}", false).containsAll(Arrays.asList("androidx", "material", "versions", "plugins")));
    assertEquals(Arrays.asList("core", "appcompat"), labels("dependencies {\n  implementation(libs.androidx.|)\n}", false));
    assertEquals(Arrays.asList("ktx"), labels("dependencies {\n  implementation(libs.androidx.core.|)\n}", false));
    assertEquals(Arrays.asList("application"), labels("plugins {\n  alias(libs.plugins.android.|)\n}", false));
  }

  @Test
  public void afterAConfigurationTheArgumentsAreOffered() {
    List<String> l = labels("dependencies {\n  implementation(|)\n}", false);
    assertTrue(l.containsAll(Arrays.asList("libs", "project", "platform")));
  }

  @Test
  public void pluginIdsInPluginsAndApply() {
    assertTrue(labels("plugins {\n  id(\"com.android.|\")\n}", false).contains("com.android.application"));
    assertTrue(labels("apply plugin: 'org.jetbrains|'", false).contains("org.jetbrains.kotlin.android"));
  }

  @Test
  public void nothingInsideAComment() {
    assertTrue(labels("android {\n  // comp|\n}", false).isEmpty());
  }

  @Test
  public void unknownBlocksProposeNothing() {
    assertTrue(labels("whatever {\n  comp|\n}", false).isEmpty());
  }

  @Test
  public void rootProposesBlocksAndSettingsFunctions() {
    List<String> l = labels("pl|", false);
    assertTrue(l.contains("plugins"));
    assertTrue(labels("inc|", false).contains("include"));
  }

  @Test
  public void catalogParsesAllSectionsAndFormsOfEntry() {
    VersionCatalog c = VersionCatalog.parse(CATALOG);
    assertTrue(c.accessors().contains("versions.agp"));
    assertEquals("androidx.core:core-ktx", c.describe("androidx.core.ktx"));
    assertEquals("androidx.appcompat:appcompat:1.7.1", c.describe("androidx.appcompat"));
    assertEquals("com.google.android.material:material", c.describe("material"));
    assertEquals("com.android.application", c.describe("plugins.android.application"));
  }

  @Test
  public void lintFindsUnbalancedBracketsAndStrings() {
    List<GradleLint.Issue> a = GradleLint.check("android {\n  x = (1\n");
    assertEquals(2, a.size());
    assertEquals("Unclosed '{'", a.get(0).message());
    assertEquals(0, a.get(0).line());
    assertEquals("Unclosed '('", a.get(1).message());
    assertEquals(1, a.get(1).line());
    assertEquals("Unmatched '}'", GradleLint.check("}\n").get(0).message());
    assertEquals("Unterminated string", GradleLint.check("x = 'abc\ny = 1\n").get(0).message());
    assertTrue(GradleLint.check("a {\n  b = [1, (2)]\n}\n").isEmpty());
  }

  @Test
  public void lintFindsRemovedThingsOnlyInCode() {
    String text = "repositories { jcenter() }\ndependencies {\n  compile 'a:b:1'\n  // compile 'c:d:1'\n  implementation 'compile \"x\"'\n}\nandroid { compileSdkVersion 30 }\n";
    List<GradleLint.Issue> issues = GradleLint.check(text);
    assertEquals(3, issues.size());
    assertEquals(GradleLint.Severity.WARNING, issues.get(0).severity());
    assertEquals(2, issues.get(1).line());
    assertEquals(GradleLint.Severity.ERROR, issues.get(1).severity());
    assertEquals("'compileSdkVersion' is deprecated; use 'compileSdk'", issues.get(2).message());
  }

  @Test
  public void aRealisticScriptIsClean() {
    String text =
        "plugins {\n  id 'com.android.application'\n}\n\nandroid {\n  namespace 'a.b'\n  compileSdk 36\n  defaultConfig {\n    applicationId \"a.b\"\n    buildConfigField \"String\", \"X\", \"\\\"y\\\"\"\n  }\n  buildTypes {\n    release {\n      proguardFiles getDefaultProguardFile('proguard-android.txt'), 'proguard-rules.pro'\n    }\n  }\n}\n\ndependencies {\n  implementation \"androidx.core:core:${rootProject.ext.v}\"\n}\n";
    assertTrue(GradleLint.check(text).isEmpty());
  }
}
