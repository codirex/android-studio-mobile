package org.codirex.asm.data.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.codirex.asm.domain.editor.EditorTheme;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PluginThemesTest {

  @Rule public final TemporaryFolder temporary = new TemporaryFolder();

  private static void write(File file, String text) throws IOException {
    file.getParentFile().mkdirs();
    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
  }

  private PluginThemes install(String permissions, String state, String theme) throws IOException {
    File root = temporary.newFolder();
    File plugin = new File(root, "com.example.t");
    write(
        new File(plugin, "plugin.json"),
        "{\"id\":\"com.example.t\",\"name\":\"T\",\"version\":\"1.0.0\","
            + "\"permissions\":[\"themes\"],\"provides\":{\"themes\":[\"themes/a.json\"]}}");
    write(new File(plugin, "state.properties"), "permissions=" + permissions + "\n" + state);
    write(new File(plugin, "themes/a.json"), theme);
    return new PluginThemes(new PluginStore(root));
  }

  private static final String DARK =
      "{\"name\":\"Night\",\"settings\":[{\"settings\":{\"background\":\"#282A36\"}}]}";

  @Test
  public void offersTheThemeOfAnApprovedPlugin() throws IOException {
    EditorTheme theme = install("themes", "", DARK).themes().get(0);

    assertEquals("com.example.t/themes/a.json", theme.id());
    assertEquals("Night", theme.name());
    assertTrue(theme.dark());
    assertEquals(DARK, theme.json());
  }

  @Test
  public void readsALightThemeFromItsType() throws IOException {
    String light = "{\"type\":\"light\",\"tokenColors\":[]}";

    EditorTheme theme = install("themes", "", light).themes().get(0);

    assertFalse(theme.dark());
    assertEquals("a.json", theme.name());
  }

  @Test
  public void hidesItWithoutThePermissionOrWhenOff() throws IOException {
    assertTrue(install("", "", DARK).themes().isEmpty());
    assertTrue(install("themes", "enabled=false\n", DARK).themes().isEmpty());
  }

  @Test
  public void leavesOutDamagedAndTooLargeThemes() throws IOException {
    assertTrue(install("themes", "", "not json").themes().isEmpty());
    assertTrue(install("themes", "", "{\"name\":\"x\"}").themes().isEmpty());
    String big = DARK + new String(new char[PluginThemes.MAX_BYTES]).replace('\0', ' ');
    assertTrue(install("themes", "", big).themes().isEmpty());
  }
}
