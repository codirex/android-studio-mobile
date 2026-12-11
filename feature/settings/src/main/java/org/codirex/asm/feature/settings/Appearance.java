package org.codirex.asm.feature.settings;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import com.google.android.material.color.DynamicColors;
import org.codirex.asm.core.preferences.AsmSettings;

/**
 * Applies the look the person chose: the theme (system, light, dark or AMOLED), the accent colour,
 * the wallpaper colours and the language. The application calls {@link #apply} and {@link
 * #register} at start-up, before any screen exists, so nothing flashes in the wrong look.
 */
public final class Appearance {

  /** True black surfaces; the dark theme with an overlay. */
  public static final String THEME_AMOLED = "amoled";

  /** The key of the accent colour: one of {@link #ACCENTS}. */
  public static final String ACCENT = "appearance_accent";

  /** The key of the switch that takes the colours from the wallpaper (Android 12 and later). */
  public static final String DYNAMIC_COLOR = "appearance_dynamic";

  public static final String ACCENT_GREEN = "green";

  /** The accent colours in the order of the swatches; green is the colour of the theme itself. */
  static final String[] ACCENTS = {ACCENT_GREEN, "blue", "violet", "amber", "pink", "cyan"};

  /** The swatch of each accent. */
  static final int[] ACCENT_COLORS = {
    0xFF3DDC84, 0xFF5B9DFF, 0xFFB388FF, 0xFFFFB74D, 0xFFFF6E9C, 0xFF26C6DA
  };

  private Appearance() {}

  /** Applies the stored theme and language. */
  public static void apply(Context context) {
    applyTheme(storedTheme(context));
    applyLanguage(AsmSettings.language(context));
  }

  /**
   * Makes every screen start with the accent colour or the wallpaper colours, and the AMOLED
   * surfaces, the person chose. The overlays go on before the screen inflates its views.
   */
  public static void register(Application application) {
    application.registerActivityLifecycleCallbacks(
        new Application.ActivityLifecycleCallbacks() {
          @Override
          public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
            style(activity);
          }

          @Override
          public void onActivityStarted(Activity activity) {}

          @Override
          public void onActivityResumed(Activity activity) {}

          @Override
          public void onActivityPaused(Activity activity) {}

          @Override
          public void onActivityStopped(Activity activity) {}

          @Override
          public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}

          @Override
          public void onActivityDestroyed(Activity activity) {}
        });
  }

  /** Puts the overlays of the person's choice on the theme of {@code activity}. */
  static void style(Activity activity) {
    if (dynamicColor(activity)) {
      DynamicColors.applyToActivityIfAvailable(activity);
    } else {
      int overlay = accentOverlay(storedAccent(activity));
      if (overlay != 0) {
        activity.getTheme().applyStyle(overlay, true);
      }
    }
    if (THEME_AMOLED.equals(storedTheme(activity))) {
      activity.getTheme().applyStyle(R.style.ThemeOverlay_Asm_Amoled, true);
    }
  }

  /** The stored theme: system, light, dark or {@link #THEME_AMOLED}. */
  static String storedTheme(Context context) {
    String value = AsmSettings.preferences(context).getString(AsmSettings.THEME, AsmSettings.THEME_SYSTEM);
    if (AsmSettings.THEME_LIGHT.equals(value)
        || AsmSettings.THEME_DARK.equals(value)
        || THEME_AMOLED.equals(value)) {
      return value;
    }
    return AsmSettings.THEME_SYSTEM;
  }

  /** The stored accent, green when it is unknown. */
  static String storedAccent(Context context) {
    String value = AsmSettings.preferences(context).getString(ACCENT, ACCENT_GREEN);
    for (String accent : ACCENTS) {
      if (accent.equals(value)) {
        return accent;
      }
    }
    return ACCENT_GREEN;
  }

  /** True when the person asked for the wallpaper colours and the device can give them. */
  static boolean dynamicColor(Context context) {
    SharedPreferences preferences = AsmSettings.preferences(context);
    return preferences.getBoolean(DYNAMIC_COLOR, false) && DynamicColors.isDynamicColorAvailable();
  }

  /** The overlay of {@code accent}, or 0 for green, which the theme already has. */
  static int accentOverlay(String accent) {
    switch (accent) {
      case "blue":
        return R.style.ThemeOverlay_Asm_Accent_Blue;
      case "violet":
        return R.style.ThemeOverlay_Asm_Accent_Violet;
      case "amber":
        return R.style.ThemeOverlay_Asm_Accent_Amber;
      case "pink":
        return R.style.ThemeOverlay_Asm_Accent_Pink;
      case "cyan":
        return R.style.ThemeOverlay_Asm_Accent_Cyan;
      default:
        return 0;
    }
  }

  /** Switches between light, dark, AMOLED and the device's choice; open screens are recreated by AppCompat. */
  static void applyTheme(String theme) {
    int mode;
    if (AsmSettings.THEME_LIGHT.equals(theme)) {
      mode = AppCompatDelegate.MODE_NIGHT_NO;
    } else if (AsmSettings.THEME_DARK.equals(theme) || THEME_AMOLED.equals(theme)) {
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
