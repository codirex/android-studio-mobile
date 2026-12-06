package org.codirex.asm.feature.project;

import android.content.ContentResolver;
import android.net.Uri;
import androidx.lifecycle.LiveData;
import dagger.hilt.android.lifecycle.HiltViewModel;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import javax.inject.Inject;
import org.codirex.asm.core.concurrency.RealmFactory;
import org.codirex.asm.core.concurrency.RealmViewModel;
import org.codirex.asm.core.concurrency.UiStateHolder;
import org.codirex.asm.domain.project.Project;
import org.codirex.asm.domain.project.ProjectException;
import org.codirex.asm.domain.project.ProjectException.Reason;
import org.codirex.asm.domain.project.ProjectRepository;
import org.codirex.asm.domain.project.ProjectTransfer;

/**
 * Loads, deletes, exports and imports projects off the main thread. All methods are called on the
 * main thread.
 */
@HiltViewModel
final class ProjectListViewModel extends RealmViewModel {

  private final ProjectRepository repository;
  private final ProjectTransfer transfer;
  private final UiStateHolder<ProjectListState> state =
      new UiStateHolder<>(ProjectListState.initial());

  /** Bumped by every refresh; a result from an older refresh is ignored. */
  private int generation;

  @Inject
  ProjectListViewModel(RealmFactory factory, ProjectRepository repository, ProjectTransfer transfer) {
    super(factory);
    this.repository = repository;
    this.transfer = transfer;
  }

  LiveData<ProjectListState> state() {
    return state.observable();
  }

  /** Reloads the list. */
  void refresh() {
    final int mine = ++generation;
    state.set(state.get().withLoading());
    this.<List<Project>>runAsync(
        checkpoint -> repository.list(),
        outcome -> {
          if (mine != generation) {
            return;
          }
          if (outcome.isSuccess()) {
            state.set(state.get().loaded(outcome.valueOrNull()));
          } else if (outcome.isFailure()) {
            state.set(state.get().failed(Failures.reasonOf(outcome.failureOrNull())));
          }
        });
  }

  /** Deletes a project, then reloads the list whatever happened. */
  void delete(Project project) {
    this.<Boolean>runAsync(
        checkpoint -> {
          repository.delete(project.name());
          return Boolean.TRUE;
        },
        outcome -> {
          if (outcome.isFailure()) {
            state.set(state.get().failed(Failures.reasonOf(outcome.failureOrNull())));
          }
          refresh();
        });
  }

  /** Writes {@code project} as a zip archive to {@code target}, a document the person chose. */
  void exportProject(
      final Project project,
      final ContentResolver resolver,
      final Uri target,
      final boolean includeBuildOutput) {
    this.<Boolean>runAsync(
        checkpoint -> {
          try (OutputStream out = resolver.openOutputStream(target)) {
            if (out == null) {
              throw new ProjectException(Reason.STORAGE, "cannot open the target document");
            }
            transfer.exportProject(project.name(), out, includeBuildOutput);
          } catch (IOException | RuntimeException e) {
            throw new ProjectException(Reason.STORAGE, "cannot write the archive", e);
          }
          return Boolean.TRUE;
        },
        outcome -> {
          if (outcome.isSuccess()) {
            state.set(state.get().noticed(R.string.project_export_done, project.name().value()));
          } else if (outcome.isFailure()) {
            state.set(state.get().failed(Failures.reasonOf(outcome.failureOrNull())));
          }
        });
  }

  /** Creates a project from the zip archive in {@code source}, then reloads the list. */
  void importProject(final ContentResolver resolver, final Uri source, final String displayName) {
    this.<Project>runAsync(
        checkpoint -> {
          try (InputStream in = resolver.openInputStream(source)) {
            if (in == null) {
              throw new ProjectException(Reason.STORAGE, "cannot open the archive");
            }
            return transfer.importProject(in, displayName);
          } catch (IOException | SecurityException e) {
            throw new ProjectException(Reason.STORAGE, "cannot read the archive", e);
          }
        },
        outcome -> {
          if (outcome.isSuccess()) {
            state.set(
                state.get().noticed(R.string.project_import_done, outcome.valueOrNull().name().value()));
          } else if (outcome.isFailure()) {
            state.set(state.get().failed(Failures.reasonOf(outcome.failureOrNull())));
          }
          refresh();
        });
  }

  /** The screen showed the error; do not show it again. */
  void errorHandled() {
    state.set(state.get().errorHandled());
  }

  /** The screen showed the notice; do not show it again. */
  void noticeHandled() {
    state.set(state.get().noticeHandled());
  }
}
