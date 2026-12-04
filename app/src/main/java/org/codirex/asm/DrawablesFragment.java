package org.codirex.asm;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.codirex.asm.domain.layoutdesigner.DrawableCatalog;
import org.codirex.asm.feature.preview.DrawablePictures;
import org.codirex.asm.feature.preview.PreviewResult;
import org.codirex.asm.feature.preview.PreviewSession;

/**
 * The drawables of the project (ADR-0041), drawn by the platform with the resources and the theme of
 * the built app. Tapping an XML drawable opens it in {@link DrawableEditorFragment}. The app
 * composes it because features must not know each other (ADR-0010).
 */
public final class DrawablesFragment extends Fragment {

  private static final int TILE_DP = 88;
  private static final int MAX_FILES = 400;

  private final Handler handler = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final List<File> resDirs = new ArrayList<>();
  private final List<File> files = new ArrayList<>();
  private PreviewSession preview;
  private File projectDirectory;
  private int surface;
  private int field;
  private int outline;
  private int onSurface;
  private int muted;
  private LinearLayout page;
  private LinearLayout grid;
  private TextView banner;

  static DrawablesFragment newInstance() {
    return new DrawablesFragment();
  }

  private int dp(float value) {
    return (int) TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
  }

  private static int themeColor(Context context, String name, int fallback) {
    int id = context.getResources().getIdentifier(name, "attr", context.getPackageName());
    TypedValue value = new TypedValue();
    if (id == 0 || !context.getTheme().resolveAttribute(id, value, true)) {
      return fallback;
    }
    return value.type >= TypedValue.TYPE_FIRST_COLOR_INT && value.type <= TypedValue.TYPE_LAST_COLOR_INT
        ? value.data
        : fallback;
  }

  private GradientDrawable rounded(int fill, float radiusDp) {
    GradientDrawable shape = new GradientDrawable();
    shape.setColor(fill);
    shape.setCornerRadius(dp(radiusDp));
    shape.setStroke(dp(1), outline);
    return shape;
  }

  private ImageButton iconButton(Context context, int icon, int description) {
    ImageButton button = new ImageButton(context);
    button.setImageResource(icon);
    button.setContentDescription(getString(description));
    button.setImageTintList(ColorStateList.valueOf(onSurface));
    TypedValue ripple = new TypedValue();
    context.getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true);
    button.setBackgroundResource(ripple.resourceId);
    return button;
  }

  @Nullable
  @Override
  public View onCreateView(
      @NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
    Context context = requireContext();
    surface = themeColor(context, "colorSurfaceContainerHigh", 0xFF1C222B);
    field = themeColor(context, "colorSurfaceContainerHighest", 0xFF242B36);
    outline = themeColor(context, "colorOutlineVariant", 0xFF364050);
    onSurface = themeColor(context, "colorOnSurface", 0xFFE6EAF0);
    muted = (onSurface & 0x00FFFFFF) | 0x99000000;
    preview = new PreviewSession(context);

    page = new LinearLayout(context);
    page.setOrientation(LinearLayout.VERTICAL);
    page.setBackgroundColor(themeColor(context, "colorSurface", 0xFF0E1116));

    LinearLayout bar = new LinearLayout(context);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(4), 0, dp(4), 0);
    bar.setBackgroundColor(surface);
    bar.setElevation(dp(2));
    ImageButton back = iconButton(context, R.drawable.ic_designer_back, R.string.designer_back);
    back.setOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
    bar.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
    TextView title = new TextView(context);
    title.setText(R.string.drawables_title);
    title.setTextSize(15);
    title.setTypeface(Typeface.DEFAULT_BOLD);
    title.setTextColor(onSurface);
    bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    ImageButton add = iconButton(context, R.drawable.ic_designer_add, R.string.drawables_new);
    add.setOnClickListener(v -> chooseKind());
    bar.addView(add, new LinearLayout.LayoutParams(dp(44), dp(44)));
    page.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

    banner = new TextView(context);
    banner.setTextSize(12);
    banner.setTextColor(muted);
    banner.setPadding(dp(16), dp(8), dp(16), dp(8));
    banner.setVisibility(View.GONE);
    page.addView(banner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

    ScrollView scroll = new ScrollView(context);
    grid = new LinearLayout(context);
    grid.setOrientation(LinearLayout.VERTICAL);
    grid.setPadding(dp(8), dp(8), dp(8), dp(24));
    scroll.addView(grid, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
    return page;
  }

  @Override
  public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
    projectDirectory = ((DesignerFragment.Host) requireActivity()).designerProjectDirectory();
  }

  @Override
  public void onResume() {
    super.onResume();
    if (page != null && projectDirectory != null) {
      reload();
    }
  }

  // ---------------------------------------------------------------- listing

  private void reload() {
    final File project = projectDirectory;
    worker.execute(
        () -> {
          final List<File> dirs = new ArrayList<>();
          scan(project, 0, dirs);
          final List<File> found = new ArrayList<>();
          for (File res : dirs) {
            File[] kinds = res.listFiles();
            if (kinds == null) {
              continue;
            }
            java.util.Arrays.sort(kinds);
            for (File kind : kinds) {
              String name = kind.getName();
              if (!kind.isDirectory() || !(name.startsWith("drawable") || name.startsWith("mipmap"))) {
                continue;
              }
              File[] children = kind.listFiles();
              if (children == null) {
                continue;
              }
              java.util.Arrays.sort(children);
              for (File child : children) {
                String lower = child.getName().toLowerCase(Locale.ROOT);
                if (child.isFile()
                    && (lower.endsWith(".xml") || lower.endsWith(".png") || lower.endsWith(".webp")
                        || lower.endsWith(".jpg") || lower.endsWith(".jpeg"))
                    && found.size() < MAX_FILES) {
                  found.add(child);
                }
              }
            }
          }
          handler.post(
              () -> {
                if (page == null) {
                  return;
                }
                resDirs.clear();
                resDirs.addAll(dirs);
                files.clear();
                files.addAll(found);
                showGrid(null);
                if (!files.isEmpty()) {
                  draw();
                }
              });
        });
  }

  private static void scan(File dir, int depth, List<File> out) {
    File[] children = dir.listFiles();
    if (children == null || depth > 7) {
      return;
    }
    for (File child : children) {
      String name = child.getName();
      if (!child.isDirectory() || name.equals("build") || name.startsWith(".") || name.equals("node_modules")) {
        continue;
      }
      File parent = child.getParentFile();
      if (name.equals("res") && parent != null && parent.getName().equals("main")) {
        out.add(child);
      } else {
        scan(child, depth + 1, out);
      }
    }
  }

  private void draw() {
    banner.setVisibility(View.GONE);
    preview.renderDrawables(
        files,
        null,
        null,
        TILE_DP,
        false,
        pictures -> {
          if (page == null) {
            return;
          }
          if (pictures.failure == PreviewResult.Failure.NEEDS_BUILD) {
            say(getString(R.string.designer_needs_build));
          } else if (pictures.failure == PreviewResult.Failure.FAILED) {
            say(getString(R.string.designer_preview_failed, abbreviate(pictures.message)));
          } else if (!pictures.message.isEmpty()) {
            say(getString(R.string.drawables_link_failed, abbreviate(pictures.message)));
          }
          showGrid(pictures);
        });
  }

  private void say(String message) {
    banner.setText(message);
    banner.setVisibility(View.VISIBLE);
  }

  private static String abbreviate(String message) {
    return message.length() > 200 ? message.substring(0, 200) + "…" : message;
  }

  private void showGrid(@Nullable DrawablePictures pictures) {
    grid.removeAllViews();
    if (files.isEmpty()) {
      TextView empty = new TextView(requireContext());
      empty.setText(projectDirectory != null && projectDirectory.isDirectory() ? R.string.drawables_empty : R.string.drawables_no_project);
      empty.setTextColor(muted);
      empty.setGravity(Gravity.CENTER);
      empty.setPadding(dp(16), dp(48), dp(16), dp(16));
      grid.addView(empty);
      return;
    }
    int columns = Math.max(3, getResources().getConfiguration().screenWidthDp / (TILE_DP + 24));
    LinearLayout row = null;
    for (int i = 0; i < files.size(); i++) {
      if (i % columns == 0) {
        row = new LinearLayout(requireContext());
        grid.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
      }
      DrawablePictures.Item item = null;
      if (pictures != null) {
        for (DrawablePictures.Item candidate : pictures.items) {
          if (candidate.file.equals(files.get(i))) {
            item = candidate;
            break;
          }
        }
      }
      row.addView(cell(files.get(i), item), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
    }
    int rest = files.size() % columns;
    if (rest != 0 && row != null) {
      for (int i = rest; i < columns; i++) {
        row.addView(new View(requireContext()), new LinearLayout.LayoutParams(0, 1, 1));
      }
    }
  }

  private View cell(final File file, @Nullable DrawablePictures.Item item) {
    Context context = requireContext();
    LinearLayout cell = new LinearLayout(context);
    cell.setOrientation(LinearLayout.VERTICAL);
    cell.setGravity(Gravity.CENTER_HORIZONTAL);
    cell.setPadding(dp(4), dp(6), dp(4), dp(6));
    ImageView image = new ImageView(context);
    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
    image.setBackground(rounded(field, 10));
    boolean failed = item != null && item.bitmap == null;
    if (item != null && item.bitmap != null) {
      Bitmap strip = item.bitmap;
      int width = item.tiles > 1 ? strip.getWidth() / item.tiles : strip.getWidth();
      image.setImageBitmap(width == strip.getWidth() ? strip : Bitmap.createBitmap(strip, 0, 0, width, strip.getHeight()));
    }
    cell.addView(image, new LinearLayout.LayoutParams(dp(TILE_DP), dp(TILE_DP)));
    TextView name = new TextView(context);
    String fileName = file.getName();
    name.setText(fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName);
    name.setTextSize(11);
    name.setTextColor(failed ? 0xFFFF5252 : onSurface);
    name.setSingleLine(true);
    name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
    name.setGravity(Gravity.CENTER);
    cell.addView(name, new LinearLayout.LayoutParams(dp(TILE_DP), ViewGroup.LayoutParams.WRAP_CONTENT));
    TextView dir = new TextView(context);
    dir.setText(file.getParentFile() == null ? "" : file.getParentFile().getName());
    dir.setTextSize(10);
    dir.setTextColor(muted);
    dir.setSingleLine(true);
    dir.setGravity(Gravity.CENTER);
    cell.addView(dir, new LinearLayout.LayoutParams(dp(TILE_DP), ViewGroup.LayoutParams.WRAP_CONTENT));
    final String error = item == null ? "" : item.error;
    cell.setOnClickListener(
        v -> {
          if (!file.getName().endsWith(".xml")) {
            Toast.makeText(requireContext(), R.string.drawables_not_editable, Toast.LENGTH_SHORT).show();
          } else if (!error.isEmpty()) {
            Toast.makeText(requireContext(), abbreviate(error), Toast.LENGTH_LONG).show();
            open(file);
          } else {
            open(file);
          }
        });
    return cell;
  }

  private void open(File file) {
    String relative = projectDirectory.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/');
    requireActivity()
        .getSupportFragmentManager()
        .beginTransaction()
        .replace(R.id.container, DrawableEditorFragment.newInstance(relative))
        .addToBackStack(null)
        .commit();
  }

  // ---------------------------------------------------------------- new drawable

  private void chooseKind() {
    if (resDirs.isEmpty()) {
      Toast.makeText(requireContext(), R.string.drawables_no_project, Toast.LENGTH_SHORT).show();
      return;
    }
    final String[] kinds = DrawableCatalog.KINDS;
    new AlertDialog.Builder(requireContext())
        .setTitle(R.string.drawables_new)
        .setItems(kinds, (d, which) -> askName(kinds[which]))
        .show();
  }

  private File targetResDirectory() {
    for (File dir : resDirs) {
      if (dir.getPath().contains("/app/")) {
        return dir;
      }
    }
    return resDirs.get(0);
  }

  private void askName(final String kind) {
    final EditText input = new EditText(requireContext());
    input.setHint(R.string.drawables_name);
    input.setSingleLine(true);
    input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    new AlertDialog.Builder(requireContext())
        .setTitle(kind)
        .setView(input)
        .setNegativeButton(R.string.resources_cancel, null)
        .setPositiveButton(R.string.resources_save, (d, which) -> create(kind, input.getText().toString().trim()))
        .show();
  }

  private void create(final String kind, String rawName) {
    final String name = rawName.endsWith(".xml") ? rawName.substring(0, rawName.length() - 4) : rawName;
    if (!name.matches("[a-z][a-z0-9_]*")) {
      Toast.makeText(requireContext(), R.string.drawables_bad_name, Toast.LENGTH_LONG).show();
      return;
    }
    final File file = new File(new File(targetResDirectory(), "drawable"), name + ".xml");
    if (file.exists()) {
      Toast.makeText(requireContext(), R.string.drawables_exists, Toast.LENGTH_LONG).show();
      return;
    }
    final String text = DrawableCatalog.template(kind);
    worker.execute(
        () -> {
          boolean ok = true;
          try {
            file.getParentFile().mkdirs();
            Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
          } catch (IOException e) {
            ok = false;
          }
          final boolean done = ok;
          handler.post(
              () -> {
                if (page == null) {
                  return;
                }
                if (!done) {
                  Toast.makeText(requireContext(), R.string.resources_failed, Toast.LENGTH_LONG).show();
                  return;
                }
                String relative =
                    projectDirectory.toPath().relativize(file.toPath()).toString().replace(File.separatorChar, '/');
                ((DesignerFragment.Host) requireActivity()).designerChanged(relative);
                open(file);
              });
        });
  }

  @Override
  public void onDestroyView() {
    handler.removeCallbacksAndMessages(null);
    page = null;
    grid = null;
    banner = null;
    super.onDestroyView();
  }

  @Override
  public void onDestroy() {
    worker.shutdown();
    if (preview != null) {
      preview.close();
    }
    super.onDestroy();
  }
}
