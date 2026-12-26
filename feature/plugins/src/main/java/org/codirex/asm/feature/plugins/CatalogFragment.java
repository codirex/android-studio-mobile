package org.codirex.asm.feature.plugins;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import java.util.List;
import org.codirex.asm.feature.plugins.databinding.FragmentCatalogBinding;

/**
 * The plugin catalog (ADR-0049): what a GitHub index offers. Tapping a plugin downloads it, checks
 * the checksum, and hands the file to the plugins screen, which shows what it asks for and installs
 * it only after a yes.
 */
public final class CatalogFragment extends Fragment {

  /** Fragment-result key the plugins screen listens to; the bundle carries {@link #FILE}. */
  public static final String RESULT = "plugin_catalog_download";

  public static final String FILE = "file";

  private FragmentCatalogBinding binding;
  private CatalogAdapter adapter;
  private CatalogHost host;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentCatalogBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    host = ((PluginsFragment.Host) requireActivity()).catalogHost();
    adapter = new CatalogAdapter(this::download);
    binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.list.setAdapter(adapter);
    binding.change.setOnClickListener(v -> changeAddress());
    binding.retry.setOnClickListener(v -> load());
    showAddress();
    load();
  }

  @Override
  public void onStart() {
    super.onStart();
    requireActivity().setTitle(R.string.catalog_title);
  }

  @Override
  public void onDestroyView() {
    host.cancelDownload();
    binding = null;
    super.onDestroyView();
  }

  private void showAddress() {
    binding.address.setText(host.address());
  }

  private void load() {
    binding.progress.setIndeterminate(true);
    binding.progress.setVisibility(View.VISIBLE);
    binding.message.setVisibility(View.GONE);
    binding.retry.setVisibility(View.GONE);
    host.load(
        (items, error) -> {
          if (binding == null) {
            return;
          }
          binding.progress.setVisibility(View.GONE);
          if (items == null) {
            adapter.submit(java.util.Collections.<CatalogItem>emptyList());
            binding.message.setText(getString(R.string.catalog_error, error));
            binding.message.setVisibility(View.VISIBLE);
            binding.retry.setVisibility(View.VISIBLE);
            return;
          }
          show(items);
        });
  }

  private void show(List<CatalogItem> items) {
    adapter.submit(items);
    if (items.isEmpty()) {
      binding.message.setText(R.string.catalog_empty);
      binding.message.setVisibility(View.VISIBLE);
    }
  }

  private void download(final CatalogItem item) {
    if (binding.progress.getVisibility() == View.VISIBLE) {
      return; // one thing at a time
    }
    binding.list.setEnabled(false);
    binding.progress.setVisibility(View.VISIBLE);
    binding.progress.setIndeterminate(true);
    host.download(
        item,
        (received, total) -> {
          if (binding == null || total <= 0) {
            return;
          }
          binding.progress.setIndeterminate(false);
          binding.progress.setProgressCompat((int) (received * 100 / total), true);
        },
        (file, error) -> {
          if (binding == null) {
            return;
          }
          binding.progress.setVisibility(View.GONE);
          binding.list.setEnabled(true);
          if (file == null) {
            Snackbar.make(binding.getRoot(), getString(R.string.catalog_download_failed, error), Snackbar.LENGTH_LONG)
                .show();
            return;
          }
          Bundle result = new Bundle();
          result.putString(FILE, file.toString());
          getParentFragmentManager().setFragmentResult(RESULT, result);
          getParentFragmentManager().popBackStack();
        });
  }

  private void changeAddress() {
    final EditText input = new EditText(requireContext());
    input.setText(host.address());
    input.setSingleLine(true);
    input.setSelection(input.getText().length());
    int pad = Math.round(20 * getResources().getDisplayMetrics().density);
    android.widget.FrameLayout frame = new android.widget.FrameLayout(requireContext());
    frame.setPadding(pad, pad / 2, pad, 0);
    frame.addView(input);
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.catalog_change_title)
        .setMessage(R.string.catalog_change_message)
        .setView(frame)
        .setPositiveButton(
            android.R.string.ok,
            (d, w) -> {
              if (host.setAddress(input.getText().toString().trim())) {
                showAddress();
                load();
              } else {
                Snackbar.make(binding.getRoot(), R.string.catalog_change_bad, Snackbar.LENGTH_LONG).show();
              }
            })
        .setNeutralButton(
            R.string.catalog_change_reset,
            (d, w) -> {
              host.resetAddress();
              showAddress();
              load();
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }
}
