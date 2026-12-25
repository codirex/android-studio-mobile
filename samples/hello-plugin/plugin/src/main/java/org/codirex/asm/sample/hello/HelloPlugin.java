package org.codirex.asm.sample.hello;

import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;
import java.util.Locale;
import org.codirex.asm.plugin.api.AsmPlugin;
import org.codirex.asm.plugin.api.PluginContext;

/**
 * The sample plugin: a command in the palette and a panel, both reading what the person set on the
 * plugin's settings page (the "name" and "shout" lines of plugin.json).
 */
public final class HelloPlugin implements AsmPlugin {

  @Override
  public void onLoad(final PluginContext context) {
    // The plugin's own resources: strings, layouts and drawables of this module.
    final Context resources = context.pluginContext();

    context
        .commands()
        .register(
            "say",
            resources.getString(R.string.command_say),
            () ->
                Toast.makeText(
                        context.androidContext(),
                        greeting(resources, context.preferences()),
                        Toast.LENGTH_SHORT)
                    .show());

    context
        .panels()
        .add(
            "hello",
            resources.getString(R.string.panel_title),
            () -> HelloFragment.create(resources, context.preferences()));
  }

  /** The line both the command and the panel show. */
  static String greeting(Context resources, SharedPreferences preferences) {
    String name = preferences.getString("name", resources.getString(R.string.default_name));
    String text = resources.getString(R.string.greeting, name);
    return preferences.getBoolean("shout", false) ? text.toUpperCase(Locale.ROOT) : text;
  }
}
