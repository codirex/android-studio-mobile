package org.codirex.asm.data.project;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.codirex.asm.domain.project.ProjectType;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public final class ProjectInferenceTest {

  @Rule public final TemporaryFolder tmp = new TemporaryFolder();

  private File project(String path, String text) throws IOException {
    File root = tmp.getRoot();
    File file = new File(root, path);
    file.getParentFile().mkdirs();
    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
    return root;
  }

  @Test
  public void readsTheNamespaceOfAnApplicationModule() throws IOException {
    File root =
        project(
            "app/build.gradle.kts",
            "plugins { id(\"com.android.application\") }\nandroid { namespace = \"org.demo.app\" }");
    assertEquals("org.demo.app", ProjectInference.packageName(root));
    assertEquals(ProjectType.APPLICATION, ProjectInference.type(root));
  }

  @Test
  public void readsGroovyApplicationId() throws IOException {
    File root = project("app/build.gradle", "apply plugin: 'com.android.library'\napplicationId 'org.demo.lib'");
    assertEquals("org.demo.lib", ProjectInference.packageName(root));
    assertEquals(ProjectType.ANDROID_LIBRARY, ProjectInference.type(root));
  }

  @Test
  public void fallsBackWhenNothingIsFound() throws IOException {
    File root = project("README.md", "hello");
    assertEquals(ProjectInference.FALLBACK_PACKAGE, ProjectInference.packageName(root));
    assertEquals(ProjectType.APPLICATION, ProjectInference.type(root));
  }

  @Test
  public void detectsJavaLibraryAndGradlePlugin() throws IOException {
    assertEquals(ProjectType.JAVA_LIBRARY, ProjectInference.type(project("build.gradle", "plugins { id 'java-library' }")));
  }
}
