package org.codirex.asm.feature.onboarding;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import org.codirex.asm.core.preferences.AsmSettings;
import org.codirex.asm.domain.setup.SetupOptions;
import org.codirex.asm.domain.setup.SetupPlan;
import org.codirex.asm.domain.setup.SetupProgress;
import org.codirex.asm.domain.setup.SetupStep;
import org.codirex.asm.feature.onboarding.databinding.FragmentOnboardingBinding;
import org.codirex.asm.feature.onboarding.databinding.OnbDoneBinding;
import org.codirex.asm.feature.onboarding.databinding.OnbFeatureBinding;
import org.codirex.asm.feature.onboarding.databinding.OnbOptionsBinding;
import org.codirex.asm.feature.onboarding.databinding.OnbPermissionsBinding;
import org.codirex.asm.feature.onboarding.databinding.OnbProgressBinding;
import org.codirex.asm.feature.onboarding.databinding.OnbRowBinding;
import org.codirex.asm.feature.onboarding.databinding.OnbStepBinding;
import org.codirex.asm.feature.onboarding.databinding.OnbWelcomeBinding;

/**
 * The first-run flow (ADR-0043): welcome, permissions, the choices for the one setup script, its
 * progress and the end. One fragment shows the five pages in turn; the page and the running setup
 * live in the activity-wide {@link OnboardingViewModel}.
 */
public final class OnboardingFragment extends Fragment {

  private static final int PAGES = 5;
  private static final int P_WELCOME = 0;
  private static final int P_PERMISSIONS = 1;
  private static final int P_OPTIONS = 2;
  private static final int P_PROGRESS = 3;

  private static final String[] GRADLE_VERSIONS = {"9.3.1", "9.2.1", "8.14.3"};
  private static final int[] SDK_PLATFORMS = {35, 36, 37};
  private static final int REQUEST_STORAGE = 11;

  private OnboardingViewModel viewModel;
  private FragmentOnboardingBinding binding;
  private OnbProgressBinding progress;
  private final List<Permission> permissionRows = new ArrayList<>();
  private boolean permissionsShown;
  private int shown = -1;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentOnboardingBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    viewModel = new ViewModelProvider(requireActivity()).get(OnboardingViewModel.class);
    binding.skip.setOnClickListener(v -> finish());
    viewModel.page().observe(getViewLifecycleOwner(), this::show);
    viewModel.state().observe(getViewLifecycleOwner(), this::renderProgress);
  }

  @Override
  public void onResume() {
    super.onResume();
    // Back from a system settings screen: the answer may have changed.
    if (permissionsShown) {
      refreshPermissions();
    }
  }

  @Override
  public void onDestroyView() {
    binding = null;
    progress = null;
    permissionsShown = false;
    shown = -1;
    super.onDestroyView();
  }

  private OnboardingNavigator navigator() {
    return (OnboardingNavigator) requireActivity();
  }

  private void finish() {
    AsmSettings.setOnboardingDone(requireContext(), true);
    navigator().onOnboardingFinished();
  }

  private void show(int page) {
    if (binding == null || page == shown) {
      return;
    }
    shown = page;
    permissionsShown = false;
    progress = null;
    binding.page.removeAllViews();
    binding.skip.setVisibility(page <= P_OPTIONS ? View.VISIBLE : View.GONE);
    drawDots(page);
    LayoutInflater inflater = LayoutInflater.from(requireContext());
    switch (page) {
      case P_WELCOME:
        welcome(OnbWelcomeBinding.inflate(inflater, binding.page, true));
        break;
      case P_PERMISSIONS:
        permissions(OnbPermissionsBinding.inflate(inflater, binding.page, true));
        break;
      case P_OPTIONS:
        options(OnbOptionsBinding.inflate(inflater, binding.page, true));
        break;
      case P_PROGRESS:
        progress = OnbProgressBinding.inflate(inflater, binding.page, true);
        progress.background.setOnClickListener(v -> finish());
        progress.retry.setOnClickListener(v -> viewModel.retry());
        viewModel.start();
        renderProgress(viewModel.state().getValue());
        break;
      default:
        done(OnbDoneBinding.inflate(inflater, binding.page, true));
        break;
    }
  }

  private void drawDots(int page) {
    binding.dots.removeAllViews();
    float density = getResources().getDisplayMetrics().density;
    for (int i = 0; i < PAGES; i++) {
      View dot = new View(requireContext());
      LinearLayout.LayoutParams params =
          new LinearLayout.LayoutParams((int) ((i == page ? 22 : 6) * density), (int) (6 * density));
      params.setMarginEnd((int) (6 * density));
      dot.setLayoutParams(params);
      dot.setBackgroundResource(R.drawable.bg_onb_dot);
      dot.setBackgroundTintList(
          ColorStateList.valueOf(
              MaterialColors.getColor(
                  dot,
                  i == page
                      ? android.R.attr.colorPrimary
                      : com.google.android.material.R.attr.colorOutlineVariant)));
      binding.dots.addView(dot);
    }
  }

  // ---- welcome ----------------------------------------------------------------------------

  private void welcome(OnbWelcomeBinding page) {
    feature(
        page.featureCode,
        R.drawable.ic_onb_code,
        R.string.onb_feature_code,
        R.string.onb_feature_code_body);
    feature(
        page.featureBuild,
        R.drawable.ic_onb_build,
        R.string.onb_feature_build,
        R.string.onb_feature_build_body);
    feature(
        page.featureTerminal,
        R.drawable.ic_onb_terminal,
        R.string.onb_feature_terminal,
        R.string.onb_feature_terminal_body);
    page.next.setOnClickListener(v -> viewModel.goTo(P_PERMISSIONS));
  }

  private void feature(OnbFeatureBinding row, int icon, int title, int body) {
    row.icon.setImageResource(icon);
    row.title.setText(title);
    row.body.setText(body);
  }

  // ---- permissions -------------------------------------------------------------------------

  /** One permission: what it is for, whether it is granted, and how to ask. */
  private static final class Permission {
    final int icon;
    final int title;
    final int body;
    final BooleanSupplier granted;
    final Runnable ask;
    OnbRowBinding row;

    Permission(int icon, int title, int body, BooleanSupplier granted, Runnable ask) {
      this.icon = icon;
      this.title = title;
      this.body = body;
      this.granted = granted;
      this.ask = ask;
    }
  }

  private void permissions(OnbPermissionsBinding page) {
    permissionsShown = true;
    permissionRows.clear();
    final Context context = requireContext();
    final String packageName = context.getPackageName();
    final Uri self = Uri.parse("package:" + packageName);
    permissionRows.add(
        new Permission(
            R.drawable.ic_onb_bell,
            R.string.onb_perm_notifications,
            R.string.onb_perm_notifications_body,
            () -> NotificationManagerCompat.from(context).areNotificationsEnabled(),
            () -> {
              Intent intent =
                  Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                      ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                          .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                      : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, self);
              open(intent);
            }));
    permissionRows.add(
        new Permission(
            R.drawable.ic_onb_download,
            R.string.onb_perm_install,
            R.string.onb_perm_install_body,
            () ->
                Build.VERSION.SDK_INT < Build.VERSION_CODES.O
                    || context.getPackageManager().canRequestPackageInstalls(),
            () -> open(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, self))));
    permissionRows.add(
        new Permission(
            R.drawable.ic_onb_battery,
            R.string.onb_perm_battery,
            R.string.onb_perm_battery_body,
            () ->
                Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                    || ((PowerManager) context.getSystemService(Context.POWER_SERVICE))
                        .isIgnoringBatteryOptimizations(packageName),
            () -> open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, self))));
    permissionRows.add(
        new Permission(
            R.drawable.ic_onb_folder,
            R.string.onb_perm_files,
            R.string.onb_perm_files_body,
            () ->
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                    ? Environment.isExternalStorageManager()
                    : ContextCompat.checkSelfPermission(
                            context, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        == PackageManager.PERMISSION_GRANTED,
            () -> {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                open(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, self));
              } else {
                ActivityCompat.requestPermissions(
                    requireActivity(),
                    new String[] {Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQUEST_STORAGE);
              }
            }));
    LayoutInflater inflater = LayoutInflater.from(context);
    for (Permission permission : permissionRows) {
      OnbRowBinding row = OnbRowBinding.inflate(inflater, page.rows, false);
      row.getRoot().setBackgroundResource(R.drawable.bg_onb_card);
      row.icon.setImageResource(permission.icon);
      row.title.setText(permission.title);
      row.body.setText(permission.body);
      row.action.setOnClickListener(v -> permission.ask.run());
      permission.row = row;
      page.rows.addView(row.getRoot());
    }
    refreshPermissions();
    page.next.setOnClickListener(v -> viewModel.goTo(P_OPTIONS));
  }

  private void refreshPermissions() {
    for (Permission permission : permissionRows) {
      boolean granted = permission.granted.getAsBoolean();
      permission.row.action.setText(granted ? R.string.onb_allowed : R.string.onb_allow);
      permission.row.action.setEnabled(!granted);
    }
  }

  private void open(Intent intent) {
    try {
      startActivity(intent);
    } catch (RuntimeException e) {
      // A device without that settings screen: the person can allow it in the app's details.
      try {
        startActivity(
            new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + requireContext().getPackageName())));
      } catch (RuntimeException ignored) {
        // Nothing more to offer; the permission is optional.
      }
    }
  }

  // ---- options -----------------------------------------------------------------------------

  private void options(OnbOptionsBinding page) {
    SetupOptions current = viewModel.options();
    chips(page.jdk, new String[] {"21", "17"}, String.valueOf(current.jdk()), true);
    chips(page.gradle, GRADLE_VERSIONS, current.gradleVersion(), false);
    String[] platforms = new String[SDK_PLATFORMS.length];
    for (int i = 0; i < platforms.length; i++) {
      platforms[i] = String.valueOf(SDK_PLATFORMS[i]);
    }
    chips(page.sdk, platforms, String.valueOf(current.sdkPlatform()), false);
    page.nativeTools.setChecked(current.nativeTools());
    page.servers.setChecked(current.languageServers());
    page.formatters.setChecked(current.formatters());
    Runnable changed = () -> optionsChanged(page);
    page.jdk.setOnCheckedStateChangeListener((group, ids) -> changed.run());
    page.gradle.setOnCheckedStateChangeListener((group, ids) -> changed.run());
    page.sdk.setOnCheckedStateChangeListener((group, ids) -> changed.run());
    page.nativeTools.setOnCheckedChangeListener((b, on) -> changed.run());
    page.servers.setOnCheckedChangeListener((b, on) -> changed.run());
    page.formatters.setOnCheckedChangeListener((b, on) -> changed.run());
    page.install.setOnClickListener(v -> confirmAndInstall(page));
    page.later.setOnClickListener(v -> finish());
    optionsChanged(page);
  }

  private void chips(ChipGroup group, String[] labels, String selected, boolean recommendFirst) {
    group.removeAllViews();
    for (int i = 0; i < labels.length; i++) {
      Chip chip = (Chip) getLayoutInflater().inflate(R.layout.onb_chip, group, false);
      chip.setText(
          recommendFirst && i == 0
              ? labels[i] + "  " + getString(R.string.onb_recommended)
              : labels[i]);
      chip.setTag(labels[i]);
      chip.setCheckable(true);
      chip.setId(View.generateViewId());
      chip.setChecked(labels[i].equals(selected));
      group.addView(chip);
    }
  }

  @Nullable
  private String selected(ChipGroup group) {
    Chip chip = group.findViewById(group.getCheckedChipId());
    return chip == null ? null : (String) chip.getTag();
  }

  private void optionsChanged(OnbOptionsBinding page) {
    String jdk = selected(page.jdk);
    String gradle = selected(page.gradle);
    String platform = selected(page.sdk);
    if (jdk == null || gradle == null || platform == null) {
      return;
    }
    int sdk = Integer.parseInt(platform);
    SetupOptions options =
        SetupOptions.recommended()
            .withJdk(Integer.parseInt(jdk))
            .withGradle(gradle)
            .withSdk(sdk, sdk >= 36 ? "36.0.0" : "35.0.0")
            .withNative(page.nativeTools.isChecked())
            .withLanguageServers(page.servers.isChecked())
            .withFormatters(page.formatters.isChecked());
    viewModel.setOptions(options);
    int megabytes = SetupPlan.of(options).megabytes();
    String size =
        megabytes >= 1000
            ? String.format(Locale.US, "%.1f GB", megabytes / 1000f)
            : megabytes + " MB";
    page.estimate.setText(getString(R.string.onb_estimate, size));
    page.install.setText(getString(R.string.onb_install, size));
  }

  private void confirmAndInstall(OnbOptionsBinding page) {
    ConnectivityManager connectivity =
        (ConnectivityManager) requireContext().getSystemService(Context.CONNECTIVITY_SERVICE);
    boolean metered = connectivity != null && connectivity.isActiveNetworkMetered();
    if (page.wifiOnly.isChecked() && metered) {
      new MaterialAlertDialogBuilder(requireContext())
          .setTitle(R.string.onb_metered_title)
          .setMessage(R.string.onb_metered_body)
          .setNegativeButton(android.R.string.cancel, null)
          .setPositiveButton(R.string.onb_continue, (d, w) -> askLicence())
          .show();
    } else {
      askLicence();
    }
  }

  private void askLicence() {
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.onb_licence_title)
        .setMessage(R.string.onb_licence_body)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(R.string.onb_licence_accept, (d, w) -> viewModel.goTo(P_PROGRESS))
        .show();
  }

  // ---- progress ----------------------------------------------------------------------------

  private void renderProgress(@Nullable OnboardingState state) {
    if (progress == null || state == null) {
      return;
    }
    SetupProgress steps = state.progress();
    int total = steps.steps() + 1;
    boolean userlandReady = state.userland() == OnboardingState.Userland.READY;
    int done = steps.doneCount() + (userlandReady ? 1 : 0);
    progress.headline.setText(
        state.hasFailed()
            ? R.string.onb_progress_failed
            : steps.finished() ? R.string.onb_progress_finished : R.string.onb_progress_title);
    progress.counter.setText(getString(R.string.onb_counter, Math.min(done + 1, total), total));
    progress.percent.setText(getString(R.string.onb_percent, done * 100 / total));
    progress.bar.setProgressCompat(done * 100 / total, true);
    progress.steps.removeAllViews();
    LayoutInflater inflater = LayoutInflater.from(requireContext());
    addStep(
        inflater,
        getString(R.string.onb_step_userland),
        userlandReady
            ? SetupProgress.State.DONE
            : state.userland() == OnboardingState.Userland.INSTALLING
                ? SetupProgress.State.RUNNING
                : SetupProgress.State.WAITING,
        state.userland() == OnboardingState.Userland.INSTALLING && state.userlandPercent() >= 0
            ? state.userlandPercent() + " %"
            : "");
    List<SetupStep> list = state.plan().steps();
    for (int i = 0; i < list.size(); i++) {
      addStep(inflater, list.get(i).title(), steps.state(i), list.get(i).megabytes() + " MB");
    }
    hideLastDivider(progress.steps);
    progress.log.setBackgroundResource(R.drawable.bg_onb_card);
    StringBuilder text = new StringBuilder();
    for (String line : state.log()) {
      text.append(line).append('\n');
    }
    if (!state.error().isEmpty()) {
      text.append(state.error());
    }
    progress.log.setText(text.toString().trim());
    progress.retry.setVisibility(state.hasFailed() ? View.VISIBLE : View.GONE);
    progress.background.setVisibility(state.isFinished() ? View.GONE : View.VISIBLE);
    if (state.isFinished() && Integer.valueOf(P_PROGRESS).equals(viewModel.page().getValue())) {
      viewModel.goTo(P_PROGRESS + 1);
    }
  }

  private void addStep(
      LayoutInflater inflater, String title, SetupProgress.State state, String detail) {
    OnbStepBinding row = OnbStepBinding.inflate(inflater, progress.steps, false);
    int icon;
    int tint;
    switch (state) {
      case DONE:
        icon = R.drawable.ic_onb_check;
        tint = android.R.attr.colorPrimary;
        break;
      case RUNNING:
        icon = R.drawable.ic_onb_refresh;
        tint = android.R.attr.colorPrimary;
        break;
      case FAILED:
        icon = R.drawable.ic_onb_close;
        tint = com.google.android.material.R.attr.colorError;
        break;
      default:
        icon = R.drawable.ic_onb_circle;
        tint = com.google.android.material.R.attr.colorOutline;
        break;
    }
    row.icon.setImageResource(icon);
    ImageViewCompat.setImageTintList(
        row.icon, ColorStateList.valueOf(MaterialColors.getColor(row.icon, tint)));
    row.title.setText(title);
    row.body.setText(detail);
    row.body.setVisibility(detail.isEmpty() ? View.GONE : View.VISIBLE);
    progress.steps.addView(row.getRoot());
  }

  private static void hideLastDivider(LinearLayout list) {
    int count = list.getChildCount();
    if (count > 0) {
      list.getChildAt(count - 1).findViewById(R.id.divider).setVisibility(View.GONE);
    }
  }

  // ---- done --------------------------------------------------------------------------------

  private void done(OnbDoneBinding page) {
    AsmSettings.setOnboardingDone(requireContext(), true);
    OnboardingState state = viewModel.state().getValue();
    if (state != null) {
      for (SetupStep step : state.plan().steps()) {
        OnbStepBinding row = OnbStepBinding.inflate(getLayoutInflater(), page.summary, false);
        row.title.setText(step.title());
        row.body.setVisibility(View.GONE);
        ImageViewCompat.setImageTintList(
            row.icon,
            ColorStateList.valueOf(MaterialColors.getColor(row.icon, android.R.attr.colorPrimary)));
        page.summary.addView(row.getRoot());
      }
      hideLastDivider(page.summary);
    }
    page.create.setOnClickListener(v -> navigator().onOnboardingCreateProject());
    page.settings.setOnClickListener(v -> navigator().onOnboardingOpenSettings());
  }
}
