package org.codirex.asm.feature.git;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.codirex.asm.domain.git.GitCommands;
import org.codirex.asm.domain.git.GitRemote;
import org.codirex.asm.feature.git.databinding.FragmentCloneBinding;
import org.codirex.asm.feature.git.databinding.ItemCloneStepBinding;

/**
 * Clones a repository into the projects folder (ADR-0044): the address is read as it is typed, a
 * private repository takes an access token that can be kept (encrypted) for its host, and the
 * progress of git is shown while it runs. A finished clone opens as a project.
 */
public final class CloneFragment extends Fragment {

  private FragmentCloneBinding binding;
  private CloneViewModel model;
  private GitRemote remote;
  private boolean folderEdited;
  private boolean settingFolder;
  private final List<ItemCloneStepBinding> steps = new ArrayList<>();

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
    binding = FragmentCloneBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
    model = new ViewModelProvider(this).get(CloneViewModel.class);
    binding.visibility.check(R.id.visibilityPublic);

    binding.url.addTextChangedListener(
        new Watcher() {
          @Override
          public void afterTextChanged(Editable s) {
            onAddress();
          }
        });
    binding.folder.addTextChangedListener(
        new Watcher() {
          @Override
          public void afterTextChanged(Editable s) {
            if (!settingFolder) {
              folderEdited = true;
            }
            binding.folderLayout.setError(null);
          }
        });
    binding.visibility.addOnButtonCheckedListener((group, id, checked) -> showPrivate());
    binding.start.setOnClickListener(v -> start());
    binding.cancel.setOnClickListener(v -> model.cancel());
    // The steps of a clone, in the order git does them (CloneProgress.Step).
    int[] labels = {
      R.string.clone_step_connect,
      R.string.clone_step_count,
      R.string.clone_step_receive,
      R.string.clone_step_resolve,
      R.string.clone_step_checkout,
      R.string.clone_step_open
    };
    for (int label : labels) {
      ItemCloneStepBinding row = ItemCloneStepBinding.inflate(getLayoutInflater(), binding.steps, true);
      row.label.setText(label);
      steps.add(row);
    }
    model.state().observe(getViewLifecycleOwner(), this::render);
  }

  @Override
  public void onResume() {
    super.onResume();
    requireActivity().setTitle(R.string.clone_title);
  }

  private boolean isPrivate() {
    return binding.visibility.getCheckedButtonId() == R.id.visibilityPrivate;
  }

  private void onAddress() {
    String text = String.valueOf(binding.url.getText()).trim();
    remote = GitRemote.parse(text);
    if (text.isEmpty()) {
      binding.urlLayout.setError(null);
      binding.urlLayout.setHelperText(null);
    } else if (remote == null) {
      binding.urlLayout.setHelperText(null);
      binding.urlLayout.setError(getString(R.string.clone_invalid));
    } else {
      binding.urlLayout.setError(null);
      binding.urlLayout.setHelperText(getString(R.string.clone_detected, remote.host(), remote.owner() + "/" + remote.repo()));
      if (!folderEdited && GitCommands.isSafeFolder(remote.folderName())) {
        settingFolder = true;
        binding.folder.setText(remote.folderName());
        settingFolder = false;
      }
    }
    showPrivate();
  }

  private void showPrivate() {
    boolean priv = isPrivate();
    binding.privateBox.setVisibility(priv ? View.VISIBLE : View.GONE);
    if (!priv) {
      return;
    }
    boolean ssh = remote != null && remote.isSsh();
    binding.tokenLayout.setVisibility(ssh ? View.GONE : View.VISIBLE);
    binding.remember.setVisibility(ssh ? View.GONE : View.VISIBLE);
    if (ssh) {
      binding.tokenNote.setText(R.string.clone_ssh_note);
    } else if (remote != null && model.credentials().hosts().contains(remote.host())) {
      binding.tokenNote.setText(getString(R.string.clone_token_saved, remote.host()));
    } else {
      binding.tokenNote.setText(R.string.clone_token_note);
    }
  }

  private void start() {
    if (remote == null) {
      binding.urlLayout.setError(getString(R.string.clone_invalid));
      return;
    }
    String folder = String.valueOf(binding.folder.getText()).trim();
    if (!GitCommands.isSafeFolder(folder)) {
      binding.folderLayout.setError(getString(R.string.clone_folder_invalid));
      return;
    }
    if (new File(model.projects(), folder).exists()) {
      binding.folderLayout.setError(getString(R.string.clone_exists));
      return;
    }
    String branch = String.valueOf(binding.branch.getText()).trim();
    boolean priv = isPrivate() && !remote.isSsh();
    try {
      model.start(
          remote.url(),
          folder,
          branch.isEmpty() ? null : branch,
          binding.shallow.isChecked(),
          binding.submodules.isChecked(),
          priv,
          String.valueOf(binding.token.getText()),
          binding.remember.isChecked(),
          remote.host());
    } catch (IllegalArgumentException e) {
      binding.error.setVisibility(View.VISIBLE);
      binding.error.setText(e.getMessage());
    }
  }

  /** The repository, the step git is in with its percent, and the list of steps with their marks. */
  private void showRun(CloneViewModel.State state) {
    binding.runRepo.setText(state.repo);
    String branch = state.branch.isEmpty() ? getString(R.string.clone_run_default_branch) : state.branch;
    binding.runInfo.setText(
        getString(
            R.string.clone_run_info,
            branch,
            getString(state.priv ? R.string.clone_run_private : R.string.clone_run_public)));
    int step = Math.max(0, Math.min(state.step, steps.size() - 1));
    binding.phaseName.setText(steps.get(step).label.getText());
    boolean known = state.percent >= 0;
    binding.phasePercent.setText(known ? state.percent + " %" : "");
    if (known) {
      binding.progress.setIndeterminate(false);
      binding.progress.setProgress(state.percent);
    } else if (!binding.progress.isIndeterminate()) {
      binding.progress.setIndeterminate(true);
    }
    binding.progressText.setText(state.detail);
    binding.progressText.setVisibility(state.detail.isEmpty() ? View.GONE : View.VISIBLE);
    for (int i = 0; i < steps.size(); i++) {
      steps.get(i).icon.setImageResource(
          i < step ? R.drawable.ic_clone_done : i == step ? R.drawable.ic_clone_active : R.drawable.ic_clone_todo);
    }
  }

  private void render(CloneViewModel.State state) {
    if (binding == null || state == null) {
      return;
    }
    boolean idle = !state.running;
    binding.form.setVisibility(idle ? View.VISIBLE : View.GONE);
    binding.runPanel.setVisibility(idle ? View.GONE : View.VISIBLE);
    requireActivity().setTitle(idle ? R.string.clone_title : R.string.clone_run_title);
    if (!idle) {
      showRun(state);
    }
    binding.cancel.setVisibility(idle ? View.GONE : View.VISIBLE);
    binding.start.setVisibility(idle ? View.VISIBLE : View.GONE);
    binding.url.setEnabled(idle);
    binding.folder.setEnabled(idle);
    binding.branch.setEnabled(idle);
    binding.token.setEnabled(idle);
    binding.remember.setEnabled(idle);
    binding.shallow.setEnabled(idle);
    binding.submodules.setEnabled(idle);
    binding.visibilityPublic.setEnabled(idle);
    binding.visibilityPrivate.setEnabled(idle);
    if (state.error != null) {
      binding.error.setVisibility(View.VISIBLE);
      binding.error.setText(state.authFailed ? state.error + "\n\n" + getString(R.string.clone_auth_hint) : state.error);
    } else {
      binding.error.setVisibility(View.GONE);
    }
    if (state.doneFolder != null) {
      String folder = state.doneFolder;
      model.reset();
      ((GitNavigator) requireActivity()).onCloned(folder);
    }
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    steps.clear();
    binding = null;
  }

  /** A text watcher that only cares about the end of an edit. */
  private abstract static class Watcher implements TextWatcher {
    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {}
  }
}
