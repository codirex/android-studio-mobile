package org.codirex.asm;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.IOException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.codirex.asm.data.plugin.InstalledPlugin;
import org.codirex.asm.data.plugin.PluginCatalog;
import org.codirex.asm.domain.plugin.PluginException;
import org.codirex.asm.domain.plugin.PluginIndex;
import org.codirex.asm.feature.plugins.CatalogHost;
import org.codirex.asm.feature.plugins.CatalogItem;

/**
 * Answers the catalog screen: reads the GitHub index, marks what is installed or has an update, and
 * downloads a plugin to the cache after checking its checksum (ADR-0049). The network work runs on
 * the plugins' worker; the answers come back on the main thread.
 */
final class CatalogController implements CatalogHost {

  private static final String PREFS = "plugin_catalog";
  private static final String KEY_ADDRESS = "address";

  private final Context context;
  private final PluginSupport support;
  private final PluginCatalog catalog = new PluginCatalog();
  private final Handler main = new Handler(Looper.getMainLooper());

  /** The entries of the last load, by id and version, so a download finds its checksum. */
  private final Map<String, PluginIndex.Entry> entries = new HashMap<>();

  private volatile boolean cancelled;

  CatalogController(Context context, PluginSupport support) {
    this.context = context.getApplicationContext();
    this.support = support;
  }

  private SharedPreferences prefs() {
    return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
  }

  @Override
  public String address() {
    String saved = prefs().getString(KEY_ADDRESS, null);
    return PluginCatalog.isAcceptableAddress(saved) ? saved : PluginCatalog.DEFAULT_ADDRESS;
  }

  @Override
  public boolean setAddress(String address) {
    if (!PluginCatalog.isAcceptableAddress(address)) {
      return false;
    }
    prefs().edit().putString(KEY_ADDRESS, address).apply();
    return true;
  }

  @Override
  public void resetAddress() {
    prefs().edit().remove(KEY_ADDRESS).apply();
  }

  @Override
  public void load(final Result<List<CatalogItem>> result) {
    final String address = address();
    support
        .background()
        .execute(
            () -> {
              List<CatalogItem> items = null;
              String error = null;
              try {
                PluginIndex index = catalog.fetchIndex(address);
                items = items(index);
              } catch (PluginException | IOException | RuntimeException e) {
                error = describe(e);
              }
              final List<CatalogItem> found = items;
              final String failure = error;
              main.post(() -> result.done(found, failure));
            });
  }

  /** One item per plugin: its newest version, with its state against what is installed. */
  private List<CatalogItem> items(PluginIndex index) {
    List<CatalogItem> items = new ArrayList<>();
    synchronized (entries) {
      entries.clear();
      java.util.Set<String> seen = new java.util.HashSet<>();
      for (PluginIndex.Entry listed : index.entries()) {
        if (!seen.add(listed.id())) {
          continue;
        }
        PluginIndex.Entry entry = index.find(listed.id());
        entries.put(key(entry), entry);
        InstalledPlugin installed = support.store().get(entry.id());
        CatalogItem.State state;
        String installedVersion = null;
        if (!entry.isCompatible()) {
          state = CatalogItem.State.INCOMPATIBLE;
        } else if (installed == null) {
          state = CatalogItem.State.NEW;
        } else {
          installedVersion = installed.manifest().version().toString();
          state =
              entry.version().compareTo(installed.manifest().version()) > 0
                  ? CatalogItem.State.UPDATE
                  : CatalogItem.State.INSTALLED;
        }
        items.add(
            new CatalogItem(
                entry.id(),
                entry.name(),
                entry.version().toString(),
                entry.author(),
                entry.description(),
                entry.size(),
                state,
                installedVersion));
      }
    }
    Collections.sort(
        items,
        new Comparator<CatalogItem>() {
          @Override
          public int compare(CatalogItem a, CatalogItem b) {
            return a.name.compareToIgnoreCase(b.name);
          }
        });
    return items;
  }

  @Override
  public void download(final CatalogItem item, final Progress progress, final Result<Uri> result) {
    final PluginIndex.Entry entry;
    synchronized (entries) {
      entry = entries.get(item.id + "@" + item.version);
    }
    if (entry == null) {
      result.done(null, "the catalog changed; open it again");
      return;
    }
    cancelled = false;
    support
        .background()
        .execute(
            () -> {
              File downloads = new File(context.getCacheDir(), "plugin-downloads");
              File[] old = downloads.listFiles();
              if (old != null) {
                for (File file : old) {
                  if (!file.delete()) {
                    file.deleteOnExit();
                  }
                }
              }
              Uri uri = null;
              String error = null;
              try {
                File file =
                    catalog.download(
                        entry,
                        downloads,
                        (received, total) -> main.post(() -> progress.onProgress(received, total)),
                        () -> cancelled);
                uri = Uri.fromFile(file);
              } catch (PluginException | IOException | RuntimeException e) {
                error = describe(e);
              }
              final Uri found = uri;
              final String failure = error;
              main.post(() -> result.done(found, failure));
            });
  }

  @Override
  public void cancelDownload() {
    cancelled = true;
  }

  private static String key(PluginIndex.Entry entry) {
    return entry.id() + "@" + entry.version();
  }

  private static String describe(Exception e) {
    if (e instanceof UnknownHostException) {
      return "no internet connection";
    }
    String message = e.getMessage();
    if (message != null && message.contains("404")) {
      return "not found on the server (404)";
    }
    return message == null || message.isEmpty() ? e.getClass().getSimpleName() : message;
  }
}
