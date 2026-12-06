package org.codirex.asm.feature.settings;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import androidx.preference.Preference;

/** The version, the licence and the source. */
public final class AboutSettingsFragment extends SettingsPage {

  private static final String SOURCE = "https://github.com/codirex/android-studio-mobile";

  @Override
  int preferences() {
    return R.xml.prefs_about;
  }

  @Override
  int title() {
    return R.string.settings_about;
  }

  @Override
  @SuppressWarnings("deprecation")
  void onReady() {
    Preference version = findPreference("about_version");
    if (version != null) {
      try {
        PackageInfo info =
            requireContext().getPackageManager().getPackageInfo(requireContext().getPackageName(), 0);
        version.setSummary(info.versionName + " (" + info.versionCode + ")");
      } catch (PackageManager.NameNotFoundException ignored) {
        version.setSummary(R.string.settings_about_unknown);
      }
    }
    onTap("about_source", this::openSource);
  }

  private void openSource() {
    try {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE)));
    } catch (ActivityNotFoundException noBrowser) {
      // No app can open a link on this device; nothing to do.
    }
  }
}
