package org.codirex.asm.feature.project;

import androidx.annotation.StringRes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.codirex.asm.domain.project.Project;
import org.codirex.asm.domain.project.ProjectException.Reason;

/**
 * Everything the project list screen shows. Immutable.
 *
 * <p>{@link #error()} and {@link #notice()} are one-time messages: the screen shows one and then
 * tells the view model it was handled, so a rotation does not show it twice.
 */
final class ProjectListState {

  private final List<Project> projects;
  private final boolean loading;
  private final Reason error;
  private final int notice;
  private final String noticeArgument;

  private ProjectListState(
      List<Project> projects, boolean loading, Reason error, int notice, String noticeArgument) {
    this.projects = Collections.unmodifiableList(new ArrayList<>(projects));
    this.loading = loading;
    this.error = error;
    this.notice = notice;
    this.noticeArgument = noticeArgument;
  }

  static ProjectListState initial() {
    return new ProjectListState(Collections.emptyList(), true, null, 0, null);
  }

  ProjectListState withLoading() {
    return new ProjectListState(projects, true, error, notice, noticeArgument);
  }

  ProjectListState loaded(List<Project> newProjects) {
    return new ProjectListState(newProjects, false, error, notice, noticeArgument);
  }

  ProjectListState failed(Reason reason) {
    return new ProjectListState(projects, false, reason, notice, noticeArgument);
  }

  /** A message for the person, for example that an export finished; {@code argument} fills its %1$s. */
  ProjectListState noticed(@StringRes int message, String argument) {
    return new ProjectListState(projects, loading, error, message, argument);
  }

  ProjectListState errorHandled() {
    return new ProjectListState(projects, loading, null, notice, noticeArgument);
  }

  ProjectListState noticeHandled() {
    return new ProjectListState(projects, loading, error, 0, null);
  }

  List<Project> projects() {
    return projects;
  }

  boolean isLoading() {
    return loading;
  }

  Reason error() {
    return error;
  }

  /** The string resource of the message to show, or 0. */
  @StringRes
  int notice() {
    return notice;
  }

  String noticeArgument() {
    return noticeArgument;
  }
}
