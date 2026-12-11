package org.codirex.asm.feature.settings;

import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.XmlRes;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;

/** One page of the settings: an XML file of preferences and a title. */
abstract class SettingsPage extends PreferenceFragmentCompat {

  /** The preferences of this page. */
  @XmlRes
  abstract int preferences();

  @StringRes
  abstract int title();

  /** Called before the preferences are read, to change where they are stored. */
  void prepare(@NonNull PreferenceManager manager) {}

  /** Called when the preferences exist: wire them up here. */
  void onReady() {}

  @Override
  public void onCreate(@Nullable Bundle savedInstanceState) {
    // The preference theme is read from the activity theme in onCreate, so the overlay goes first.
    requireActivity().getTheme().applyStyle(R.style.ThemeOverlay_Asm_Preferences, true);
    super.onCreate(savedInstanceState);
  }

  @Override
  public final void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
    prepare(getPreferenceManager());
    setPreferencesFromResource(preferences(), rootKey);
    onReady();
  }

  @Override
  public void onStart() {
    super.onStart();
    requireActivity().setTitle(title());
  }

  final SettingsNavigator navigator() {
    return (SettingsNavigator) requireActivity();
  }

  /** Shows another page on top of this one; the back button returns here. */
  final void open(Fragment page) {
    getParentFragmentManager()
        .beginTransaction()
        .replace(getId(), page)
        .addToBackStack(null)
        .commit();
  }

  /** Runs {@code action} when the preference with {@code key} is tapped. */
  final void onTap(String key, Runnable action) {
    Preference preference = findPreference(key);
    if (preference != null) {
      preference.setOnPreferenceClickListener(
          tapped -> {
            action.run();
            return true;
          });
    }
  }
}
