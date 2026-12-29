#!/usr/bin/env python3
"""One-off: language servers from plugins (T-015, ADR-0050)."""
from pathlib import Path


def sub(path, old, new, count=1):
    text = Path(path).read_text()
    assert text.count(old) == count, (path, old, text.count(old))
    Path(path).write_text(text.replace(old, new))


def new(path, text):
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    Path(path).write_text(text)


DP = 'domain/plugin/src/main/java/org/codirex/asm/domain/plugin/'
DE = 'domain/editor/src/main/java/org/codirex/asm/domain/editor/'
TS = 'terminal/service/src/main/java/org/codirex/asm/terminal/service/'
FE = 'feature/editor/src/main/java/org/codirex/asm/feature/editor/'

# --- manifest -------------------------------------------------------------
sub(DP + 'PluginPermission.java', '  LANGUAGES("languages", false),\n',
    '  LANGUAGES("languages", false),\n  LANGUAGE_SERVERS("language-servers", true),\n')

new(DP + 'PluginLanguageServer.java', r'''package org.codirex.asm.domain.plugin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A language server a plugin names (ADR-0050): a program of the userland and its fixed arguments.
 * The terminal service checks the same rules again before it starts anything.
 */
public final class PluginLanguageServer {

  private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9_-]{0,31}");
  private static final Pattern PROGRAM = Pattern.compile("[a-z0-9][a-z0-9._+-]{0,63}");
  private static final Pattern REFUSED =
      Pattern.compile(
          "(sh|bash|dash|zsh|fish|ash|ksh|mksh|csh|tcsh|env|busybox|toybox|xargs|find|nohup|timeout"
              + "|su|sudo|ssh|curl|wget|node|nodejs|deno|bun|java|jshell|awk|gawk|mawk|sed"
              + "|(python|pypy|perl|ruby|lua|luajit|php)[0-9.]*)");

  private final String id;
  private final String scope;
  private final String program;
  private final List<String> arguments;

  private PluginLanguageServer(String id, String scope, String program, List<String> arguments) {
    this.id = id;
    this.scope = scope;
    this.program = program;
    this.arguments = Collections.unmodifiableList(arguments);
  }

  static PluginLanguageServer parse(Map<?, ?> map) throws PluginException {
    Object id = map.get("id");
    Object scope = map.get("scope");
    Object program = map.get("program");
    Object args = map.get("args");
    if (!(id instanceof String) || !ID.matcher((String) id).matches()) {
      throw new PluginException("a language server needs a short lower case id");
    }
    if (!(scope instanceof String) || ((String) scope).isEmpty()) {
      throw new PluginException("a language server needs the scope of its language");
    }
    if (!(program instanceof String)
        || !PROGRAM.matcher((String) program).matches()
        || REFUSED.matcher((String) program).matches()) {
      throw new PluginException("not an allowed language server program: " + program);
    }
    List<String> arguments = new ArrayList<>();
    if (args != null) {
      if (!(args instanceof List) || ((List<?>) args).size() > 16) {
        throw new PluginException("args must be a list of at most 16 texts");
      }
      for (Object argument : (List<?>) args) {
        if (!(argument instanceof String) || !isPlain((String) argument)) {
          throw new PluginException("an argument is not a short plain text");
        }
        arguments.add((String) argument);
      }
    }
    return new PluginLanguageServer((String) id, (String) scope, (String) program, arguments);
  }

  private static boolean isPlain(String text) {
    if (text.length() > 200) {
      return false;
    }
    for (int i = 0; i < text.length(); i++) {
      if (Character.isISOControl(text.charAt(i))) {
        return false;
      }
    }
    return true;
  }

  public String id() {
    return id;
  }

  public String scope() {
    return scope;
  }

  /** The program and its arguments as the person is shown them. */
  public String commandLine() {
    StringBuilder line = new StringBuilder(program);
    for (String argument : arguments) {
      line.append(' ').append(argument);
    }
    return line.toString();
  }
}
''')

M = DP + 'PluginManifest.java'
sub(M, '  private final List<PluginSetting> settings;\n',
    '  private final List<PluginSetting> settings;\n  private final List<PluginLanguageServer> languageServers;\n')
sub(M, '      List<PluginSetting> settings) {\n', '      List<PluginSetting> settings,\n      List<PluginLanguageServer> languageServers) {\n')
sub(M, '    this.settings = Collections.unmodifiableList(settings);\n',
    '    this.settings = Collections.unmodifiableList(settings);\n    this.languageServers = Collections.unmodifiableList(languageServers);\n')
sub(M, '    Object provides = map.get("provides");\n',
    '    List<PluginLanguageServer> languageServers = new ArrayList<>();\n    Object provides = map.get("provides");\n')
sub(M, '      templates.addAll(paths(p, "templates"));\n',
    '''      templates.addAll(paths(p, "templates"));
      Object servers = p.get("languageServers");
      if (servers != null) {
        if (!(servers instanceof List) || ((List<?>) servers).size() > 8) {
          throw new PluginException("languageServers must be a list of at most 8 entries");
        }
        Set<String> ids = new java.util.HashSet<>();
        for (Object item : (List<?>) servers) {
          if (!(item instanceof Map)) {
            throw new PluginException("each language server must be an object");
          }
          PluginLanguageServer server = PluginLanguageServer.parse((Map<?, ?>) item);
          if (!ids.add(server.id())) {
            throw new PluginException("two language servers share the id " + server.id());
          }
          languageServers.add(server);
        }
      }
''')
sub(M, '    List<PluginSetting> settings = new ArrayList<>();\n',
    '''    if (!languageServers.isEmpty() && !permissions.contains(PluginPermission.LANGUAGE_SERVERS)) {
      throw new PluginException("languageServers need the 'language-servers' permission");
    }
    List<PluginSetting> settings = new ArrayList<>();
''')
sub(M, '        settings);\n  }\n', '        settings,\n        languageServers);\n  }\n')
sub(M, '  /** The lines of the plugin\'s settings page, or none. */\n',
    '''  public List<PluginLanguageServer> languageServers() {
    return languageServers;
  }

  /** The lines of the plugin's settings page, or none. */
''')

new('domain/plugin/src/test/java/org/codirex/asm/domain/plugin/PluginLanguageServerTest.java', r'''package org.codirex.asm.domain.plugin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class PluginLanguageServerTest {

  private static PluginManifest manifest(String permission, String program) throws PluginException {
    return PluginManifest.parse(
        "{\"id\":\"com.example.l\",\"name\":\"L\",\"version\":\"1.0.0\",\"permissions\":[\""
            + permission
            + "\"],\"provides\":{\"languageServers\":[{\"id\":\"hello\",\"scope\":\"source.hello\","
            + "\"program\":\""
            + program
            + "\",\"args\":[\"--stdio\"]}]}}");
  }

  @Test
  public void readsTheCommandLine() throws PluginException {
    assertEquals(
        "hello-ls --stdio",
        manifest("language-servers", "hello-ls").languageServers().get(0).commandLine());
  }

  @Test
  public void needsItsOwnPermission() {
    assertThrows(PluginException.class, () -> manifest("languages", "hello-ls"));
  }

  @Test
  public void refusesShellsInterpretersAndPaths() {
    for (String program : new String[] {"sh", "bash", "python3.13", "node", "../x", "/bin/ls"}) {
      assertThrows(PluginException.class, () -> manifest("language-servers", program));
    }
  }
}
''')

# --- the added language knows its server ---------------------------------
A = DE + 'AddedLanguage.java'
sub(A, '  private final String grammar;\n', '  private final String grammar;\n  private final String server;\n')
sub(A, '  public AddedLanguage(String id, String scope, List<String> extensions, String grammar) {\n',
    '''  public AddedLanguage(String id, String scope, List<String> extensions, String grammar) {
    this(id, scope, extensions, grammar, null);
  }

  public AddedLanguage(
      String id, String scope, List<String> extensions, String grammar, String server) {
''')
sub(A, '    this.grammar = grammar;\n  }\n', '    this.grammar = grammar;\n    this.server = server;\n  }\n')
sub(A, '  /** The grammar in JSON. */\n',
    '''  /** The key of the language server ({@code plugin:<plugin id>/<server id>}), or null. */
  public String server() {
    return server;
  }

  /** The grammar in JSON. */
''')

L = 'data/plugin/src/main/java/org/codirex/asm/data/plugin/PluginLanguages.java'
sub(L, 'import org.codirex.asm.domain.lsp.JsonException;\n',
    'import org.codirex.asm.domain.lsp.JsonException;\nimport org.codirex.asm.domain.plugin.PluginLanguageServer;\n')
sub(L, '          plugin.manifest().id() + "/" + path, (String) scope, names, grammar);\n',
    '''          plugin.manifest().id() + "/" + path,
          (String) scope,
          names,
          grammar,
          serverOf(plugin, (String) scope));
''')
sub(L, '  private static Map<?, ?> object(',
    '''  private static String serverOf(InstalledPlugin plugin, String scope) {
    if (plugin.allows(PluginPermission.LANGUAGE_SERVERS)) {
      for (PluginLanguageServer server : plugin.manifest().languageServers()) {
        if (server.scope().equals(scope)) {
          return "plugin:" + plugin.manifest().id() + "/" + server.id();
        }
      }
    }
    return null;
  }

  private static Map<?, ?> object(''')

# --- terminal process: reads and checks the manifest itself --------------
new(TS + 'PluginServerRules.java', r'''package org.codirex.asm.terminal.service;

import java.util.List;
import java.util.regex.Pattern;

/** What the terminal service accepts from a plugin's manifest (ADR-0050). Pure Java. */
final class PluginServerRules {

  private static final Pattern KEY =
      Pattern.compile("plugin:([a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+)/([a-z0-9][a-z0-9_-]{0,31})");
  private static final Pattern PROGRAM = Pattern.compile("[a-z0-9][a-z0-9._+-]{0,63}");
  private static final Pattern REFUSED =
      Pattern.compile(
          "(sh|bash|dash|zsh|fish|ash|ksh|mksh|csh|tcsh|env|busybox|toybox|coreutils|xargs|find"
              + "|nohup|timeout|su|sudo|ssh|curl|wget|node|nodejs|deno|bun|java|jshell|awk|gawk"
              + "|mawk|sed|(python|pypy|perl|ruby|lua|luajit|php)[0-9.]*)");

  private PluginServerRules() {}

  /** The plugin id and server id of a key, or null if it is not one. */
  static String[] ids(String key) {
    java.util.regex.Matcher matcher = key == null ? null : KEY.matcher(key);
    return matcher != null && matcher.matches()
        ? new String[] {matcher.group(1), matcher.group(3)}
        : null;
  }

  static boolean isAllowedProgram(String name) {
    return name != null && PROGRAM.matcher(name).matches() && !REFUSED.matcher(name).matches();
  }

  static boolean areAllowedArguments(List<String> arguments) {
    if (arguments.size() > 16) {
      return false;
    }
    for (String argument : arguments) {
      if (argument.length() > 200 || argument.chars().anyMatch(Character::isISOControl)) {
        return false;
      }
    }
    return true;
  }
}
''')

new(TS + 'PluginServers.java', r'''package org.codirex.asm.terminal.service;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** The command of a plugin's language server, read from the installed plugin (ADR-0050). */
final class PluginServers {

  private PluginServers() {}

  /** The program in {@code prefix/bin} and its arguments. */
  static List<String> command(File filesDirectory, File prefix, String key) throws IOException {
    String[] ids = PluginServerRules.ids(key);
    if (ids == null) {
      throw new IOException("bad plugin server key");
    }
    File folder = new File(filesDirectory, "plugins/" + ids[0]);
    Properties state = new Properties();
    try (InputStream in = new FileInputStream(new File(folder, "state.properties"))) {
      state.load(in);
    }
    if (!"true".equals(state.getProperty("enabled"))
        || !Arrays.asList(state.getProperty("permissions", "").split(","))
            .contains("language-servers")) {
      throw new IOException("the plugin may not start a language server");
    }
    try {
      JSONArray servers =
          new JSONObject(read(new File(folder, "plugin.json")))
              .getJSONObject("provides")
              .getJSONArray("languageServers");
      for (int i = 0; i < servers.length(); i++) {
        JSONObject server = servers.getJSONObject(i);
        if (ids[1].equals(server.getString("id"))) {
          return commandOf(prefix, server);
        }
      }
    } catch (JSONException e) {
      throw new IOException("the plugin manifest cannot be read", e);
    }
    throw new IOException("the plugin has no such server");
  }

  private static List<String> commandOf(File prefix, JSONObject server)
      throws IOException, JSONException {
    String program = server.getString("program");
    List<String> arguments = new ArrayList<>();
    JSONArray args = server.optJSONArray("args");
    for (int i = 0; args != null && i < args.length(); i++) {
      arguments.add(args.getString(i));
    }
    if (!PluginServerRules.isAllowedProgram(program)
        || !PluginServerRules.areAllowedArguments(arguments)) {
      throw new IOException("the plugin's server is not allowed");
    }
    File file = new File(prefix, "bin/" + program);
    if (!file.isFile()) {
      throw new IOException("the language server is not installed: no " + file);
    }
    // A link must not lead to a program that would be refused by its own name.
    String target = file.getCanonicalFile().getName();
    if (!target.equals(program) && !PluginServerRules.isAllowedProgram(target)) {
      throw new IOException("the plugin's server is not allowed");
    }
    List<String> command = new ArrayList<>();
    command.add(file.getPath());
    command.addAll(arguments);
    return command;
  }

  private static String read(File file) throws IOException {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (InputStream in = new FileInputStream(file)) {
      byte[] buffer = new byte[8192];
      int n;
      while ((n = in.read(buffer)) > 0) {
        bytes.write(buffer, 0, n);
        if (bytes.size() > 256 * 1024) {
          throw new IOException("plugin.json is too large");
        }
      }
    }
    return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
  }
}
''')

new('terminal/service/src/test/java/org/codirex/asm/terminal/service/PluginServerRulesTest.java', r'''package org.codirex.asm.terminal.service;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PluginServerRulesTest {

  @Test
  public void acceptsOnlyWellFormedKeys() {
    assertNotNull(PluginServerRules.ids("plugin:com.example.l/hello"));
    assertNull(PluginServerRules.ids("plugin:../x/hello"));
    assertNull(PluginServerRules.ids("java"));
  }

  @Test
  public void refusesShellsAndInterpreters() {
    assertTrue(PluginServerRules.isAllowedProgram("hello-ls"));
    for (String program : new String[] {"sh", "bash", "python3.13", "node", "coreutils", "a/b"}) {
      assertFalse(PluginServerRules.isAllowedProgram(program));
    }
  }
}
''')

S = TS + 'LanguageServerLauncher.java'
sub(S, '  private final File prefix;\n', '  private final File prefix;\n  private final File filesDirectory;\n')
sub(S, '    this.environment = new TerminalEnvironment(filesDirectory);\n',
    '    this.filesDirectory = filesDirectory;\n    this.environment = new TerminalEnvironment(filesDirectory);\n')
sub(S, '    String program = programOf(language);\n    if (program == null) {\n',
    '''    if (language != null && language.startsWith("plugin:")) {
      // The arguments reach the program as they are: the shell only starts it (for termux-exec).
      List<String> command = new ArrayList<>();
      command.add(new File(prefix, "bin/sh").getPath());
      command.add("-c");
      command.add("exec \\"$@\\"");
      command.add("asm-plugin-server");
      command.addAll(PluginServers.command(filesDirectory, prefix, language));
      return command;
    }
    String program = programOf(language);
    if (program == null) {
''')
sub(S, '".cache/" + programOf(language));',
    '".cache/" + (language.startsWith("plugin:") ? "plugin-servers" : programOf(language)));')

# --- editor ---------------------------------------------------------------
J = FE + 'JavaLanguageServer.java'
sub(J, 'current.open(uri, language, 1, text);',
    '''// A plugin's server id is its LSP language id.
          current.open(uri, language.substring(language.lastIndexOf('/') + 1), 1, text);''')

E = FE + 'EditorFragment.java'
start = '    for (final String language : LSP_LANGUAGES) {\n'
text = Path(E).read_text()
a = text.index(start)
b = text.index('    // A new view starts empty', a)
loop = text[a:b]
assert loop.count('LanguageServerHolder') == 0 and 'server.setListener(' in loop
Path(E).write_text(text[:a] + '''    for (final String language : LSP_LANGUAGES) {
      attachServer(holder, language);
    }

''' + text[b:])
sub(E, '  /** The server for the language of a file, or null. */\n',
    '''  private JavaLanguageServer attachServer(LanguageServerHolder holder, final String language) {
    JavaLanguageServer server = holder.server(language);
    if (server == null) {
      server =
          new JavaLanguageServer(
              requireContext(),
              projectDirectory,
              workspaceKey(requireArguments().getString(EditorViewModel.ARG_PROJECT)),
              language);
      holder.setServer(language, server);
    }
    servers.put(language, server);
    // The server outlives the view; its reports go to the view that is there now.
    server.setListener(
        new JavaLanguageServer.Listener() {
          @Override
          public void onState(JavaLanguageServer.State state) {
            handler.post(() -> onServerState(language, state));
          }

          @Override
          public void onDiagnostics(String uri, List<Diagnostic> found) {
            handler.post(() -> onServerDiagnostics(uri, found));
          }
        });
    return server;
  }

  /** The server for the language of a file, or null. */
''')
sub(E, '    return language == null ? null : servers.get(language);\n',
    '''    if (language == null) {
      return null;
    }
    JavaLanguageServer server = servers.get(language);
    // A plugin's server is made when a file first needs it.
    if (server == null && language.startsWith("plugin:") && getView() != null) {
      server =
          attachServer(new ViewModelProvider(this).get(LanguageServerHolder.class), language);
    }
    return server;
''')
sub(E, '    SourceLanguage language = SourceLanguage.forPath(path);\n    if (language == SourceLanguage.JAVA) {\n',
    '''    SourceLanguage language = SourceLanguage.forPath(path);
    if (language == SourceLanguage.PLAIN) {
      AddedLanguage added = AddedLanguage.forPath(addedLanguages, path);
      return added == null ? null : added.server();
    }
    if (language == SourceLanguage.JAVA) {
''')
sub(E, '  private static String languageName(@Nullable String language) {\n',
    '''  private static String languageName(@Nullable String language) {
    if (language != null && language.startsWith("plugin:")) {
      return language.substring(language.lastIndexOf('/') + 1);
    }
''')
sub(E, '    if (state == JavaLanguageServer.State.MISSING && installOffered.add(language)) {\n',
    '''    if (state == JavaLanguageServer.State.MISSING
        && language.startsWith("plugin:")
        && installOffered.add(language)) {
      Snackbar.make(
              binding.getRoot(),
              getString(R.string.editor_plugin_server_missing, languageName(language)),
              Snackbar.LENGTH_LONG)
          .show();
    } else if (state == JavaLanguageServer.State.MISSING && installOffered.add(language)) {
''')
sub(E, '          addedLanguages = loaded;\n          applyAddedLanguage(currentPath);\n',
    '''          addedLanguages = loaded;
          applyAddedLanguage(currentPath);
          JavaLanguageServer server = serverFor(currentPath);
          if (server != null) {
            server.start();
            syncServerNow();
          }
''')
sub(E, '''    binding.editor.setEditorLanguage(
        added != null && TextMateSetup.ensure(requireContext())
            ? TextMateSetup.languageFor(added)
            : null);
''', '''    Language base =
        added != null && TextMateSetup.ensure(requireContext())
            ? TextMateSetup.languageFor(added)
            : null;
    if (base != null && added.server() != null) {
      File filesDirectory = requireContext().getFilesDir();
      base =
          new ServerLanguage(
              base, (text, line, column) -> completeAt(filesDirectory, text, line, column));
    }
    binding.editor.setEditorLanguage(base);
''')

for folder, text in (('values', 'The language server “%1$s” of this plugin is not installed.'),
                     ('values-ar', 'خادم اللغة \u200f%1$s الخاص بالإضافة غير مثبّت.')):
    sub('feature/editor/src/main/res/%s/strings.xml' % folder, '</resources>',
        '    <string name="editor_plugin_server_missing">%s</string>\n</resources>' % text)

# --- install prompt -------------------------------------------------------
P = 'feature/plugins/src/main/java/org/codirex/asm/feature/plugins/PluginsFragment.java'
sub(P, '    if (manifest.permissions().isEmpty()) {\n',
    '''    if (!manifest.languageServers().isEmpty()) {
      text.append('\\n').append(getString(R.string.plugins_confirm_servers)).append('\\n');
      for (org.codirex.asm.domain.plugin.PluginLanguageServer server : manifest.languageServers()) {
        text.append("• ").append(server.commandLine()).append('\\n');
      }
    }
    if (manifest.permissions().isEmpty()) {
''')
sub(P, '      case TEMPLATES:\n',
    '      case LANGUAGE_SERVERS:\n        return getString(R.string.plugins_perm_language_servers);\n      case TEMPLATES:\n')
for folder, perm, title in (
        ('values', 'start language servers (programs) in the terminal environment', 'It will run these programs:'),
        ('values-ar', 'تشغّل خوادم لغات (برامج) في بيئة الطرفية', 'هتشغّل البرامج دي:')):
    sub('feature/plugins/src/main/res/%s/strings.xml' % folder, '</resources>',
        '    <string name="plugins_perm_language_servers">%s</string>\n'
        '    <string name="plugins_confirm_servers">%s</string>\n</resources>' % (perm, title))

# --- docs -----------------------------------------------------------------
new('docs/plugin-language-servers.md', '''# Plugin language servers

A plugin with the `languages` and `language-servers` permissions can name a server for a language it
adds (ADR-0050):

    "provides": {
      "grammars": ["languages/hello.json"],
      "languageServers": [
        { "id": "hello", "scope": "source.hello", "program": "hello-ls", "args": ["--stdio"] }
      ]
    }

The program is a userland package in `$PREFIX/bin` that speaks LSP over standard input and output.
Shells and interpreters are refused. The id is also the LSP language id. Completion and error marks
come from the server; other editor actions depend on what it supports.
''')
sub('docs/adr/0050-plugin-language-servers.md', 'Status: proposed (waits for the owner; nothing is built)',
    'Status: accepted (2026-12-29, the owner approved the design with its recommended answers: no bundled\nbinaries; catalog and file installs; Node and Python servers need a launcher in their package)')
sub('docs/plugin-languages.md', 'only: completion and diagnostics need a language server (T-015).',
    'only: completion and diagnostics need a language server ([plugin-language-servers.md](plugin-language-servers.md)).')
