package org.codirex.asm.feature.editor;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.codirex.asm.core.preferences.AsmSettings;
import org.codirex.asm.domain.lsp.ClangdConfig;
import org.codirex.asm.domain.lsp.LocalGitExclude;

/**
 * Prepares clangd for the project that is open (ADR-0045): the settings of the Native page become
 * its user configuration, and its index stays out of the changes of git. Runs before the server
 * starts, off the main thread.
 */
final class ClangdSupport {

  private static final String TAG = "ClangdSupport";
  private static final List<String> ABI_ORDER = Arrays.asList("arm64-v8a", "armeabi-v7a", "x86_64", "x86");

  private ClangdSupport() {}

  static void prepare(Context context, File project) {
    try {
      File home = new File(context.getFilesDir(), "home");
      write(new File(home, ".config/clangd/config.yaml"), render(context, project));
      LocalGitExclude.ensure(project, ".cache/clangd/");
    } catch (IOException | RuntimeException e) {
      Log.w(TAG, "could not prepare clangd", e);
    }
  }

  /** The configuration text for a project under the current settings. */
  static String render(Context context, File project) {
    String cStandard = AsmSettings.choice(context, AsmSettings.NATIVE_C_STD, "c17", "c11", "c17", "gnu17", "c23");
    String cppStandard =
        AsmSettings.choice(context, AsmSettings.NATIVE_CPP_STD, "c++17", "c++14", "c++17", "c++20", "c++23");
    String database = database(context, project);
    ClangdConfig config =
        new ClangdConfig(project.getAbsolutePath())
            .standards(cStandard, cppStandard)
            .tidy(AsmSettings.flag(context, AsmSettings.NATIVE_CLANG_TIDY, false))
            .backgroundIndex(AsmSettings.flag(context, AsmSettings.NATIVE_BACKGROUND_INDEX, true))
            .headerInsertion(AsmSettings.flag(context, AsmSettings.NATIVE_HEADER_INSERTION, true))
            .exceptionsAndRtti(AsmSettings.flag(context, AsmSettings.NATIVE_EXCEPTIONS, true))
            .database(database);
    if (database == null) {
      for (String folder : ClangdConfig.sourceFolders(project)) {
        config.include(folder);
      }
      String headers = ClangdConfig.ndkHeaders(new File(context.getFilesDir(), "sdk"));
      if (headers != null) {
        config.systemInclude(headers);
      }
    }
    return config.render();
  }

  /** The folder of the compilation database that fits the build type and ABIs of the settings, or null. */
  static String database(Context context, File project) {
    String buildType =
        AsmSettings.choice(context, AsmSettings.NATIVE_CMAKE_TYPE, "Debug", "Debug", "Release", "RelWithDebInfo");
    Set<String> chosen = AsmSettings.preferences(context).getStringSet(AsmSettings.NATIVE_ABIS, null);
    List<String> abis = new ArrayList<>();
    for (String abi : ABI_ORDER) {
      if (chosen == null ? "arm64-v8a".equals(abi) : chosen.contains(abi)) {
        abis.add(abi);
      }
    }
    return ClangdConfig.findDatabase(project, buildType, abis);
  }

  private static void write(File file, String text) throws IOException {
    byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
    if (file.isFile() && Arrays.equals(Files.readAllBytes(file.toPath()), bytes)) {
      return;
    }
    File folder = file.getParentFile();
    if (!folder.isDirectory() && !folder.mkdirs()) {
      throw new IOException("cannot create " + folder);
    }
    File partial = new File(folder, file.getName() + ".tmp");
    Files.write(partial.toPath(), bytes);
    Files.move(partial.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
  }
}
