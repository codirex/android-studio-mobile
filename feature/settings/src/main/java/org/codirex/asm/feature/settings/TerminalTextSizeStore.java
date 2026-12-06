package org.codirex.asm.feature.settings;

import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.Nullable;
import androidx.preference.PreferenceDataStore;

/**
 * Keeps the terminal's text size where the terminal keeps it: the file "terminal", key
 * "text_size_sp", stored as a float because pinch-to-zoom produces fractions. The terminal also
 * writes it when the person zooms, so both screens always agree.
 */
final class TerminalTextSizeStore extends PreferenceDataStore {

  static final String FILE = "terminal";
  static final String KEY = "text_size_sp";
  static final int DEFAULT_SP = 14;

  private final SharedPreferences prefs;

  TerminalTextSizeStore(Context context) {
    this.prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
  }

  @Override
  public int getInt(String key, int defValue) {
    float stored = prefs.getFloat(KEY, 0f);
    return stored >= 8f ? Math.round(stored) : defValue;
  }

  @Override
  public void putInt(String key, int value) {
    prefs.edit().putFloat(KEY, value).apply();
  }

  @Nullable
  @Override
  public String getString(String key, @Nullable String defValue) {
    return defValue;
  }
}
