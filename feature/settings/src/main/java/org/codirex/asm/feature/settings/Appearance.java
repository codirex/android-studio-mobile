package org.codirex.asm.feature.settings;

import android.content.Context;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import org.codirex.asm.core.preferences.AsmSettings;

/** Applies the theme and language settings. The application calls {@link #apply} at start-up. */
public final class Appearance {

  private Appearance() {}

  /** Applies the stored theme and language. */
  public static void apply(Context context) {
    applyTheme(AsmSettings.theme(context));
    applyLanguage(AsmSettings.language(context));
  }

  /** Switches between light, dark and the device's choice; open screens are recreated by AppCompat. */
  static void applyTheme(String theme) {
    int mode;
    if (AsmSettings.THEME_LIGHT.equals(theme)) {
      mode = AppCompatDelegate.MODE_NIGHT_NO;
    } else if (AsmSettings.THEME_DARK.equals(theme)) {
      mode = AppCompatDelegate.MODE_NIGHT_YES;
    } else {
      mode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    }
    AppCompatDelegate.setDefaultNightMode(mode);
  }

  /** Switches the language of the app; the device's language when {@code tag} is "system". */
  static void applyLanguage(String tag) {
    LocaleListCompat locales =
        AsmSettings.LANGUAGE_SYSTEM.equals(tag)
            ? LocaleListCompat.getEmptyLocaleList()
            : LocaleListCompat.forLanguageTags(tag);
    AppCompatDelegate.setApplicationLocales(locales);
  }
}
