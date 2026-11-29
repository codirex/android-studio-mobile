package org.codirex.asm.domain.xmlassist;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FrameworkFolderTest {

  @Rule public TemporaryFolder temp = new TemporaryFolder();

  private void write(String name, String text) throws IOException {
    Files.write(new File(temp.getRoot(), name).toPath(), text.getBytes(StandardCharsets.UTF_8));
  }

  @Test
  public void everyPublicFileIsReadAndStagingGroupsToo() throws IOException {
    write("public.xml", "<resources><public type=\"attr\" name=\"theme\" id=\"0x1\"/></resources>");
    write(
        "public-final.xml",
        "<resources><public type=\"color\" name=\"white\" id=\"0x2\"/></resources>");
    write(
        "public-staging.xml",
        "<resources><staging-public-group type=\"string\" first-id=\"0x3\">"
            + "<public name=\"ok\"/></staging-public-group></resources>");
    ResourceIndex index = ResourceIndex.frameworkFolder(temp.getRoot());
    assertTrue(index.names("attr").contains("theme"));
    assertTrue(index.names("color").contains("white"));
    assertTrue(index.names("string").contains("ok"));
  }

  @Test
  public void aTypeThatNoPublicFileListsIsTakenFromTheValuesFiles() throws IOException {
    write("public.xml", "<resources><public type=\"attr\" name=\"theme\" id=\"0x1\"/></resources>");
    write("colors.xml", "<resources><color name=\"background_dark\">#000</color></resources>");
    write("attrs.xml", "<resources><attr name=\"secret\" format=\"color\"/></resources>");
    ResourceIndex index = ResourceIndex.frameworkFolder(temp.getRoot());
    assertEquals(java.util.Arrays.asList("background_dark"), new java.util.ArrayList<>(index.names("color")));
    assertFalse(index.names("attr").contains("secret"));
  }

  @Test
  public void aMissingFolderGivesAnEmptyIndex() {
    assertTrue(ResourceIndex.frameworkFolder(new File(temp.getRoot(), "nope")).isEmpty());
  }
}
