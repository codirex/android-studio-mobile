package org.codirex.asm;

import android.content.Context;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;
import java.io.File;
import org.codirex.asm.data.plugin.PluginStore;
import org.codirex.asm.data.plugin.PluginTemplates;
import org.codirex.asm.domain.template.AddedTemplates;

/** Offers the templates of the installed plugins to the template catalog (ADR-0049). */
@Module
@InstallIn(SingletonComponent.class)
abstract class PluginTemplatesModule {

  @Provides
  static AddedTemplates provideAddedTemplates(@ApplicationContext Context context) {
    return new PluginTemplates(new PluginStore(new File(context.getFilesDir(), "plugins")));
  }
}
