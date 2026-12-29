package org.codirex.asm.data.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import org.codirex.asm.domain.editor.AddedLanguage;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PluginLanguagesTest {

  @Rule public final TemporaryFolder temporary = new TemporaryFolder();

  private static void write(File file, String text) throws IOException {
    file.getParentFile().mkdirs();
    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
  }

  private List<AddedLanguage> install(String scope) throws IOException {
    File root = temporary.newFolder();
    File plugin = new File(root, "com.example.l");
    write(
        new File(plugin, "plugin.json"),
        "{\"id\":\"com.example.l\",\"name\":\"L\",\"version\":\"1.0.0\","
            + "\"permissions\":[\"languages\"],\"provides\":{\"grammars\":[\"l/a.json\"]}}");
    write(new File(plugin, "state.properties"), "permissions=languages\n");
    write(
        new File(plugin, "l/a.json"),
        "{\"scope\":\"" + scope + "\",\"extensions\":[\"hello\"],\"grammar\":\"l/g.json\"}");
    write(new File(plugin, "l/g.json"), "{\"scopeName\":\"" + scope + "\",\"patterns\":[]}");
    return new PluginLanguages(new PluginStore(root)).languages();
  }

  @Test
  public void offersTheLanguageForItsExtensionOnly() throws IOException {
    List<AddedLanguage> languages = install("source.hello");

    assertEquals(1, languages.size());
    assertNotNull(AddedLanguage.forPath(languages, "a/b.HELLO"));
    assertNull(AddedLanguage.forPath(languages, "a/b.java"));
    assertNull(AddedLanguage.forPath(languages, ".hello"));
  }

  @Test
  public void refusesABuiltInScope() throws IOException {
    assertTrue(install("source.java").isEmpty());
  }
}
