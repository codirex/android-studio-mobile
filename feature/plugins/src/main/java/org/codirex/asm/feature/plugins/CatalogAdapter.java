package org.codirex.asm.feature.plugins;

import android.content.Context;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

/** The catalog list: name, who made it, what it does, and the action that fits its state. */
final class CatalogAdapter extends RecyclerView.Adapter<CatalogAdapter.Holder> {

  interface Listener {
    void onItem(CatalogItem item);
  }

  private final Listener listener;
  private List<CatalogItem> items = new ArrayList<>();

  CatalogAdapter(Listener listener) {
    this.listener = listener;
  }

  void submit(List<CatalogItem> list) {
    items = new ArrayList<>(list);
    notifyDataSetChanged();
  }

  @NonNull
  @Override
  public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_catalog, parent, false));
  }

  @Override
  public void onBindViewHolder(@NonNull Holder holder, int position) {
    final CatalogItem item = items.get(position);
    Context context = holder.itemView.getContext();
    holder.title.setText(context.getString(R.string.plugins_item_title, item.name, item.version));

    StringBuilder sub = new StringBuilder();
    if (!item.author.isEmpty()) {
      sub.append(item.author).append(" \u00b7 ");
    }
    sub.append(item.id);
    if (item.size > 0) {
      sub.append(" \u00b7 ").append(Formatter.formatShortFileSize(context, item.size));
    }
    holder.subtitle.setText(sub);

    holder.description.setVisibility(item.description.isEmpty() ? View.GONE : View.VISIBLE);
    holder.description.setText(item.description);

    switch (item.state) {
      case NEW:
        holder.state.setText(R.string.catalog_install);
        break;
      case UPDATE:
        holder.state.setText(context.getString(R.string.catalog_update, item.installedVersion));
        break;
      case INSTALLED:
        holder.state.setText(R.string.catalog_installed);
        break;
      default:
        holder.state.setText(R.string.catalog_incompatible);
        break;
    }
    boolean actionable = item.state == CatalogItem.State.NEW || item.state == CatalogItem.State.UPDATE;
    holder.state.setEnabled(actionable);
    holder.itemView.setEnabled(actionable);
    holder.itemView.setOnClickListener(actionable ? v -> listener.onItem(item) : null);
  }

  @Override
  public int getItemCount() {
    return items.size();
  }

  static final class Holder extends RecyclerView.ViewHolder {
    final TextView title;
    final TextView subtitle;
    final TextView description;
    final TextView state;

    Holder(View view) {
      super(view);
      title = view.findViewById(R.id.title);
      subtitle = view.findViewById(R.id.subtitle);
      description = view.findViewById(R.id.description);
      state = view.findViewById(R.id.state);
    }
  }
}
