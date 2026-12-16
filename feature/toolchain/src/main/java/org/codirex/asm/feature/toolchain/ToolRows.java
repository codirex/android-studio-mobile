package org.codirex.asm.feature.toolchain;

import android.view.View;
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
}
