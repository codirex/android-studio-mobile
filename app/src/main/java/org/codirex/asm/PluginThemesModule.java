package org.codirex.asm;

import android.content.Context;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;
import java.io.File;
import org.codirex.asm.data.plugin.PluginStore;
import org.codirex.asm.data.plugin.PluginThemes;
import org.codirex.asm.domain.editor.AddedEditorThemes;

/** Offers the editor themes of the installed plugins to the editor and settings (ADR-0049). */
@Module
@InstallIn(SingletonComponent.class)
abstract class PluginThemesModule {

  @Provides
  static AddedEditorThemes provideAddedEditorThemes(@ApplicationContext Context context) {
    return new PluginThemes(new PluginStore(new File(context.getFilesDir(), "plugins")));
  }
}
