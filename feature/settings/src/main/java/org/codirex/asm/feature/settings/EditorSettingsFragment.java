package org.codirex.asm.feature.settings;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.ListPreference;
import dagger.hilt.android.AndroidEntryPoint;
import java.util.List;
import javax.inject.Inject;
import org.codirex.asm.core.concurrency.ApplicationRealm;
import org.codirex.asm.core.preferences.AsmSettings;
import org.codirex.asm.domain.editor.AddedEditorThemes;
import org.codirex.asm.domain.editor.EditorTheme;
import org.codirex.clotho.Job;
import org.codirex.clotho.Lane;
import org.codirex.clotho.Realm;

/** Colours, text size, tab width and the rest. The editor reads them when it opens. */
@AndroidEntryPoint
public final class EditorSettingsFragment extends SettingsPage {

  @Inject AddedEditorThemes themes;
  @Inject @ApplicationRealm Realm realm;

  @Override
  int preferences() {
    return R.xml.prefs_editor;
  }

  @Override
  int title() {
    return R.string.settings_editor;
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    super.onViewCreated(view, savedInstanceState);
    Job<List<EditorTheme>> job = realm.launch(Lane.io(), checkpoint -> themes.themes());
    job.onComplete(
        Lane.main(),
        outcome -> {
          List<EditorTheme> found = outcome.isSuccess() ? outcome.valueOrNull() : null;
          if (found != null && getView() == view) {
            show(found);
          }
        });
  }

  private void show(List<EditorTheme> found) {
    ListPreference preference = findPreference(AsmSettings.EDITOR_COLOR_SCHEME);
    if (preference == null) {
      return;
    }
    CharSequence[] entries = new CharSequence[found.size() + 1];
    CharSequence[] values = new CharSequence[found.size() + 1];
    entries[0] = getString(R.string.settings_editor_color_scheme_default);
    values[0] = AsmSettings.DEFAULT_COLOR_SCHEME;
    for (int i = 0; i < found.size(); i++) {
      entries[i + 1] = found.get(i).name();
      values[i + 1] = found.get(i).id();
    }
    preference.setEntries(entries);
    preference.setEntryValues(values);
    // The theme of a removed plugin: the editor shows the built-in colours, so say so.
    if (preference.findIndexOfValue(preference.getValue()) < 0) {
      preference.setValue(AsmSettings.DEFAULT_COLOR_SCHEME);
    }
  }
}
