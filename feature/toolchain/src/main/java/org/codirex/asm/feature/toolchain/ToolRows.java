package org.codirex.asm.feature.toolchain;

import android.view.View;
import java.io.File;
import java.util.Arrays;
import org.codirex.asm.feature.toolchain.databinding.ItemJdkBinding;

/** What a tool row looks like when the tool is installed and when it is not. */
final class ToolRows {

  private ToolRows() {}

  /** Installed: a checked circle and "Installed". Not installed: an arrow and the Install button. */
  static void showState(ItemJdkBinding row, boolean installed) {
    row.state.setBackgroundResource(
        installed ? R.drawable.bg_tool_state_done : R.drawable.bg_tool_state_todo);
    row.state.setImageResource(installed ? R.drawable.ic_tool_check : R.drawable.ic_tool_download);
    row.installedLabel.setVisibility(installed ? View.VISIBLE : View.GONE);
    row.install.setVisibility(installed ? View.GONE : View.VISIBLE);
  }

  /**
   * The newest platform and the newest build tools of the SDK folder, such as {@code android-37 ·
   * build-tools 36.0.0}. Empty unless both are there: a build needs both.
   */
  static String sdkSummary(File sdk) {
    String platform = newest(new File(sdk, "platforms"));
    String tools = newest(new File(sdk, "build-tools"));
    if (platform.isEmpty() || tools.isEmpty()) {
      return "";
    }
    return platform + " · build-tools " + tools;
  }

  private static String newest(File folder) {
    String[] names = folder.list();
    if (names == null || names.length == 0) {
      return "";
    }
    Arrays.sort(names);
    return names[names.length - 1];
  }
}
