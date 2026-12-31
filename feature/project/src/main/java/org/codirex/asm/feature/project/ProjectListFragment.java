package org.codirex.asm.feature.project;

import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.PopupMenu;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import dagger.hilt.android.AndroidEntryPoint;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.codirex.asm.core.preferences.AsmSettings;
import org.codirex.asm.domain.project.Project;
import org.codirex.asm.feature.project.databinding.FragmentProjectListBinding;
import org.codirex.asm.feature.project.databinding.SheetAddProjectBinding;

/**
 * The home screen: the projects with a search, a quick start (new project, or bring one in by clone
 * or archive) and the bottom navigation to the toolchain and the settings. A long press offers to
 * export a project as a zip archive or to delete it (ADR-0042).
 */
@AndroidEntryPoint
public final class ProjectListFragment extends Fragment {

  private static final String[] ARCHIVE_TYPES = {
    "application/zip", "application/x-zip-compressed", "application/octet-stream"
  };

  /** The longest the splash waits for the first list. */
  private static final long SPLASH_LIMIT_MILLIS = 1500;

  /** Only the first screen of a process is behind the splash. Main thread only. */
  private static boolean launched;

  private ProjectListViewModel viewModel;
  private FragmentProjectListBinding binding;
  private ProjectAdapter adapter;

  /** Whether the list was read at least once. */
  private boolean firstLoadDone;

  /** Every project, before the search narrows the list. */
  private List<Project> all = Collections.emptyList();

  /** The project the person chose to export, while the document picker is open. */
  private Project exporting;

  private final ActivityResultLauncher<String[]> importPicker =
      registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onArchivePicked);

  private final ActivityResultLauncher<String> exportPicker =
      registerForActivityResult(
          new ActivityResultContracts.CreateDocument("application/zip"), this::onExportTargetPicked);

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentProjectListBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    viewModel = new ViewModelProvider(this).get(ProjectListViewModel.class);

    adapter = new ProjectAdapter(project -> navigator().showProject(project.name()), this::showActions);
    binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.list.setAdapter(adapter);
    binding.quickNew.setOnClickListener(v -> navigator().showCreateProject());
    binding.quickImport.setOnClickListener(v -> showAddSheet());
    binding.more.setOnClickListener(this::showMore);
    binding.search.addTextChangedListener(
        new SimpleTextWatcher() {
          @Override
          public void afterTextChanged(Editable s) {
            applyFilter();
          }
        });
    binding.nav.setOnItemSelectedListener(
        item -> {
          int id = item.getItemId();
          if (id == R.id.nav_toolchain) {
            navigator().showToolchain();
            return true;
          }
          if (id == R.id.nav_settings) {
            navigator().showSettings();
            return true;
          }
          return true;
        });

    viewModel.state().observe(getViewLifecycleOwner(), this::render);

    if (!launched && savedInstanceState == null) {
      holdSplash();
    }
    launched = true;
  }

  /** Draws nothing, so the splash stays, until the first list is read or the limit passes. */
  private void holdSplash() {
    final View content = requireActivity().findViewById(android.R.id.content);
    final long deadline = SystemClock.uptimeMillis() + SPLASH_LIMIT_MILLIS;
    content
        .getViewTreeObserver()
        .addOnPreDrawListener(
            new ViewTreeObserver.OnPreDrawListener() {
              @Override
              public boolean onPreDraw() {
                if (!firstLoadDone && SystemClock.uptimeMillis() < deadline) {
                  return false;
                }
                content.getViewTreeObserver().removeOnPreDrawListener(this);
                return true;
              }
            });
  }

  @Override
  public void onStart() {
    super.onStart();
    requireActivity().setTitle(R.string.project_list_title);
    // Back from the toolchain or the settings: the projects tab is the one that is on.
    binding.nav.getMenu().findItem(R.id.nav_projects).setChecked(true);
    // Also covers coming back from the create screen: the list is always fresh when shown.
    viewModel.refresh();
  }

  @Override
  public void onDestroyView() {
    binding = null;
    adapter = null;
    super.onDestroyView();
  }

  private void render(ProjectListState state) {
    if (!state.isLoading()) {
      firstLoadDone = true;
    }
    all = state.projects();
    applyFilter();
    binding.progress.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
    if (state.error() != null) {
      Snackbar.make(binding.getRoot(), ErrorTexts.reason(state.error()), Snackbar.LENGTH_LONG).show();
      viewModel.errorHandled();
    }
    if (state.notice() != 0) {
      Snackbar.make(
              binding.getRoot(), getString(state.notice(), state.noticeArgument()), Snackbar.LENGTH_LONG)
          .show();
      viewModel.noticeHandled();
    }
  }

  /** Shows the projects whose name has the typed text in it. */
  private void applyFilter() {
    if (binding == null || adapter == null) {
      return;
    }
    String query = binding.search.getText().toString().trim().toLowerCase(Locale.ROOT);
    List<Project> shown = new ArrayList<>();
    for (Project project : all) {
      if (query.isEmpty() || project.name().value().toLowerCase(Locale.ROOT).contains(query)) {
        shown.add(project);
      }
    }
    adapter.submitList(shown);
    boolean loading = binding.progress.getVisibility() == View.VISIBLE;
    if (shown.isEmpty() && !loading) {
      binding.empty.setText(
          all.isEmpty()
              ? getString(R.string.project_list_empty)
              : getString(R.string.home_no_match, binding.search.getText().toString().trim()));
      binding.empty.setVisibility(View.VISIBLE);
    } else {
      binding.empty.setVisibility(View.GONE);
    }
  }

  /** The menu of the screens that are not on the bottom navigation. */
  private void showMore(View anchor) {
    PopupMenu menu = new PopupMenu(requireContext(), anchor);
    menu.inflate(R.menu.menu_home_more);
    menu.setOnMenuItemClickListener(
        item -> {
          int id = item.getItemId();
          if (id == R.id.more_templates) {
            navigator().showTemplates();
          } else if (id == R.id.more_sdk) {
            navigator().showSdk();
          } else if (id == R.id.more_environment) {
            navigator().showEnvironment();
          } else {
            return false;
          }
          return true;
        });
    menu.show();
  }

  /** The sheet "Add a project": new, clone or an archive. */
  private void showAddSheet() {
    final BottomSheetDialog sheet = new BottomSheetDialog(requireContext());
    SheetAddProjectBinding content = SheetAddProjectBinding.inflate(getLayoutInflater());
    content.addNew.setOnClickListener(
        v -> {
          sheet.dismiss();
          navigator().showCreateProject();
        });
    content.addClone.setOnClickListener(
        v -> {
          sheet.dismiss();
          navigator().showCloneProject();
        });
    content.addZip.setOnClickListener(
        v -> {
          sheet.dismiss();
          importPicker.launch(ARCHIVE_TYPES);
        });
    sheet.setContentView(content.getRoot());
    sheet.show();
  }

  /** The long-press menu of a project. */
  private void showActions(final Project project) {
    String[] items = {
      getString(R.string.project_actions_export), getString(R.string.project_actions_delete)
    };
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(project.name().value())
        .setItems(
            items,
            (dialog, which) -> {
              if (which == 0) {
                exporting = project;
                exportPicker.launch(project.name().value() + ".zip");
              } else {
                confirmDelete(project);
              }
            })
        .show();
  }

  private void onExportTargetPicked(@Nullable Uri target) {
    Project project = exporting;
    exporting = null;
    if (target == null || project == null || viewModel == null) {
      return;
    }
    viewModel.exportProject(
        project,
        requireContext().getApplicationContext().getContentResolver(),
        target,
        AsmSettings.exportIncludesBuildOutput(requireContext()));
  }

  private void onArchivePicked(@Nullable Uri source) {
    if (source == null || viewModel == null) {
      return;
    }
    viewModel.importProject(
        requireContext().getApplicationContext().getContentResolver(), source, displayName(source));
  }

  /** The file name of a picked document, which names the new project. */
  private String displayName(Uri uri) {
    try (Cursor cursor =
        requireContext()
            .getContentResolver()
            .query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
      if (cursor != null && cursor.moveToFirst() && cursor.getString(0) != null) {
        return cursor.getString(0);
      }
    } catch (RuntimeException unavailable) {
      // Not every provider answers; the last path segment is a fine fallback.
    }
    String last = uri.getLastPathSegment();
    return last == null ? "" : last;
  }

  private void confirmDelete(Project project) {
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.project_delete_title)
        .setMessage(getString(R.string.project_delete_message, project.name().value()))
        .setPositiveButton(R.string.project_delete_confirm, (dialog, which) -> viewModel.delete(project))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private ProjectNavigator navigator() {
    return (ProjectNavigator) requireActivity();
  }
}
