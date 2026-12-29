package org.codirex.asm.feature.plugins;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.codirex.asm.domain.plugin.PluginManifest;
import org.codirex.asm.domain.plugin.PluginPermission;
import org.codirex.asm.feature.plugins.databinding.DialogInstallBinding;
import org.codirex.asm.feature.plugins.databinding.FragmentPluginsBinding;

/**
 * The plugins screen (ADR-0049): the installed plugins, a button to install one from a file, and a
 * tap on a plugin to switch it off or on or remove it. Installing shows what the plugin asks for
 * first, the risky permissions at the top, and says plainly that a plugin is code that runs inside
 * the app.
 */
public final class PluginsFragment extends Fragment {

  /** Implemented by the activity. */
  public interface Host {
    PluginsHost pluginsHost();

    /** Shows the settings page of one plugin. */
    void showPluginSettings(String pluginId);

    /** Shows the plugin catalog. */
    void showCatalog();

    /** What the catalog screen needs from the app. */
    CatalogHost catalogHost();
  }

  private FragmentPluginsBinding binding;
  private PluginAdapter adapter;
  private PluginsHost host;

  private final ActivityResultLauncher<String[]> picker =
      registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::picked);

  @Override
  public void onCreate(@Nullable Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    // The catalog hands back a downloaded, checked file; it goes through the same install prompt.
    getParentFragmentManager()
        .setFragmentResultListener(
            CatalogFragment.RESULT,
            this,
            (key, result) -> {
              String file = result.getString(CatalogFragment.FILE);
              if (file != null) {
                picked(Uri.parse(file), "catalog");
              }
            });
  }

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentPluginsBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    host = ((Host) requireActivity()).pluginsHost();
    adapter = new PluginAdapter(this::manage);
    binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.list.setAdapter(adapter);
    binding.install.setOnClickListener(v -> picker.launch(new String[] {"*/*"}));
    binding.catalog.setOnClickListener(v -> ((Host) requireActivity()).showCatalog());
  }

  @Override
  public void onStart() {
    super.onStart();
    requireActivity().setTitle(R.string.plugins_title);
    refresh();
  }

  @Override
  public void onDestroyView() {
    binding = null;
    super.onDestroyView();
  }

  private void refresh() {
    if (binding == null) {
      return;
    }
    List<PluginInfo> plugins = host.plugins();
    adapter.submit(plugins);
    binding.empty.setVisibility(plugins.isEmpty() ? View.VISIBLE : View.GONE);
  }

  private void say(String text) {
    if (binding != null) {
      Snackbar.make(binding.getRoot(), text, Snackbar.LENGTH_LONG).show();
    }
  }

  // ---- installing

  private void picked(@Nullable final Uri file) {
    picked(file, "file");
  }

  private void picked(@Nullable final Uri file, final String source) {
    if (file == null) {
      return;
    }
    binding.progress.setVisibility(View.VISIBLE);
    host.inspect(
        file,
        (preview, error) -> {
          if (binding == null) {
            return;
          }
          binding.progress.setVisibility(View.GONE);
          if (preview == null) {
            say(getString(R.string.plugins_error_package, error));
          } else {
            confirm(file, preview, source);
          }
        });
  }

  /** What the plugin asks for, risky first, and the plain warning; installing needs a yes. */
  private void confirm(final Uri file, PluginPreview preview, final String source) {
    PluginManifest manifest = preview.manifest;
    StringBuilder text = new StringBuilder();
    text.append(getString(R.string.plugins_confirm_warning)).append("\n\n");
    List<PluginPermission> risky = manifest.riskyPermissions();
    if (!risky.isEmpty()) {
      text.append(getString(R.string.plugins_confirm_risky)).append('\n');
      for (PluginPermission permission : risky) {
        text.append("• ").append(describe(permission)).append('\n');
      }
      text.append('\n');
    }
    List<PluginPermission> others = new ArrayList<>();
    for (PluginPermission permission : manifest.permissions()) {
      if (!permission.risky()) {
        others.add(permission);
      }
    }
    if (!others.isEmpty()) {
      text.append(getString(R.string.plugins_confirm_other)).append('\n');
      for (PluginPermission permission : others) {
        text.append("• ").append(describe(permission)).append('\n');
      }
    }
    if (!manifest.languageServers().isEmpty()) {
      text.append('\n').append(getString(R.string.plugins_confirm_servers)).append('\n');
      for (org.codirex.asm.domain.plugin.PluginLanguageServer server : manifest.languageServers()) {
        text.append("• ").append(server.commandLine()).append('\n');
      }
    }
    if (manifest.permissions().isEmpty()) {
      text.append(getString(R.string.plugins_confirm_none));
    }
    final Set<PluginPermission> approved = EnumSet.noneOf(PluginPermission.class);
    approved.addAll(manifest.permissions());
    String author =
        manifest.author() == null || manifest.author().isEmpty() ? manifest.id() : manifest.author();

    DialogInstallBinding dialog = DialogInstallBinding.inflate(LayoutInflater.from(requireContext()));
    dialog.title.setText(getString(R.string.plugins_item_title, manifest.name(), manifest.version().toString()));
    dialog.by.setText(getString(R.string.plugins_confirm_by, author));
    dialog.details.setText(text.toString().trim());
    int sizePx = Math.round(56 * getResources().getDisplayMetrics().density);
    Bitmap icon = PluginIcons.fromBytes(preview.icon, sizePx);
    if (icon != null) {
      dialog.icon.setImageBitmap(icon);
    } else {
      dialog.icon.setImageResource(R.drawable.ic_plugin);
      int pad = Math.round(14 * getResources().getDisplayMetrics().density);
      dialog.icon.setPadding(pad, pad, pad, pad);
    }
    new MaterialAlertDialogBuilder(requireContext())
        .setView(dialog.getRoot())
        .setPositiveButton(R.string.plugins_install, (d, w) -> install(file, approved, source))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private String describe(PluginPermission permission) {
    switch (permission) {
      case COMMANDS:
        return getString(R.string.plugins_perm_commands);
      case EDITOR_READ:
        return getString(R.string.plugins_perm_editor_read);
      case EDITOR_WRITE:
        return getString(R.string.plugins_perm_editor_write);
      case PROJECT_READ:
        return getString(R.string.plugins_perm_project_read);
      case PROJECT_WRITE:
        return getString(R.string.plugins_perm_project_write);
      case TERMINAL:
        return getString(R.string.plugins_perm_terminal);
      case NETWORK:
        return getString(R.string.plugins_perm_network);
      case PANELS:
        return getString(R.string.plugins_perm_panels);
      case LANGUAGES:
        return getString(R.string.plugins_perm_languages);
      case LANGUAGE_SERVERS:
        return getString(R.string.plugins_perm_language_servers);
      case TEMPLATES:
        return getString(R.string.plugins_perm_templates);
      case THEMES:
        return getString(R.string.plugins_perm_themes);
      case EVENTS:
        return getString(R.string.plugins_perm_events);
      case SETTINGS:
        return getString(R.string.plugins_perm_settings);
      default:
        return permission.id();
    }
  }

  private void install(Uri file, Set<PluginPermission> approved, String source) {
    binding.progress.setVisibility(View.VISIBLE);
    host.install(
        file,
        approved,
        source,
        (plugin, error) -> {
          if (binding == null) {
            return;
          }
          binding.progress.setVisibility(View.GONE);
          refresh();
          if (plugin == null) {
            say(getString(R.string.plugins_error_install, error));
          } else if (error != null) {
            say(getString(R.string.plugins_installed_not_started, plugin.name, error));
          } else {
            say(getString(R.string.plugins_installed, plugin.name));
          }
        });
  }

  // ---- managing

  private void manage(final PluginInfo plugin) {
    StringBuilder details = new StringBuilder();
    if (plugin.crashes > 0) {
      details.append(getString(R.string.plugins_crashes, plugin.crashes)).append("\n\n");
    }
    if (plugin.permissions.isEmpty()) {
      details.append(getString(R.string.plugins_confirm_none));
    } else {
      details.append(getString(R.string.plugins_allowed)).append('\n');
      for (String permission : plugin.permissions) {
        details.append("• ").append(permission).append('\n');
      }
    }
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(plugin.name)
        .setMessage(details.toString().trim())
        .setPositiveButton(
            plugin.enabled ? R.string.plugins_switch_off : R.string.plugins_switch_on,
            (d, w) ->
                host.setEnabled(
                    plugin.id,
                    !plugin.enabled,
                    (value, error) -> {
                      refresh();
                      if (error != null) {
                        say(error);
                      }
                    }))
        .setNeutralButton(R.string.plugins_remove, (d, w) -> confirmRemove(plugin))
        .setNegativeButton(
            plugin.hasSettings ? R.string.plugins_settings : android.R.string.cancel,
            (d, w) -> {
              if (plugin.hasSettings) {
                ((Host) requireActivity()).showPluginSettings(plugin.id);
              }
            })
        .show();
  }

  private void confirmRemove(final PluginInfo plugin) {
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.plugins_remove)
        .setMessage(getString(R.string.plugins_remove_message, plugin.name))
        .setPositiveButton(
            R.string.plugins_remove,
            (d, w) ->
                host.uninstall(
                    plugin.id,
                    (value, error) -> {
                      refresh();
                      if (error != null) {
                        say(error);
                      }
                    }))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }
}
