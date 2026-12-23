package org.codirex.asm.feature.plugins;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.AttrRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.color.MaterialColors;
import java.util.ArrayList;
import java.util.List;

/** The list of installed plugins: an icon, the name, who made it, and how it is doing. */
final class PluginAdapter extends RecyclerView.Adapter<PluginAdapter.Holder> {

  interface Listener {
    void onPlugin(PluginInfo plugin);
  }

  private static final int ICON_DP = 44;

  private final Listener listener;
  private List<PluginInfo> items = new ArrayList<>();

  PluginAdapter(Listener listener) {
    this.listener = listener;
  }

  void submit(List<PluginInfo> plugins) {
    items = new ArrayList<>(plugins);
    notifyDataSetChanged();
  }

  @NonNull
  @Override
  public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_plugin, parent, false));
  }

  @Override
  public void onBindViewHolder(@NonNull Holder holder, int position) {
    final PluginInfo plugin = items.get(position);
    Context context = holder.itemView.getContext();

    holder.title.setText(context.getString(R.string.plugins_item_title, plugin.name, plugin.version));
    holder.subtitle.setText(
        plugin.author == null || plugin.author.isEmpty() ? plugin.id : plugin.author + " \u00b7 " + plugin.id);

    boolean hasDescription = plugin.description != null && !plugin.description.isEmpty();
    holder.description.setVisibility(hasDescription ? View.VISIBLE : View.GONE);
    holder.description.setText(plugin.description);

    holder.permissions.setText(
        plugin.permissions.isEmpty()
            ? context.getString(R.string.plugins_perm_summary_none)
            : context.getString(R.string.plugins_perm_summary, plugin.permissions.size(), plugin.riskyCount));

    int sizePx = Math.round(ICON_DP * context.getResources().getDisplayMetrics().density);
    Bitmap icon = PluginIcons.fromFile(plugin.iconPath, sizePx);
    if (icon != null) {
      holder.icon.setImageBitmap(icon);
      holder.icon.setImageTintList(null);
      holder.icon.setPadding(0, 0, 0, 0);
    } else {
      holder.icon.setImageResource(R.drawable.ic_plugin);
      int pad = Math.round(10 * context.getResources().getDisplayMetrics().density);
      holder.icon.setPadding(pad, pad, pad, pad);
    }

    int label;
    @AttrRes int color;
    if (!plugin.enabled) {
      boolean crashed = plugin.crashes >= 3;
      label = crashed ? R.string.plugins_status_crashed : R.string.plugins_status_off;
      color = crashed ? com.google.android.material.R.attr.colorError : com.google.android.material.R.attr.colorOnSurfaceVariant;
    } else if (plugin.running) {
      label = R.string.plugins_status_running;
      color = android.R.attr.colorPrimary;
    } else {
      label = R.string.plugins_status_stopped;
      color = com.google.android.material.R.attr.colorOnSurfaceVariant;
    }
    holder.status.setText(label);
    holder.status.setTextColor(MaterialColors.getColor(holder.status, color));

    holder.itemView.setAlpha(plugin.enabled ? 1f : 0.7f);
    holder.itemView.setOnClickListener(v -> listener.onPlugin(plugin));
  }

  @Override
  public int getItemCount() {
    return items.size();
  }

  static final class Holder extends RecyclerView.ViewHolder {
    final ImageView icon;
    final TextView title;
    final TextView subtitle;
    final TextView description;
    final TextView permissions;
    final TextView status;

    Holder(View view) {
      super(view);
      icon = view.findViewById(R.id.icon);
      title = view.findViewById(R.id.title);
      subtitle = view.findViewById(R.id.subtitle);
      description = view.findViewById(R.id.description);
      permissions = view.findViewById(R.id.permissions);
      status = view.findViewById(R.id.status);
    }
  }
}
