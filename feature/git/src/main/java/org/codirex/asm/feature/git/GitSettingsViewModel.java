package org.codirex.asm.feature.git;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import java.io.File;
import java.util.List;
import org.codirex.asm.core.preferences.GitCredentials;
import org.codirex.asm.domain.git.GitCommands;

/** Reads and writes the global git configuration (name, e-mail, first branch) and keeps the tokens. */
public final class GitSettingsViewModel extends AndroidViewModel {

  private static final String[] KEYS = {"user.name", "user.email", "init.defaultBranch"};

  private final MutableLiveData<String[]> identity = new MutableLiveData<>();
  private final MutableLiveData<String> saved = new MutableLiveData<>();
  private final GitRunner runner;
  private final GitCredentials credentials;
  private final String directory;

  public GitSettingsViewModel(@NonNull Application application) {
    super(application);
    runner = new GitRunner(application);
    credentials = new GitCredentials(application);
    File projects = new File(application.getFilesDir(), "projects");
    projects.mkdirs();
    directory = projects.getPath();
    load();
  }

  LiveData<String[]> identity() {
    return identity;
  }

  LiveData<String> saved() {
    return saved;
  }

  GitCredentials credentials() {
    return credentials;
  }

  private void load() {
    final String[] values = new String[KEYS.length];
    read(0, values);
  }

  private void read(int index, String[] values) {
    if (index == KEYS.length) {
      identity.setValue(values);
      return;
    }
    runner.run(
        directory,
        GitCommands.getGlobal(KEYS[index]),
        null,
        out -> {
          values[index] = out.ok() ? out.text().trim() : "";
          read(index + 1, values);
        });
  }

  /** Writes the values that are not empty; the result is reported through {@link #saved()}. */
  void save(String name, String email, String branch) {
    write(0, new String[] {name, email, branch});
  }

  private void write(int index, String[] values) {
    if (index == KEYS.length) {
      saved.setValue(getApplication().getString(R.string.git_set_saved));
      return;
    }
    if (values[index].isEmpty()) {
      write(index + 1, values);
      return;
    }
    List<String> command = GitCommands.setGlobal(KEYS[index], values[index]);
    runner.run(
        directory,
        command,
        null,
        out -> {
          if (out.ok()) {
            write(index + 1, values);
          } else {
            saved.setValue(out.text().trim());
          }
        });
  }

  @Override
  protected void onCleared() {
    runner.close();
  }
}
