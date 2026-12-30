package org.codirex.asm.domain.plugin;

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
  // A server is recognised by its name (ADR-0051).
  private static final Pattern SERVER =
      Pattern.compile(
          ".+-(ls|lsp|language-server)|clangd|gopls|rust-analyzer|lemminx|jdtls|pylsp|zls|marksman");
  // Keep in step with PluginServerRules in :terminal:service.
  private static final Pattern REFUSED =
      Pattern.compile(
          "sh|bash|dash|zsh|fish|ash|ksh|mksh|csh|tcsh|env|busybox|toybox|coreutils|xargs|find"
              + "|nohup|timeout|su|sudo|scp|sftp|curl|wget|rsync|nc|ncat|netcat|socat|telnet"
              + "|node|nodejs|deno|bun|npm|npx|pnpm|yarn|java|jshell|gradle|kotlin|kotlinc"
              + "|awk|gawk|mawk|sed|gh|make|cmake|ninja|pkg|tar|ed|vi|vim|nvim|nano|emacs|less|more"
              + "|setsid|nice|stdbuf|script|flock|watch|chroot|unshare|nsenter|runuser|taskset|ionice"
              + "|chrt|prlimit|choom|run-parts|start-stop-daemon|proot|am|pm|cmd|parallel|tmux"
              + "|screen|expect|gdb|lldb"
              + "|(dpkg|apt|git|ssh|termux)(-[a-z0-9-]+)?|gawk-[0-9.]+"
              + "|(python|pypy|perl|ruby|lua|luajit|php|pip|tclsh|guile)[0-9.]*");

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
        || REFUSED.matcher((String) program).matches()
        || !SERVER.matcher((String) program).matches()) {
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
