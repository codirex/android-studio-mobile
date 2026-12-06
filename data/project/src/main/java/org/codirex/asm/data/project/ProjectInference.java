package org.codirex.asm.data.project;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.codirex.asm.domain.project.PackageName;
import org.codirex.asm.domain.project.ProjectType;

/**
 * Guesses what an imported folder is from its Gradle files, for archives that were not made by
 * this IDE and so carry no metadata. A wrong guess is harmless: it only labels the project.
 */
final class ProjectInference {

  static final String FALLBACK_PACKAGE = "com.example.imported";

  private static final Pattern PACKAGE =
      Pattern.compile("(?:applicationId|namespace)\\s*(?:=|\\()?\\s*[\"']([A-Za-z0-9_.]+)[\"']");

  private ProjectInference() {}

  /** The package name from {@code namespace} or {@code applicationId}, or {@link #FALLBACK_PACKAGE}. */
  static String packageName(File project) {
    for (File file : buildFiles(project)) {
      Matcher matcher = PACKAGE.matcher(read(file));
      while (matcher.find()) {
        if (PackageName.validate(matcher.group(1)).isValid()) {
          return matcher.group(1);
        }
      }
    }
    return FALLBACK_PACKAGE;
  }

  /** The type of the project; an application when nothing says otherwise. */
  static ProjectType type(File project) {
    boolean library = false;
    boolean plugin = false;
    boolean java = false;
    for (File file : buildFiles(project)) {
      String text = read(file);
      if (text.contains("com.android.application")) {
        return ProjectType.APPLICATION;
      }
      library |= text.contains("com.android.library");
      plugin |= text.contains("java-gradle-plugin") || text.contains("gradlePlugin");
      java |= text.contains("java-library") || text.contains("id(\"java\")") || text.contains("id 'java'");
    }
    if (library) {
      return ProjectType.ANDROID_LIBRARY;
    }
    if (plugin) {
      return ProjectType.GRADLE_PLUGIN;
    }
    return java ? ProjectType.JAVA_LIBRARY : ProjectType.APPLICATION;
  }

  /** The build files of the project folder and of its direct subfolders (the modules). */
  private static java.util.List<File> buildFiles(File project) {
    java.util.List<File> found = new java.util.ArrayList<>();
    collect(project, found);
    File[] children = project.listFiles();
    if (children != null) {
      java.util.Arrays.sort(children);
      for (File child : children) {
        if (child.isDirectory() && !child.getName().startsWith(".")) {
          collect(child, found);
        }
      }
    }
    return found;
  }

  private static void collect(File directory, java.util.List<File> out) {
    for (String name : new String[] {"build.gradle.kts", "build.gradle"}) {
      File file = new File(directory, name);
      if (file.isFile()) {
        out.add(file);
      }
    }
  }

  private static String read(File file) {
    try {
      if (file.length() > 512 * 1024) {
        return "";
      }
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      try (InputStream in = new FileInputStream(file)) {
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) > 0) {
          bytes.write(buffer, 0, read);
        }
      }
      return new String(bytes.toByteArray(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      return "";
    }
  }
}
