package org.codirex.asm;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.codirex.asm.domain.common.AppEvents;
import org.codirex.asm.data.plugin.InstalledPlugin;
import org.codirex.asm.data.plugin.PluginHost;
import org.codirex.asm.data.plugin.PluginStore;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginManifest;
import org.codirex.asm.domain.plugin.PluginPermission;
import org.codirex.asm.feature.plugins.PluginInfo;
import org.codirex.asm.feature.plugins.PluginPreview;
import org.codirex.asm.feature.plugins.PluginsHost;

/**
 * Answers the plugins screen from the plugin store and the running host (ADR-0049). Reading and
 * checking a package happens on the plugins' worker; starting, stopping and removing happen on the
 * main thread, as {@link PluginHost} asks.
 */
final class PluginsController implements PluginsHost {

  /** A package is never bigger than this; copying stops there (the store checks it again). */
  private static final long MAX_PACKAGE_BYTES = 33L * 1024 * 1024;

  private final Context context;
  private final PluginSupport support;
  private final Handler main = new Handler(Looper.getMainLooper());

  PluginsController(Context context, PluginSupport support) {
    this.context = context.getApplicationContext();
    this.support = support;
  }

  @Override
  public List<PluginInfo> plugins() {
    List<PluginInfo> list = new ArrayList<>();
    for (InstalledPlugin plugin : support.store().installed()) {
      list.add(info(plugin));
    }
    return list;
  }

  private PluginInfo info(InstalledPlugin plugin) {
    PluginManifest manifest = plugin.manifest();
    List<String> permissions = new ArrayList<>();
    int risky = 0;
    for (PluginPermission permission : plugin.approved()) {
      permissions.add(permission.id());
      if (permission.risky()) {
        risky++;
      }
    }
    File iconFile = plugin.iconFile();
    return new PluginInfo(
        manifest.id(),
        manifest.name(),
        manifest.version().toString(),
        manifest.author(),
        manifest.description(),
        plugin.enabled(),
        support.host().isRunning(manifest.id()),
        plugin.crashes(),
        permissions,
        risky,
        iconFile == null ? null : iconFile.getPath(),
        !manifest.settings().isEmpty());
  }

  @Override
  public List<org.codirex.asm.domain.plugin.PluginSetting> settings(String pluginId) {
    for (InstalledPlugin plugin : support.store().installed()) {
      if (plugin.manifest().id().equals(pluginId)) {
        return plugin.manifest().settings();
      }
    }
    return new ArrayList<>();
  }

  @Override
  public android.content.SharedPreferences preferences(String pluginId) {
    return support.preferences(pluginId);
  }

  @Override
  public void inspect(final Uri file, final Result<PluginPreview> result) {
    support
        .background()
        .execute(
            () -> {
              PluginPreview preview = null;
              String error = null;
              File copy = null;
              try {
                copy = copyOf(file);
                PluginManifest manifest = support.store().inspect(copy);
                preview = new PluginPreview(manifest, support.store().iconOf(copy, manifest));
              } catch (PluginException | IOException | RuntimeException e) {
                error = describe(e);
              } finally {
                if (copy != null && !copy.delete()) {
                  copy.deleteOnExit();
                }
              }
              deliver(result, preview, error);
            });
  }

  @Override
  public void install(
      final Uri file,
      final Set<PluginPermission> approved,
      final String source,
      final Result<PluginInfo> result) {
    support
        .background()
        .execute(
            () -> {
              File copy = null;
              InstalledPlugin installed = null;
              String error = null;
              try {
                copy = copyOf(file);
                installed = support.store().install(copy, approved, source);
              } catch (PluginException | IOException | RuntimeException e) {
                error = describe(e);
              } finally {
                if (copy != null && !copy.delete()) {
                  copy.deleteOnExit();
                }
              }
              final InstalledPlugin plugin = installed;
              final String failure = error;
              main.post(
                  () -> {
                    if (plugin == null) {
                      result.done(null, failure);
                      return;
                    }
                    // A replaced plugin is stopped first so the new code is what runs.
                    PluginHost host = support.host();
                    host.unload(plugin.manifest().id());
                    AppEvents.shared().pluginChanged(plugin.manifest().id());
                    String notStarted = null;
                    if (plugin.enabled()) {
                      try {
                        host.load(plugin);
                      } catch (PluginException e) {
                        notStarted = describe(e);
                      }
                    }
                    InstalledPlugin fresh = support.store().get(plugin.manifest().id());
                    result.done(info(fresh == null ? plugin : fresh), notStarted);
                  });
            });
  }

  @Override
  public void setEnabled(String pluginId, boolean enabled, Result<Void> result) {
    String error = null;
    try {
      support.host().setEnabled(pluginId, enabled);
      if (!enabled) {
        AppEvents.shared().pluginChanged(pluginId);
      }
    } catch (PluginException | IOException | RuntimeException e) {
      error = describe(e);
    }
    result.done(null, error);
  }

  @Override
  public void uninstall(String pluginId, Result<Void> result) {
    String error = null;
    try {
      support.host().uninstall(pluginId);
      AppEvents.shared().pluginChanged(pluginId);
    } catch (IOException | RuntimeException e) {
      error = describe(e);
    }
    result.done(null, error);
  }

  private void deliver(final Result<PluginPreview> result, final PluginPreview value, final String error) {
    main.post(() -> result.done(value, error));
  }

  private static String describe(Exception e) {
    String message = e.getMessage();
    return message == null || message.isEmpty() ? e.getClass().getSimpleName() : message;
  }

  /** The chosen file, copied to the cache so the store can open it as a zip. */
  private File copyOf(Uri uri) throws IOException {
    InputStream raw = context.getContentResolver().openInputStream(uri);
    if (raw == null) {
      throw new IOException("cannot open the file");
    }
    File copy = File.createTempFile("plugin", ".asmext", context.getCacheDir());
    try (InputStream in = new Limited(raw, MAX_PACKAGE_BYTES);
        OutputStream out = new FileOutputStream(copy)) {
      byte[] buffer = new byte[64 * 1024];
      int read;
      while ((read = in.read(buffer)) != -1) {
        out.write(buffer, 0, read);
      }
    } catch (IOException | RuntimeException e) {
      if (!copy.delete()) {
        copy.deleteOnExit();
      }
      throw e;
    }
    return copy;
  }

  /** Stops reading a file that is far bigger than any plugin may be. */
  private static final class Limited extends FilterInputStream {
    private long left;

    Limited(InputStream in, long limit) {
      super(in);
      left = limit;
    }

    @Override
    public int read() throws IOException {
      int b = super.read();
      if (b != -1 && --left < 0) {
        throw new IOException("the file is too big to be a plugin");
      }
      return b;
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
      int n = super.read(buffer, offset, length);
      if (n > 0) {
        left -= n;
        if (left < 0) {
          throw new IOException("the file is too big to be a plugin");
        }
      }
      return n;
    }
  }
}
