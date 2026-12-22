package org.codirex.asm.feature.plugins;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

/** The list of installed plugins. */
final class PluginAdapter extends RecyclerView.Adapter<PluginAdapter.Holder> {

  interface Listener {
    void onPlugin(PluginInfo plugin);
  }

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
    holder.title.setText(
        holder.itemView.getContext().getString(R.string.plugins_item_title, plugin.name, plugin.version));
    String author = plugin.author == null || plugin.author.isEmpty() ? plugin.id : plugin.author + " · " + plugin.id;
    holder.subtitle.setText(author);
    boolean hasDescription = plugin.description != null && !plugin.description.isEmpty();
    holder.description.setVisibility(hasDescription ? View.VISIBLE : View.GONE);
    holder.description.setText(plugin.description);
    int status;
    if (!plugin.enabled) {
      status = plugin.crashes >= 3 ? R.string.plugins_status_crashed : R.string.plugins_status_off;
    } else {
      status = plugin.running ? R.string.plugins_status_running : R.string.plugins_status_stopped;
    }
    holder.status.setText(status);
    holder.itemView.setOnClickListener(v -> listener.onPlugin(plugin));
  }

  @Override
  public int getItemCount() {
    return items.size();
  }

  static final class Holder extends RecyclerView.ViewHolder {
    final TextView title;
    final TextView subtitle;
    final TextView description;
    final TextView status;

    Holder(View view) {
      super(view);
      title = view.findViewById(R.id.title);
      subtitle = view.findViewById(R.id.subtitle);
      description = view.findViewById(R.id.description);
      status = view.findViewById(R.id.status);
    }
  }
}
