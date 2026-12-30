package org.codirex.asm.domain.common;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Things that happen in the IDE and that other parts want to hear about (ADR-0049: the plugin events).
 * The screens that know a thing happened (a save that finished, a build that ended) call a method here;
 * the app listens and passes it on. This keeps the screens from depending on each other.
 *
 * <p>A listener runs on the thread that raised the event, which can be any thread, so a listener that
 * touches the screen has to post. A listener that throws is skipped: it never stops the other listeners
 * and never breaks the code that raised the event.
 */
public final class AppEvents {

  private static final AppEvents SHARED = new AppEvents();

  /** The one instance the app uses. Tests make their own with {@code new AppEvents()}. */
  public static AppEvents shared() {
    return SHARED;
  }

  private final CopyOnWriteArrayList<Consumer<String>> saved = new CopyOnWriteArrayList<>();
  private final CopyOnWriteArrayList<Consumer<Boolean>> built = new CopyOnWriteArrayList<>();

  public AppEvents() {}

  /** Listens for saved files; the argument is the path relative to the project. Run the result to stop. */
  public Runnable onFileSaved(Consumer<String> listener) {
    return add(saved, listener);
  }

  /** Listens for builds that ran to the end; the argument says whether it succeeded. */
  public Runnable onBuildFinished(Consumer<Boolean> listener) {
    return add(built, listener);
  }

  /** A file was written to the project; {@code path} is relative to the project. */
  public void fileSaved(String path) {
    if (path == null) {
      return;
    }
    for (Consumer<String> listener : saved) {
      try {
        listener.accept(path);
      } catch (RuntimeException ignored) {
        // One listener's failure is its own business.
      }
    }
  }

  /** A build ran to its end (it was not stopped); {@code success} says how it went. */
  public void buildFinished(boolean success) {
    for (Consumer<Boolean> listener : built) {
      try {
        listener.accept(success);
      } catch (RuntimeException ignored) {
        // One listener's failure is its own business.
      }
    }
  }

  private final CopyOnWriteArrayList<Consumer<String>> plugins = new CopyOnWriteArrayList<>();

  /** Listens for plugins that were switched off, removed or replaced; the argument is the id. */
  public Runnable onPluginChanged(Consumer<String> listener) {
    return add(plugins, listener);
  }

  /** A plugin was switched off, removed or replaced. */
  public void pluginChanged(String pluginId) {
    for (Consumer<String> listener : plugins) {
      try {
        listener.accept(pluginId);
      } catch (RuntimeException ignored) {
        // One listener's failure is its own business.
      }
    }
  }

  private static <T> Runnable add(CopyOnWriteArrayList<Consumer<T>> list, Consumer<T> listener) {
    if (listener == null) {
      throw new IllegalArgumentException("a listener is needed");
    }
    list.add(listener);
    return () -> list.remove(listener);
  }
}
