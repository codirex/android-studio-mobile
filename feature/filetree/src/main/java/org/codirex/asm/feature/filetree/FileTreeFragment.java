package org.codirex.asm.feature.filetree;

import android.os.Bundle;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import dagger.hilt.android.AndroidEntryPoint;
import java.io.File;
import java.util.Locale;
import java.util.List;
import java.util.function.Consumer;
import org.codirex.asm.domain.filetree.EntryNames;
import org.codirex.asm.domain.filetree.FileTree;
import org.codirex.asm.domain.filetree.TreeNode;
import org.codirex.asm.domain.project.ProjectName;
import org.codirex.asm.feature.filetree.databinding.DialogEntryNameBinding;
import org.codirex.asm.feature.filetree.databinding.FragmentFileTreeBinding;

/**
 * The files of one project as a tree. Folders open and close on tap; a tapped file is reported.
 * A long press offers new file, new folder, rename, move and delete; two buttons create at the
 * project root.
 */
@AndroidEntryPoint
public final class FileTreeFragment extends Fragment {

  private static final int MENU_NEW_FILE = 1;
  private static final int MENU_NEW_FOLDER = 2;
  private static final int MENU_RENAME = 3;
  private static final int MENU_DELETE = 4;
  private static final int MENU_MOVE = 5;

  private FileTreeViewModel viewModel;
  private FragmentFileTreeBinding binding;
  private ProjectName project;

  /** Creates the screen for {@code project}. */
  public static FileTreeFragment newInstance(ProjectName project) {
    Bundle arguments = new Bundle();
    arguments.putString(FileTreeViewModel.ARG_PROJECT, project.value());
    FileTreeFragment fragment = new FileTreeFragment();
    fragment.setArguments(arguments);
    return fragment;
  }

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater,
      @Nullable ViewGroup container,
      @Nullable Bundle savedInstanceState) {
    binding = FragmentFileTreeBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    project = ProjectName.of(requireArguments().getString(FileTreeViewModel.ARG_PROJECT));
    viewModel = new ViewModelProvider(this).get(FileTreeViewModel.class);

    File root = new File(requireContext().getFilesDir(), "projects/" + project.value());
    FileTreeAdapter adapter =
        new FileTreeAdapter(requireContext(), root, this::onRowClicked, this::showMenu);
    binding.list.setLayoutManager(new LinearLayoutManager(requireContext()));
    binding.list.setAdapter(adapter);

    binding.newFile.setOnClickListener(v -> showNewEntryDialog(FileTree.ROOT, false));
    binding.newFolder.setOnClickListener(v -> showNewEntryDialog(FileTree.ROOT, true));

    viewModel.state().observe(getViewLifecycleOwner(), state -> render(adapter, state));
    viewModel.moveOffers().observe(getViewLifecycleOwner(), this::showMoveOffer);
  }

  @Override
  public void onStart() {
    super.onStart();
    requireActivity().setTitle(project.value());
    // Also covers coming back from another screen: the tree is always fresh when shown.
    viewModel.refresh();
  }

  @Override
  public void onDestroyView() {
    binding = null;
    super.onDestroyView();
  }

  /** Makes the list as wide as the longest name, or as the panel when that is wider. */
  private void widenList(List<FileTree.Row> rows) {
    int panel = binding.hscroll.getWidth();
    if (panel == 0) {
      binding.hscroll.post(() -> {
        if (binding != null) {
          widenList(rows);
        }
      });
      return;
    }
    int wanted = Math.max(panel, FileTreeAdapter.widestRowPx(requireContext(), rows));
    ViewGroup.LayoutParams params = binding.list.getLayoutParams();
    if (params.width != wanted) {
      params.width = wanted;
      binding.list.setLayoutParams(params);
    }
  }

  private void render(FileTreeAdapter adapter, FileTreeState state) {
    List<FileTree.Row> rows = state.tree().rows();
    adapter.submitList(rows);
    widenList(rows);
    boolean loading = state.isLoading();
    binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
    binding.empty.setVisibility(
        !loading && state.tree().isLoaded(FileTree.ROOT) && rows.isEmpty()
            ? View.VISIBLE
            : View.GONE);
    if (state.error() != null) {
      Snackbar.make(binding.getRoot(), TreeErrors.reason(state.error()), Snackbar.LENGTH_LONG)
          .show();
      viewModel.errorHandled();
    }
    TreeEvent event = state.event();
    if (event != null) {
      FileTreeNavigator navigator = (FileTreeNavigator) requireActivity();
      switch (event.type()) {
        case OPEN:
          navigator.openFile(project, event.path());
          break;
        case DELETED:
          navigator.pathDeleted(project, event.path());
          break;
        case RENAMED:
          navigator.pathRenamed(project, event.path(), event.newPath());
          break;
        default:
          break;
      }
      viewModel.eventHandled();
    }
  }

  private void onRowClicked(FileTree.Row row) {
    TreeNode node = row.node();
    if (node.isDirectory()) {
      viewModel.toggle(node);
    } else {
      File file = new File(
          requireContext().getFilesDir(), "projects/" + project.value() + "/" + node.path());
      if (isApk(file)) {
        showApkActions(file);
      } else {
        ((FileTreeNavigator) requireActivity()).openFile(project, node.path());
      }
    }
  }

  private static boolean isApk(File file) {
    return file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".apk");
  }

  private void showApkActions(File apk) {
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(apk.getName())
        .setItems(
            new CharSequence[] {
              getString(R.string.tree_apk_install),
              getString(R.string.tree_apk_share)
            },
            (dialog, which) -> {
              if (which == 0) {
                installApk(apk);
              } else if (which == 1) {
                shareApk(apk);
              }
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private Uri apkUri(File apk) {
    return FileProvider.getUriForFile(
        requireContext(), "org.codirex.asm.fileprovider", apk);
  }

  private void installApk(File apk) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        && !requireContext().getPackageManager().canRequestPackageInstalls()) {
      Intent settings = new Intent(
          Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
          Uri.parse("package:" + requireContext().getPackageName()));
      try {
        startActivity(settings);
        Snackbar.make(
            binding.getRoot(), R.string.tree_apk_allow_installs, Snackbar.LENGTH_LONG).show();
      } catch (ActivityNotFoundException e) {
        Snackbar.make(
            binding.getRoot(), R.string.tree_apk_install_unavailable, Snackbar.LENGTH_LONG).show();
      }
      return;
    }
    try {
      Uri uri = apkUri(apk);
      Intent intent = new Intent(Intent.ACTION_VIEW);
      intent.setDataAndType(uri, "application/vnd.android.package-archive");
      intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      startActivity(intent);
    } catch (ActivityNotFoundException | IllegalArgumentException e) {
      Snackbar.make(binding.getRoot(), R.string.tree_apk_install_unavailable, Snackbar.LENGTH_LONG)
          .show();
    } catch (SecurityException e) {
      Snackbar.make(binding.getRoot(), R.string.tree_apk_install_failed, Snackbar.LENGTH_LONG)
          .show();
    }
  }

  private void shareApk(File apk) {
    try {
      Uri uri = apkUri(apk);
      Intent send = new Intent(Intent.ACTION_SEND);
      send.setType("application/vnd.android.package-archive");
      send.putExtra(Intent.EXTRA_STREAM, uri);
      send.setClipData(android.content.ClipData.newUri(
          requireContext().getContentResolver(), apk.getName(), uri));
      send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
      startActivity(Intent.createChooser(send, getString(R.string.tree_apk_share_title)));
    } catch (ActivityNotFoundException | IllegalArgumentException | SecurityException e) {
      Snackbar.make(binding.getRoot(), R.string.tree_apk_share_failed, Snackbar.LENGTH_LONG)
          .show();
    }
  }

  private void showMenu(View anchor, FileTree.Row row) {
    TreeNode node = row.node();
    PopupMenu menu = new PopupMenu(requireContext(), anchor);
    if (node.isDirectory()) {
      menu.getMenu().add(Menu.NONE, MENU_NEW_FILE, 0, R.string.tree_new_file);
      menu.getMenu().add(Menu.NONE, MENU_NEW_FOLDER, 1, R.string.tree_new_folder);
    }
    menu.getMenu().add(Menu.NONE, MENU_RENAME, 2, R.string.tree_rename);
    menu.getMenu().add(Menu.NONE, MENU_MOVE, 3, R.string.tree_move);
    menu.getMenu().add(Menu.NONE, MENU_DELETE, 4, R.string.tree_delete);
    menu.setOnMenuItemClickListener(
        item -> {
          switch (item.getItemId()) {
            case MENU_NEW_FILE:
              showNewEntryDialog(node.path(), false);
              return true;
            case MENU_NEW_FOLDER:
              showNewEntryDialog(node.path(), true);
              return true;
            case MENU_RENAME:
              showRenameDialog(node);
              return true;
            case MENU_MOVE:
              viewModel.offerMove(node);
              return true;
            case MENU_DELETE:
              confirmDelete(node);
              return true;
            default:
              return false;
          }
        });
    menu.show();
  }

  /** Shows the folders an entry can be moved to; choosing one moves the entry there. */
  private void showMoveOffer(MoveOffer offer) {
    TreeNode node = offer.node();
    if (node == null) {
      return;
    }
    List<String> targets = offer.targets();
    viewModel.offerHandled();
    if (targets.isEmpty()) {
      Snackbar.make(binding.getRoot(), R.string.tree_move_no_target, Snackbar.LENGTH_LONG).show();
      return;
    }
    String[] labels = new String[targets.size()];
    for (int i = 0; i < labels.length; i++) {
      String target = targets.get(i);
      labels[i] = (target.isEmpty() ? project.value() : target) + "/";
    }
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.tree_move_title)
        .setItems(labels, (dialog, which) -> viewModel.move(node, targets.get(which)))
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  private void showNewEntryDialog(String parentPath, boolean directory) {
    showNameDialog(
        directory ? R.string.tree_new_folder : R.string.tree_new_file,
        R.string.tree_create,
        "",
        name -> viewModel.create(parentPath, name, directory));
  }

  private void showRenameDialog(TreeNode node) {
    showNameDialog(
        R.string.tree_rename,
        R.string.tree_rename,
        node.name(),
        name -> {
          // The same name is not a change.
          if (!name.equals(node.name())) {
            viewModel.rename(node, name);
          }
        });
  }

  /**
   * Asks for a name. The positive button is wired after show() so an invalid name keeps the dialog
   * open; only a valid, trimmed name reaches {@code onName}.
   */
  private void showNameDialog(
      @StringRes int title, @StringRes int positive, String initial, Consumer<String> onName) {
    DialogEntryNameBinding input = DialogEntryNameBinding.inflate(getLayoutInflater());
    input.entryName.setText(initial);
    input.entryName.selectAll();
    AlertDialog dialog =
        new MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setView(input.getRoot())
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(positive, null)
            .create();
    dialog.setOnShowListener(
        d ->
            dialog
                .getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(
                    v -> {
                      String name = String.valueOf(input.entryName.getText()).trim();
                      if (!EntryNames.isValid(name)) {
                        input.entryLayout.setError(getString(R.string.tree_error_invalid_name));
                        return;
                      }
                      dialog.dismiss();
                      onName.accept(name);
                    }));
    dialog.show();
  }

  private void confirmDelete(TreeNode node) {
    int message =
        node.isDirectory()
            ? R.string.tree_delete_folder_message
            : R.string.tree_delete_file_message;
    new MaterialAlertDialogBuilder(requireContext())
        .setTitle(R.string.tree_delete)
        .setMessage(getString(message, node.name()))
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(R.string.tree_delete, (d, which) -> viewModel.delete(node))
        .show();
  }
}
