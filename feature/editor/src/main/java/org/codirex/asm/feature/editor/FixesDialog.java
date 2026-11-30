package org.codirex.asm.feature.editor;

import android.content.Context;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;

/**
 * The popup of the fixes for a problem (or of the actions at the caret): the message of the problem
 * on top and under it the list of what can be done. It opens at once with "looking for fixes" and
 * is filled when the server answers. Main thread only.
 */
final class FixesDialog {

  /** One entry of the list. */
  static final class Item {
    final String title;
    final Runnable action;

    Item(String title, Runnable action) {
      this.title = title;
      this.action = action;
    }
  }

  private final AlertDialog dialog;
  private final TextView status;
  private final ListView list;
  private final ArrayAdapter<String> adapter;
  private final List<Item> items = new ArrayList<>();
  private final String noneText;

  FixesDialog(Context context, String title, String message, String loadingText, String noneText) {
    this.noneText = noneText;
    float density = context.getResources().getDisplayMetrics().density;
    int pad = Math.round(20 * density);
    LinearLayout box = new LinearLayout(context);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(pad, Math.round(8 * density), pad, 0);
    if (message != null && !message.isEmpty()) {
      TextView text = new TextView(context);
      text.setText(message);
      text.setTextIsSelectable(true);
      text.setTextSize(15);
      text.setPadding(0, 0, 0, Math.round(12 * density));
      box.addView(text);
    }
    status = new TextView(context);
    status.setText(loadingText);
    status.setPadding(0, 0, 0, Math.round(8 * density));
    box.addView(status);
    adapter = new ArrayAdapter<>(context, android.R.layout.simple_list_item_1, new ArrayList<String>());
    list = new ListView(context);
    list.setAdapter(adapter);
    list.setOnItemClickListener(
        (parent, view, position, id) -> {
          Item item = items.get(position);
          dialog.dismiss();
          item.action.run();
        });
    box.addView(
        list, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
    dialog =
        new MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(box)
            .setNegativeButton(android.R.string.cancel, null)
            .create();
  }

  void show() {
    dialog.show();
  }

  boolean isShowing() {
    return dialog.isShowing();
  }

  /** Fills the list; with nothing to offer the dialog says so. */
  void setItems(List<Item> found) {
    items.clear();
    items.addAll(found);
    adapter.clear();
    for (Item item : found) {
      adapter.add(item.title);
    }
    status.setText(found.isEmpty() ? noneText : "");
    status.setVisibility(found.isEmpty() ? View.VISIBLE : View.GONE);
  }
}
