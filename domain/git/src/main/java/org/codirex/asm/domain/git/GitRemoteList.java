package org.codirex.asm.domain.git;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The remotes of a repository, read from {@code git remote -v}: a name and the address to fetch from. */
public final class GitRemoteList {

  private GitRemoteList() {}

  /** Each entry is {@code {name, address}}, in the order git printed them, once per name. */
  public static List<String[]> parse(String output) {
    Map<String, String> found = new LinkedHashMap<>();
    if (output != null) {
      for (String line : output.split("\n")) {
        int tab = line.indexOf('\t');
        if (tab <= 0) {
          continue;
        }
        String name = line.substring(0, tab).trim();
        String rest = line.substring(tab + 1).trim();
        if (rest.endsWith(" (fetch)")) {
          found.put(name, rest.substring(0, rest.length() - " (fetch)".length()));
        } else if (rest.endsWith(" (push)") && !found.containsKey(name)) {
          found.put(name, rest.substring(0, rest.length() - " (push)".length()));
        }
      }
    }
    List<String[]> list = new ArrayList<>();
    for (Map.Entry<String, String> e : found.entrySet()) {
      list.add(new String[] {e.getKey(), e.getValue()});
    }
    return list;
  }

  /** The tags, one per line of {@code git tag --list}. */
  public static List<String> parseTags(String output) {
    List<String> tags = new ArrayList<>();
    if (output != null) {
      for (String line : output.split("\n")) {
        String t = line.trim();
        if (!t.isEmpty()) {
          tags.add(t);
        }
      }
    }
    return tags;
  }
}
