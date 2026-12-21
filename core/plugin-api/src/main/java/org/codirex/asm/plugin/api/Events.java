package org.codirex.asm.plugin.api;

import java.util.function.Consumer;

/** Things that happen in the IDE (permission {@code events}). Listeners run on the main thread. */
public interface Events {

  /** A project was opened; the argument is its folder. */
  Registration onProjectOpened(Consumer<java.io.File> listener);

  /** The project was closed. */
  Registration onProjectClosed(Runnable listener);

  /** A file was saved; the argument is its path relative to the project. */
  Registration onFileSaved(Consumer<String> listener);

  /** A Gradle build ended; the argument says whether it succeeded. */
  Registration onBuildFinished(Consumer<Boolean> listener);
}
