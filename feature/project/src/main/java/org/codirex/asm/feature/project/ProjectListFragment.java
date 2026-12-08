package org.codirex.asm.feature.project;

import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import dagger.hilt.android.AndroidEntryPoint;
import org.codirex.asm.core.preferences.AsmSettings;
import org.codirex.asm.domain.project.Project;
import org.codirex.asm.feature.project.databinding.FragmentProjectListBinding;

/**
 * The list of projects, with a button to create one. A long press offers to export a project as a
 * zip archive or to delete it; "Import project" in the menu creates one from an archive (ADR-0042).
 */
@AndroidEntryPoint
public final class ProjectListFragment extends Fragment {

  private static final String[] ARCHIVE_TYPES = {
    "application/zip", "application/x-zip-compressed", "application/octet-stream"
  };

  private ProjectListViewModel viewModel;
  private FragmentProjectListBinding binding;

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

    ProjectAdapter adapter =
        new ProjectAdapter(project -> navigator().showProject(project.name()), this::showActions);
    binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.list.setAdapter(adapter);
    binding.newProject.setOnClickListener(v -> navigator().showCreateProject());

    viewModel.state().observe(getViewLifecycleOwner(), state -> render(adapter, state));

    requireActivity()
        .addMenuProvider(
            new MenuProvider() {
              @Override
              public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater menuInflater) {
                MenuItem item =
                    menu.add(Menu.NONE, R.id.action_import_project, 10, R.string.project_import);
                item.setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
                menu.add(Menu.NONE, R.id.action_clone_project, 11, R.string.project_clone)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
              }

              @Override
              public boolean onMenuItemSelected(@NonNull MenuItem item) {
                if (item.getItemId() == R.id.action_clone_project) {
                  navigator().showCloneProject();
                  return true;
                }
                if (item.getItemId() == R.id.action_import_project) {
                  importPicker.launch(ARCHIVE_TYPES);
                  return true;
                }
                return false;
              }
            },
            getViewLifecycleOwner(),
            Lifecycle.State.RESUMED);
  }

  @Override
  public void onStart() {
    super.onStart();
    requireActivity().setTitle(R.string.project_list_title);
    // Also covers coming back from the create screen: the list is always fresh when shown.
    viewModel.refresh();
  }

  @Override
  public void onDestroyView() {
    binding = null;
    super.onDestroyView();
  }

  private void render(ProjectAdapter adapter, ProjectListState state) {
    adapter.submitList(state.projects());
    binding.progress.setVisibility(state.isLoading() ? View.VISIBLE : View.GONE);
    binding.empty.setVisibility(
        !state.isLoading() && state.projects().isEmpty() ? View.VISIBLE : View.GONE);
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
