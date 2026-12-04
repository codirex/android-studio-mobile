package org.codirex.asm.terminal.service;

import android.util.Log;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Links the layout of a preview into an overlay package with the aapt2 of the userland (ADR-0040).
 * The UI names two folders, never a program or its arguments: a work folder of the preview cache
 * that holds the prepared {@code res} folder, and the APK of a build of one of the app's projects.
 */
final class Aapt2Launcher {

  private static final String TAG = "Aapt2Launcher";
  private static final long TIMEOUT_MILLIS = 120_000;
  private static final String MANIFEST =
      "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
          + "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\""
          + " package=\"asm.preview.overlay\"/>\n";

  private final TerminalEnvironment environment;
  private final File prefix;
  private final File sdk;
  private final File previewCache;
  private final File projects;

  Aapt2Launcher(File filesDirectory) {
    this.environment = new TerminalEnvironment(filesDirectory);
    this.prefix = org.codirex.asm.terminal.bootstrap.BootstrapInstaller.prefixOf(filesDirectory);
    this.sdk = new File(filesDirectory, "sdk");
    this.previewCache = new File(new File(filesDirectory.getParentFile(), "cache"), "preview");
    this.projects = new File(filesDirectory, "projects");
  }

  /**
   * Compiles {@code <work>/res} and links it to {@code <work>/overlay.apk}, on top of the framework
   * and of {@code baseApk}, as a package with the id 0x80.
   *
   * @return an empty string on success, else what went wrong (aapt2's own messages)
   * @throws IllegalArgumentException for a folder or APK that is not allowed
   */
  String buildOverlay(String workDirectory, String baseApk) {
    final File work;
    final File base;
    try {
      work = new File(workDirectory).getCanonicalFile();
      base = new File(baseApk).getCanonicalFile();
      File parent = work.getParentFile();
      if (!work.isDirectory() || parent == null || !parent.equals(previewCache.getCanonicalFile())) {
        throw new IllegalArgumentException("not a preview folder: " + workDirectory);
      }
      File baseParent = base.getParentFile();
      if (!base.isFile()
          || !base.getName().endsWith(".apk")
          || !isInside(base, projects.getCanonicalFile())) {
        throw new IllegalArgumentException("not an APK of a project: " + baseApk);
      }
      if (baseParent == null) {
        throw new IllegalArgumentException("not an APK of a project: " + baseApk);
      }
    } catch (IOException e) {
      throw new IllegalArgumentException(e.getMessage(), e);
    }
    File aapt2 = new File(prefix, "bin/aapt2");
    if (!aapt2.isFile()) {
      return "aapt2 is not installed (Toolchain > Android build tools)";
    }
    File androidJar = newestAndroidJar();
    if (androidJar == null) {
      return "no Android platform is installed (Android SDK)";
    }
    File res = new File(work, "res");
    if (!res.isDirectory()) {
      return "nothing to compile";
    }
    File compiled = new File(work, "compiled.zip");
    File manifest = new File(work, "AndroidManifest.xml");
    File overlay = new File(work, "overlay.apk");
    compiled.delete();
    overlay.delete();
    try {
      Files.write(manifest.toPath(), MANIFEST.getBytes(StandardCharsets.UTF_8));
      String failure =
          run(work, aapt2, "compile", "--dir", res.getPath(), "-o", compiled.getPath());
      if (failure != null) {
        return failure;
      }
      failure =
          run(
              work,
              aapt2,
              "link",
              "-o", overlay.getPath(),
              "-I", androidJar.getPath(),
              "-I", base.getPath(),
              "--manifest", manifest.getPath(),
              "--package-id", "0x80",
              "--min-sdk-version", "24",
              "--no-auto-version",
              "--no-version-vectors",
              compiled.getPath());
      if (failure != null) {
        return failure;
      }
    } catch (IOException e) {
      return String.valueOf(e.getMessage());
    }
    return overlay.isFile() ? "" : "aapt2 produced no overlay";
  }

  private static boolean isInside(File file, File folder) {
    for (File dir = file.getParentFile(); dir != null; dir = dir.getParentFile()) {
      if (dir.equals(folder)) {
        return true;
      }
    }
    return false;
  }

  /** The android.jar of the highest platform of the SDK, or null. */
  private File newestAndroidJar() {
    File[] platforms = new File(sdk, "platforms").listFiles();
    if (platforms == null) {
      return null;
    }
    File best = null;
    int bestLevel = -1;
    for (File platform : platforms) {
      String name = platform.getName();
      if (!name.startsWith("android-") || !new File(platform, "android.jar").isFile()) {
        continue;
      }
      int level;
      try {
        level = Integer.parseInt(name.substring("android-".length()));
      } catch (NumberFormatException e) {
        continue;
      }
      if (level > bestLevel) {
        bestLevel = level;
        best = new File(platform, "android.jar");
      }
    }
    return best;
  }

  /** Runs aapt2 and returns null on success, else its output. */
  private String run(File directory, File aapt2, String... arguments) throws IOException {
    List<String> command = new ArrayList<>();
    command.add(aapt2.getPath());
    command.addAll(Arrays.asList(arguments));
    ProcessBuilder builder = new ProcessBuilder(command);
    Map<String, String> env = builder.environment();
    env.clear();
    env.putAll(environment.variables());
    builder.directory(directory);
    builder.redirectErrorStream(true);
    Log.i(TAG, "running " + command);
    final Process process = builder.start();
    final ByteArrayOutputStream output = new ByteArrayOutputStream();
    Thread reader =
        new Thread(
            () -> {
              byte[] buffer = new byte[4096];
              try (InputStream in = process.getInputStream()) {
                int n;
                while ((n = in.read(buffer)) > 0) {
                  synchronized (output) {
                    if (output.size() < 64 * 1024) {
                      output.write(buffer, 0, n);
                    }
                  }
                }
              } catch (IOException e) {
                // The process ended or was stopped.
              }
            },
            "aapt2-output");
    reader.start();
    long deadline = System.currentTimeMillis() + TIMEOUT_MILLIS;
    Integer exit = null;
    while (exit == null) {
      try {
        exit = process.exitValue();
      } catch (IllegalThreadStateException running) {
        if (System.currentTimeMillis() > deadline) {
          process.destroy();
          return "aapt2 took too long";
        }
        try {
          Thread.sleep(50);
        } catch (InterruptedException e) {
          process.destroy();
          Thread.currentThread().interrupt();
          return "interrupted";
        }
      }
    }
    try {
      reader.join(2000);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
    String text;
    synchronized (output) {
      text = new String(output.toByteArray(), StandardCharsets.UTF_8).trim();
    }
    if (exit == 0) {
      return null;
    }
    return text.isEmpty() ? "aapt2 failed with exit code " + exit : text;
  }
}
