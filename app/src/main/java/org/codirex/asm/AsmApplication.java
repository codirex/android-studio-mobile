package org.codirex.asm;

import android.app.Application;
import dagger.hilt.android.HiltAndroidApp;
import org.codirex.asm.feature.settings.Appearance;

/**
 * Entry point of the dependency graph. Heavy work belongs in androidx.startup initializers, not
 * here. The look comes from Theme.Asm (the design palette, ADR-0034), so wallpaper colors are not
 * applied; the person's choice of theme and language (ADR-0042) is applied here, before any
 * screen exists, so nothing flashes in the wrong one.
 */
@HiltAndroidApp
public final class AsmApplication extends Application {

  @Override
  public void onCreate() {
    super.onCreate();
    Appearance.apply(this);
  }
}
