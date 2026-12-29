package org.codirex.asm.terminal.service;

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
