package org.codirex.asm.plugin.api;

import android.content.Context;
import android.view.View;

/** Makes the view of a panel. Called on the main thread. */
public interface PanelFactory {

  /** {@code context} carries the IDE's theme; build the view with it. */
  View create(Context context);
}
