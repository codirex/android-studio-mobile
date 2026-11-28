package org.codirex.asm.feature.filetree;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.codirex.asm.domain.filetree.FileKind;
import org.codirex.asm.domain.filetree.FileKinds;

/**
 * The icons of the file tree. The kind of a Java or Kotlin file (class, interface, enum...) is read
 * from its first lines on a worker thread; until it is known the plain kind shows, and the tree is
 * told to draw again.
 */
final class TreeIcons {

  private static final int HEAD_BYTES = 16 * 1024;
  private static final ExecutorService WORKER =
      Executors.newSingleThreadExecutor(
          r -> {
            Thread t = new Thread(r, "tree-icons");
            t.setDaemon(true);
            return t;
          });
  private static final Map<String, FileKind> KINDS = new ConcurrentHashMap<>();
  private static final Handler MAIN = new Handler(Looper.getMainLooper());

  private final Context context;
  private final Runnable changed;
  private boolean redrawPending;

  /** @param changed called on the main thread after kinds were learned */
  TreeIcons(Context context, Runnable changed) {
    this.context = context;
    this.changed = changed;
  }

  /** The icon of a file; {@code file} is where it is on the disk. */
  Drawable iconOf(File file, String name) {
    return draw(kindOf(file, name));
  }

  FileKind kindOf(File file, String name) {
    if (!FileKinds.needsContent(name)) {
      return FileKinds.byName(name);
    }
    String key = file.getPath() + "@" + file.lastModified();
    FileKind known = KINDS.get(key);
    if (known != null) {
      return known;
    }
    WORKER.execute(
        () -> {
          FileKind kind = FileKinds.byContent(name, head(file));
          if (!kind.equals(KINDS.put(key, kind))) {
            MAIN.post(this::redraw);
          }
        });
    return FileKinds.byName(name);
  }

  private void redraw() {
    if (redrawPending) {
      return;
    }
    redrawPending = true;
    MAIN.postDelayed(
        () -> {
          redrawPending = false;
          changed.run();
        },
        100);
  }

  private static String head(File file) {
    try (InputStream in = new FileInputStream(file)) {
      byte[] buffer = new byte[HEAD_BYTES];
      int n = in.read(buffer);
      return n <= 0 ? "" : new String(buffer, 0, n, StandardCharsets.UTF_8);
    } catch (IOException e) {
      return "";
    }
  }

  private Drawable draw(FileKind kind) {
    switch (kind) {
      case JAVA_CLASS:
        return new GlyphIcon(context, 0xFF4F8EF7, "C", false);
      case JAVA_INTERFACE:
        return new GlyphIcon(context, 0xFF2FB36D, "I", false);
      case JAVA_ENUM:
        return new GlyphIcon(context, 0xFFE8A23A, "E", false);
      case JAVA_ANNOTATION:
        return new GlyphIcon(context, 0xFF9B7CF0, "@", false);
      case JAVA_RECORD:
        return new GlyphIcon(context, 0xFF4F8EF7, "R", false);
      case KOTLIN_CLASS:
        return new GlyphIcon(context, 0xFFB45CF0, "C", false);
      case KOTLIN_INTERFACE:
        return new GlyphIcon(context, 0xFFB45CF0, "I", false);
      case KOTLIN_OBJECT:
        return new GlyphIcon(context, 0xFFB45CF0, "O", false);
      case KOTLIN_ENUM:
        return new GlyphIcon(context, 0xFFB45CF0, "E", false);
      case KOTLIN_FILE:
        return new GlyphIcon(context, 0xFFB45CF0, "Kt", true);
      case XML:
        return new GlyphIcon(context, 0xFFE8654A, "</>", true);
      case GRADLE:
        return new GlyphIcon(context, 0xFF1BA39C, "G", true);
      case GRADLE_KTS:
        return new GlyphIcon(context, 0xFF1BA39C, "Gk", true);
      default:
        return androidx.appcompat.content.res.AppCompatResources.getDrawable(
            context, R.drawable.ic_tree_file);
    }
  }
}
