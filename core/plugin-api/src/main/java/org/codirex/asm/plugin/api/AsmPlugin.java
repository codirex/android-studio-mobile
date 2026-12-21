package org.codirex.asm.plugin.api;

/**
 * The class a plugin names as {@code entry} in its {@code plugin.json} (ADR-0049). It needs a
 * public constructor without arguments.
 *
 * <p>Both methods run on the main thread. Keep them short and hand work to {@link
 * PluginContext#background()}: a plugin that blocks the main thread freezes the whole IDE.
 */
public interface AsmPlugin {

  /** Called once when the plugin is switched on. Register everything the plugin offers here. */
  void onLoad(PluginContext context) throws Exception;

  /**
   * Called when the plugin is switched off or removed. What was registered through the context is
   * removed by the host; release your own resources here.
   */
  default void onUnload() {}
}
