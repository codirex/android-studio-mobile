package org.codirex.asm.feature.editor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The bookkeeping of the background saves of the editor: one save per document at a time, the
 * newest text waiting behind it, and a <em>generation</em> per path that says whether a save is
 * still about the same document.
 *
 * <p>The generation of a path goes up when the path stops meaning what it did: the file was
 * deleted, renamed away or renamed to, or rewritten on disk. A save remembers the generation it
 * started with. Before it writes, and when it finishes, it asks {@link #isCurrent}; a stale save
 * does not write, does not report, and does not start the text that waited behind it. Without this,
 * a write that was queued before a rename or a delete brought the old file back, and a text that
 * waited for the old name overwrote the newer one under the new name.
 *
 * <p>All methods except {@link #isCurrent} and {@link #generation} belong to the main thread; those
 * two are also read by the thread that writes.
 */
final class SaveBook {

  /** What {@link #request} answers when the text was put behind a running save. */
  static final int NOT_NOW = -1;

  private final Map<String, Integer> generations = new ConcurrentHashMap<>();
  private final Map<String, Integer> running = new HashMap<>();
  private final Map<String, String> waiting = new LinkedHashMap<>();

  int generation(String path) {
    Integer value = generations.get(path);
    return value == null ? 0 : value;
  }

  boolean isCurrent(String path, int generation) {
    return generation(path) == generation;
  }

  /**
   * A save of {@code path} is wanted. Returns the generation the save has to carry, or {@link
   * #NOT_NOW} when a save of the same document runs and the text now waits behind it (replacing an
   * older text that waited). A running save of an older generation does not count.
   */
  int request(String path, String text) {
    int generation = generation(path);
    Integer active = running.get(path);
    if (active != null && active == generation) {
      waiting.put(path, text);
      return NOT_NOW;
    }
    running.put(path, generation);
    waiting.remove(path);
    return generation;
  }

  /**
   * A save ended, whatever its outcome. Returns the text that waited behind it, or null when none
   * did or when the document is not the one the save started with.
   */
  String finish(String path, int generation) {
    Integer active = running.get(path);
    if (active != null && active == generation) {
      running.remove(path);
    }
    return isCurrent(path, generation) ? waiting.remove(path) : null;
  }

  /** The path stopped meaning what it did: saves that started before are stale, waiting text is dropped. */
  void invalidate(String path) {
    generations.merge(path, 1, Integer::sum);
    waiting.remove(path);
  }

  /** {@link #invalidate} for {@code path} and everything inside it, if it is a folder. */
  void invalidateUnder(String path, Iterable<String> alsoKnown) {
    invalidate(path);
    for (String known : pathsUnder(path)) {
      invalidate(known);
    }
    for (String known : alsoKnown) {
      if (isUnder(known, path)) {
        invalidate(known);
      }
    }
  }

  /**
   * Takes the texts that wait under {@code path} out of the book and returns them by path, for a
   * rename that has to start them again under the new names.
   */
  Map<String, String> takeWaitingUnder(String path) {
    Map<String, String> taken = new LinkedHashMap<>();
    for (String known : new ArrayList<>(waiting.keySet())) {
      if (isUnder(known, path)) {
        taken.put(known, waiting.remove(known));
      }
    }
    return taken;
  }

  private List<String> pathsUnder(String path) {
    List<String> out = new ArrayList<>();
    for (String known : running.keySet()) {
      if (isUnder(known, path)) {
        out.add(known);
      }
    }
    for (String known : waiting.keySet()) {
      if (isUnder(known, path)) {
        out.add(known);
      }
    }
    return out;
  }

  static boolean isUnder(String candidate, String path) {
    return candidate.equals(path) || candidate.startsWith(path + "/");
  }
}
