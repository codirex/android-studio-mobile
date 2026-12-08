package org.codirex.asm.feature.git;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.button.MaterialButton;
import java.util.List;
import org.codirex.asm.domain.git.GitCommands;
import org.codirex.asm.feature.git.databinding.FragmentGitSettingsBinding;

/**
 * The git settings (ADR-0044): who the commits are from, the name of the first branch of a new
 * repository, and the access tokens that are kept for git hosts.
 */
public final class GitSettingsFragment extends Fragment {

  private FragmentGitSettingsBinding binding;
  private GitSettingsViewModel model;

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
    binding = FragmentGitSettingsBinding.inflate(inflater, container, false);
    return binding.getRoot();
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
    model = new ViewModelProvider(this).get(GitSettingsViewModel.class);
    model.identity().observe(
        getViewLifecycleOwner(),
        values -> {
          if (values == null || binding == null) {
            return;
          }
          setIfEmpty(binding.name, values[0]);
          setIfEmpty(binding.email, values[1]);
          setIfEmpty(binding.branch, values[2]);
        });
    model.saved().observe(
        getViewLifecycleOwner(),
        text -> {
          if (text != null && binding != null) {
            binding.status.setVisibility(View.VISIBLE);
            binding.status.setText(text);
          }
        });
    binding.save.setOnClickListener(v -> save());
    binding.addAccount.setOnClickListener(v -> addAccount());
    showAccounts();
  }

  @Override
  public void onResume() {
    super.onResume();
    requireActivity().setTitle(R.string.git_set_title);
  }

  private static void setIfEmpty(android.widget.EditText field, String value) {
    if (value != null && field.getText().length() == 0) {
      field.setText(value);
    }
  }

  private void save() {
    String branch = String.valueOf(binding.branch.getText()).trim();
    if (!branch.isEmpty() && !GitCommands.isSafeRef(branch)) {
      binding.status.setVisibility(View.VISIBLE);
      binding.status.setText(R.string.git_br_invalid);
      return;
    }
    model.save(
        String.valueOf(binding.name.getText()).trim(),
        String.valueOf(binding.email.getText()).trim(),
        branch);
  }

  private void addAccount() {
    String host = String.valueOf(binding.host.getText()).trim().toLowerCase(java.util.Locale.ROOT);
    String token = String.valueOf(binding.token.getText()).trim();
    if (!host.matches("[a-z0-9.-]{1,253}") || token.isEmpty()) {
      binding.status.setVisibility(View.VISIBLE);
      binding.status.setText(R.string.git_set_account_invalid);
      return;
    }
    model.credentials().save(host, token);
    binding.token.setText("");
    binding.host.setText("");
    binding.status.setVisibility(View.GONE);
    showAccounts();
  }

  private void showAccounts() {
    binding.accounts.removeAllViews();
    List<String> hosts = model.credentials().hosts();
    binding.noAccounts.setVisibility(hosts.isEmpty() ? View.VISIBLE : View.GONE);
    for (String host : hosts) {
      View row = getLayoutInflater().inflate(R.layout.item_git_account, binding.accounts, false);
      ((TextView) row.findViewById(R.id.accountHost)).setText(host);
      ((MaterialButton) row.findViewById(R.id.accountRemove))
          .setOnClickListener(
              v -> {
                model.credentials().remove(host);
                showAccounts();
              });
      binding.accounts.addView(row);
    }
  }

  @Override
  public void onDestroyView() {
    super.onDestroyView();
    binding = null;
  }
}
