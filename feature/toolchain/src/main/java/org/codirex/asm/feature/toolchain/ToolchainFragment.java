package org.codirex.asm.feature.toolchain;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.snackbar.Snackbar;
import dagger.hilt.android.AndroidEntryPoint;
import java.io.File;
import org.codirex.asm.domain.toolchain.JdkStatus;
import org.codirex.asm.feature.toolchain.databinding.FragmentToolchainBinding;

/** The toolchain screen: the JDKs the IDE offers, whether each is installed, and how to install. */
@AndroidEntryPoint
public final class ToolchainFragment extends Fragment {

  /** The package of the userland that holds aapt2 (it is a subpackage of aapt). */
  private static final String AAPT2_PACKAGE = "aapt2";

  private static final String GRADLE_PACKAGE = "gradle";
  private static final String JDTLS_PACKAGE = "jdtls";

  /** The tools besides the JDKs: Gradle, the Java language server, aapt2 and the SDK. */
  private static final int OTHER_TOOLS = 4;

  private ToolchainViewModel viewModel;
  private int jdkReady;
  private int jdkTotal;
  private int toolsReady;
  private FragmentToolchainBinding binding;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentToolchainBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    viewModel = new ViewModelProvider(this).get(ToolchainViewModel.class);
    JdkAdapter adapter =
        new JdkAdapter(status -> navigator().installPackage(status.offer().packageName()));
    binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.list.setAdapter(adapter);
    binding.aapt2Row.name.setText(R.string.aapt2_name);
    binding.aapt2Row.install.setOnClickListener(v -> navigator().installPackage(AAPT2_PACKAGE));
    binding.gradleRow.name.setText(R.string.gradle_name);
    binding.gradleRow.install.setOnClickListener(v -> navigator().installPackage(GRADLE_PACKAGE));
    binding.serverRow.name.setText(R.string.jdtls_name);
    binding.serverRow.install.setOnClickListener(v -> navigator().installPackage(JDTLS_PACKAGE));
    binding.sdkRow.name.setText(R.string.sdk_name);
    binding.sdkRow.install.setOnClickListener(v -> navigator().showSdk());
    viewModel.state().observe(getViewLifecycleOwner(), state -> render(adapter, state));
  }

  @Override
  public void onStart() {
    super.onStart();
    requireActivity().setTitle(R.string.toolchain_title);
    // Also covers coming back from the terminal that installed something: always fresh when shown.
    viewModel.refresh();
    showTools();
  }

  @Override
  public void onDestroyView() {
    binding = null;
    super.onDestroyView();
  }

  /** Looks at the userland and the SDK folder for each tool that is not a JDK. */
  private void showTools() {
    if (binding == null) {
      return;
    }
    File files = requireContext().getFilesDir();
    int ready = 0;

    File aapt2 = new File(files, "usr/bin/aapt2");
    boolean aapt2Installed = aapt2.exists();
    binding.aapt2Row.details.setText(
        aapt2Installed
            ? getString(R.string.aapt2_installed, aapt2.getAbsolutePath())
            : getString(R.string.aapt2_hint));
    ToolRows.showState(binding.aapt2Row, aapt2Installed);
    ready += aapt2Installed ? 1 : 0;

    File gradle = new File(files, "usr/bin/gradle");
    boolean gradleInstalled = gradle.exists();
    binding.gradleRow.details.setText(
        gradleInstalled
            ? getString(R.string.tool_installed_at, gradle.getAbsolutePath())
            : getString(R.string.gradle_hint));
    ToolRows.showState(binding.gradleRow, gradleInstalled);
    ready += gradleInstalled ? 1 : 0;

    File jdtls = new File(files, "usr/bin/jdtls");
    boolean serverInstalled = jdtls.exists();
    binding.serverRow.details.setText(
        serverInstalled
            ? getString(R.string.tool_installed_at, jdtls.getAbsolutePath())
            : getString(R.string.jdtls_hint));
    ToolRows.showState(binding.serverRow, serverInstalled);
    ready += serverInstalled ? 1 : 0;

    String sdk = ToolRows.sdkSummary(new File(files, "sdk"));
    boolean sdkInstalled = !sdk.isEmpty();
    binding.sdkRow.details.setText(sdkInstalled ? sdk : getString(R.string.sdk_hint));
    ToolRows.showState(binding.sdkRow, sdkInstalled);
    ready += sdkInstalled ? 1 : 0;

    toolsReady = ready;
    showReadiness();
  }

  /** "3 of 5 ready", the bar under it, and the hint: the intro, or that all is installed. */
  private void showReadiness() {
    if (binding == null) {
      return;
    }
    int total = jdkTotal + OTHER_TOOLS;
    int ready = jdkReady + toolsReady;
    binding.readyTitle.setText(getString(R.string.toolchain_ready_count, ready, total));
    binding.readyProgress.setProgress(ready * 100 / total);
    binding.readyHint.setText(
        ready == total ? R.string.toolchain_all_ready : R.string.toolchain_intro);
  }

  private void render(JdkAdapter adapter, ToolchainState state) {
    adapter.submitList(state.jdks());
    int ready = 0;
    for (JdkStatus jdk : state.jdks()) {
      if (jdk.isInstalled()) {
        ready++;
      }
    }
    jdkReady = ready;
    jdkTotal = state.jdks().size();
    showReadiness();
    binding.progress.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
    if (state.hasFailed()) {
      Snackbar.make(binding.getRoot(), R.string.toolchain_failed, Snackbar.LENGTH_LONG).show();
      viewModel.failureHandled();
    }
  }

  private ToolchainNavigator navigator() {
    return (ToolchainNavigator) requireActivity();
  }
}
