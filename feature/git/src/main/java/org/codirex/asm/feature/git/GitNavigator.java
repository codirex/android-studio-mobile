package org.codirex.asm.feature.git;

/** What the git screens ask of the app (the host activity implements it; ADR-0003 rule 2). */
public interface GitNavigator {

  /** A repository was cloned into the projects folder as {@code folderName}: open it as a project. */
  void onCloned(String folderName);
}
