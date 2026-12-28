package org.codirex.asm.data.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import org.codirex.asm.domain.project.ProjectType;
import org.codirex.asm.domain.template.Template;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PluginTemplatesTest {

  @Rule public final TemporaryFolder temporary = new TemporaryFolder();

  private static final ProjectType TYPE = ProjectType.values()[0];

  private static void write(File file, String text) throws IOException {
    file.getParentFile().mkdirs();
    Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
  }

  private File install(String permissions, String state) throws IOException {
    File root = temporary.newFolder();
    File plugin = new File(root, "com.example.t");
    write(
        new File(plugin, "plugin.json"),
        "{\"id\":\"com.example.t\",\"name\":\"T\",\"version\":\"1.0.0\","
            + "\"permissions\":[\"templates\"],\"provides\":{\"templates\":[\"templates/one/\"]}}");
    write(new File(plugin, "state.properties"), "permissions=" + permissions + "\n" + state);
    write(
        new File(plugin, "templates/one/template.json"),
        "{\"name\":\"One\",\"type\":\"" + TYPE.id() + "\"}");
    write(new File(plugin, "templates/one/files/docs/a.txt"), "hello");
    return root;
  }

  @Test
  public void offersTheTemplateOfAnApprovedPlugin() throws IOException {
    PluginTemplates templates = new PluginTemplates(new PluginStore(install("templates", "")));

    Template template = templates.templatesFor(TYPE).get(0);

    assertEquals("One", template.name());
    assertEquals("docs/a.txt", template.files().get(0).path());
    assertEquals("hello", template.files().get(0).content());
    assertTrue(template.id().startsWith("plugin."));
  }

  @Test
  public void hidesItWithoutThePermission() throws IOException {
    PluginTemplates templates = new PluginTemplates(new PluginStore(install("", "")));

    assertTrue(templates.templatesFor(TYPE).isEmpty());
  }

  @Test
  public void hidesItWhenThePluginIsOff() throws IOException {
    File root = install("templates", "enabled=false\n");

    assertTrue(new PluginTemplates(new PluginStore(root)).templatesFor(TYPE).isEmpty());
  }

  @Test
  public void leavesOutADamagedTemplate() throws IOException {
    File root = install("templates", "");
    write(new File(root, "com.example.t/templates/one/template.json"), "not json");

    assertTrue(new PluginTemplates(new PluginStore(root)).templatesFor(TYPE).isEmpty());
  }
}
