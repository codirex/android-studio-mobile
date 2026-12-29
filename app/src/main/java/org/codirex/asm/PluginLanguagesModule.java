package org.codirex.asm;

import android.content.Context;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;
import java.io.File;
import org.codirex.asm.data.plugin.PluginLanguages;
import org.codirex.asm.data.plugin.PluginStore;
import org.codirex.asm.domain.editor.AddedLanguages;

/** Offers the languages of the installed plugins to the editor (ADR-0049). */
@Module
@InstallIn(SingletonComponent.class)
abstract class PluginLanguagesModule {

  @Provides
  static AddedLanguages provideAddedLanguages(@ApplicationContext Context context) {
    return new PluginLanguages(new PluginStore(new File(context.getFilesDir(), "plugins")));
  }
}
