package org.codirex.asm.feature.filetree;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import java.io.File;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.codirex.asm.domain.filetree.FileTree;
import org.codirex.asm.feature.filetree.databinding.ItemTreeRowBinding;

/** The visible rows of the file tree, indented by depth. */
final class FileTreeAdapter extends ListAdapter<FileTree.Row, FileTreeAdapter.Holder> {

  private static final DiffUtil.ItemCallback<FileTree.Row> DIFF =
      new DiffUtil.ItemCallback<FileTree.Row>() {
        @Override
        public boolean areItemsTheSame(@NonNull FileTree.Row a, @NonNull FileTree.Row b) {
          return a.node().path().equals(b.node().path());
        }

        @Override
        public boolean areContentsTheSame(@NonNull FileTree.Row a, @NonNull FileTree.Row b) {
          return a.equals(b);
        }
      };

  private final Consumer<FileTree.Row> onClick;
  private final BiConsumer<View, FileTree.Row> onLongClick;

  private final File projectRoot;
  private final TreeIcons icons;

  FileTreeAdapter(
      Context context,
      File projectRoot,
      Consumer<FileTree.Row> onClick,
      BiConsumer<View, FileTree.Row> onLongClick) {
    super(DIFF);
    this.onClick = onClick;
    this.onLongClick = onLongClick;
    this.projectRoot = projectRoot;
    this.icons = new TreeIcons(context.getApplicationContext(), this::notifyKindsLearned);
  }

  private void notifyKindsLearned() {
    notifyItemRangeChanged(0, getItemCount());
  }

  /**
   * The width the rows need to show every name whole, so the list can be wider than the screen and
   * scroll sideways. Counts the same parts as the row: padding, indent, chevron, icon, gap, name.
   */
  static int widestRowPx(Context context, List<FileTree.Row> rows) {
    float density = context.getResources().getDisplayMetrics().density;
    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    paint.setTextSize(16 * context.getResources().getConfiguration().fontScale * density);
    int indent = context.getResources().getDimensionPixelSize(R.dimen.tree_indent);
    float widest = 0;
    for (FileTree.Row row : rows) {
      float width =
          (8 + 24 + 4 + 24 + 12 + 16) * density
              + indent * row.depth()
              + paint.measureText(row.node().name());
      widest = Math.max(widest, width);
    }
    return (int) Math.ceil(widest);
  }

  @NonNull
  @Override
  public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
    return new Holder(
        ItemTreeRowBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
  }

  @Override
  public void onBindViewHolder(@NonNull Holder holder, int position) {
    holder.bind(getItem(position), onClick, onLongClick, projectRoot, icons);
  }

  static final class Holder extends RecyclerView.ViewHolder {

    private final ItemTreeRowBinding binding;

    Holder(ItemTreeRowBinding binding) {
      super(binding.getRoot());
      this.binding = binding;
    }

    void bind(
        FileTree.Row row,
        Consumer<FileTree.Row> onClick,
        BiConsumer<View, FileTree.Row> onLongClick,
        File projectRoot,
        TreeIcons icons) {
      Context context = binding.getRoot().getContext();
      int indent = context.getResources().getDimensionPixelSize(R.dimen.tree_indent) * row.depth();
      ViewGroup.LayoutParams params = binding.indent.getLayoutParams();
      params.width = indent;
      binding.indent.setLayoutParams(params);

      boolean directory = row.node().isDirectory();
      binding.chevron.setVisibility(directory ? View.VISIBLE : View.INVISIBLE);
      binding.chevron.setRotation(row.isExpanded() ? 90f : 0f);
      if (directory) {
        binding.icon.setImageResource(R.drawable.ic_tree_folder);
      } else {
        binding.icon.setImageDrawable(
            icons.iconOf(new File(projectRoot, row.node().path()), row.node().name()));
      }
      binding.name.setText(row.node().name());
      binding.getRoot().setOnClickListener(v -> onClick.accept(row));
      binding.getRoot()
          .setOnLongClickListener(
              v -> {
                onLongClick.accept(v, row);
                return true;
              });
    }
  }
}
