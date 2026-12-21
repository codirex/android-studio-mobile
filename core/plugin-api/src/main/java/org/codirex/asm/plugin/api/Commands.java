package org.codirex.asm.plugin.api;

/** The command palette (permission {@code commands}). */
public interface Commands {

  /**
   * Adds a command. {@code id} is unique inside the plugin (the host prefixes it with the plugin's
   * id); {@code title} is what the person types to find it. {@code action} runs on the main thread.
   */
  Registration register(String id, String title, Runnable action);
}
