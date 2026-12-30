package org.codirex.asm.terminal.service;

import java.util.List;
import java.util.regex.Pattern;

/** What the terminal service accepts from a plugin's manifest (ADR-0050). Pure Java. */
final class PluginServerRules {

  private static final Pattern KEY =
      Pattern.compile("plugin:([a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+)/([a-z0-9][a-z0-9_-]{0,31})");
  private static final Pattern PROGRAM = Pattern.compile("[a-z0-9][a-z0-9._+-]{0,63}");
  // Programs that run whatever their arguments say. A deny list cannot be complete (ADR-0050).
  // Keep in step with PluginLanguageServer in :domain:plugin.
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

  // A server is recognised by its name (ADR-0051).
  private static final Pattern SERVER =
      Pattern.compile(
          ".+-(ls|lsp|language-server)|clangd|gopls|rust-analyzer|lemminx|jdtls|pylsp|zls|marksman");

  private PluginServerRules() {}

  /** True for a program that runs whatever it is told, such as a shell. */
  static boolean isRefused(String name) {
    return REFUSED.matcher(name).matches();
  }

  /** The plugin id and server id of a key, or null if it is not one. */
  static String[] ids(String key) {
    java.util.regex.Matcher matcher = key == null ? null : KEY.matcher(key);
    return matcher != null && matcher.matches()
        ? new String[] {matcher.group(1), matcher.group(3)}
        : null;
  }

  static boolean isAllowedProgram(String name) {
    return name != null && PROGRAM.matcher(name).matches() && !isRefused(name)
        && SERVER.matcher(name).matches();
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
