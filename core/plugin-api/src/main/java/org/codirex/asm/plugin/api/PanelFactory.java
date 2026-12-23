package org.codirex.asm.plugin.api;

import androidx.fragment.app.Fragment;

/**
 * Makes the fragment of a panel. Called on the main thread each time the panel is shown.
 *
 * <p>Build the fragment's views with {@link PluginContext#pluginContext()} when they come from the
 * plugin's own resources: {@code LayoutInflater.from(pluginContext).inflate(R.layout.panel, ...)}.
 * The fragment's class lives in the plugin, so the IDE cannot bring it back after the app was
 * killed; it makes a new one then. Keep what must last in {@link PluginContext#preferences()}.
 */
public interface PanelFactory {

  Fragment create();
}
