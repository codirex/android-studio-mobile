package org.codirex.asm.feature.preview;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.codirex.asm.domain.layoutdesigner.OverlayReferences;
import org.codirex.asm.terminal.protocol.ITerminalService;
import org.codirex.asm.terminal.view.TerminalConnection;

/**
 * Asks for the real preview of a layout (ADR-0040): finds the built APK of the project, links the
 * layout as it is now (saved or not) into an overlay with aapt2, and has the preview process render
 * it. One request at a time; a newer one makes the older answer useless, so the caller should drop
 * results that are not for its latest request.
 */
public final class PreviewSession {

  /** Called on the main thread. */
  public interface Callback {
    void onResult(PreviewResult result);
  }

  private static final int CONNECT_SECONDS = 10;

  private final Context app;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private final Object lock = new Object();
  private IPreviewService service;
  private boolean bound;
  private int serial;

  private final ServiceConnection connection =
      new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
          synchronized (lock) {
            service = IPreviewService.Stub.asInterface(binder);
            lock.notifyAll();
          }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
          synchronized (lock) {
            service = null;
          }
        }
      };

  public PreviewSession(Context context) {
    this.app = context.getApplicationContext();
  }

  /**
   * @param layoutFile the layout file in the project
   * @param xml the text of the layout to show
   * @param widthDp the width of the screen to draw, in dp; {@code heightDp} its height
   * @param theme a style name, or null for the theme of the manifest
   */
  public void render(
      final File layoutFile,
      final String xml,
      final int widthDp,
      final int heightDp,
      final String theme,
      final boolean night,
      final Callback callback) {
    worker.execute(
        () -> {
          final PreviewResult result = run(layoutFile, xml, widthDp, heightDp, theme, night);
          main.post(() -> callback.onResult(result));
        });
  }

  /** Lets go of the preview process. */
  public void close() {
    worker.execute(
        () -> {
          synchronized (lock) {
            if (bound) {
              bound = false;
              app.unbindService(connection);
              service = null;
            }
          }
        });
    worker.shutdown();
  }

  /** The newest debug APK of the module that holds the layout, or null. */
  static File findApk(File layoutFile) {
    File dir = layoutFile.getParentFile();
    for (int i = 0; dir != null && i < 8; i++, dir = dir.getParentFile()) {
      File[] apks = new File(dir, "build/outputs/apk/debug").listFiles();
      if (apks == null) {
        continue;
      }
      File best = null;
      for (File apk : apks) {
        if (apk.getName().endsWith(".apk") && (best == null || apk.lastModified() > best.lastModified())) {
          best = apk;
        }
      }
      if (best != null) {
        return best;
      }
    }
    return null;
  }

  private PreviewResult run(File layoutFile, String xml, int widthDp, int heightDp, String theme, boolean night) {
    File apk = findApk(layoutFile);
    if (apk == null) {
      return PreviewResult.failed(PreviewResult.Failure.NEEDS_BUILD, "");
    }
    try {
      PackageInfo info = app.getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
      if (info == null) {
        return PreviewResult.failed(PreviewResult.Failure.FAILED, "the built APK cannot be read");
      }
      File layoutDir = layoutFile.getParentFile();
      File projectDir = layoutFile;
      for (File dir = layoutFile.getParentFile(); dir != null; dir = dir.getParentFile()) {
        if (dir.getParentFile() != null && dir.getParentFile().getName().equals("projects")) {
          projectDir = dir;
          break;
        }
      }
      File work = new File(new File(app.getCacheDir(), "preview"), safe(projectDir.getName()));
      deleteTree(new File(work, "res"));
      File res = new File(new File(work, "res"), layoutDir.getName());
      if (!res.mkdirs() && !res.isDirectory()) {
        return PreviewResult.failed(PreviewResult.Failure.FAILED, "cannot write " + res);
      }
      Files.write(
          new File(res, layoutFile.getName()).toPath(),
          OverlayReferences.qualify(xml, info.packageName).getBytes(StandardCharsets.UTF_8));

      String linked = link(work, apk);
      if (!linked.isEmpty()) {
        return PreviewResult.failed(PreviewResult.Failure.FAILED, linked);
      }
      int number;
      synchronized (lock) {
        number = ++serial;
      }
      File overlay = new File(work, "overlay-" + number + ".apk");
      Files.copy(new File(work, "overlay.apk").toPath(), overlay.toPath(), StandardCopyOption.REPLACE_EXISTING);
      File png = new File(work, "render-" + number + ".png");
      for (File old : work.listFiles()) {
        String name = old.getName();
        if ((name.startsWith("overlay-") || name.startsWith("render-"))
            && !name.equals(overlay.getName())
            && !name.equals(png.getName())) {
          old.delete();
        }
      }

      float density = app.getResources().getDisplayMetrics().density;
      Bundle request = new Bundle();
      request.putString(PreviewProtocol.BASE_APK, apk.getPath());
      request.putString(PreviewProtocol.OVERLAY_APK, overlay.getPath());
      request.putString(PreviewProtocol.LAYOUT_FILE, "res/" + layoutDir.getName() + "/" + layoutFile.getName());
      if (theme != null) {
        request.putString(PreviewProtocol.THEME, theme);
      }
      request.putInt(PreviewProtocol.WIDTH_PX, Math.round(widthDp * density));
      request.putInt(PreviewProtocol.HEIGHT_PX, Math.round(heightDp * density));
      request.putInt(PreviewProtocol.DPI, Math.round(density * 160));
      request.putBoolean(PreviewProtocol.NIGHT, night);
      request.putString(PreviewProtocol.OUT_PNG, png.getPath());

      Bundle answer = call(request);
      if (!answer.getBoolean(PreviewProtocol.OK)) {
        return PreviewResult.failed(PreviewResult.Failure.FAILED, answer.getString(PreviewProtocol.ERROR, ""));
      }
      Bitmap bitmap = BitmapFactory.decodeFile(png.getPath());
      if (bitmap == null) {
        return PreviewResult.failed(PreviewResult.Failure.FAILED, "the picture cannot be read");
      }
      return new PreviewResult(
          PreviewResult.Failure.NONE,
          "",
          bitmap,
          answer.getIntArray(PreviewProtocol.ORDERS),
          answer.getIntArray(PreviewProtocol.RECTS),
          answer.getString(PreviewProtocol.THEME_NAME));
    } catch (IOException | RemoteException | IllegalStateException | IllegalArgumentException e) {
      return PreviewResult.failed(PreviewResult.Failure.FAILED, String.valueOf(e.getMessage()));
    }
  }

  private Bundle call(Bundle request) throws RemoteException, IOException {
    IPreviewService connected = connectPreview();
    Bundle answer = connected.render(request);
    if (answer != null && answer.getBoolean(PreviewProtocol.TIMEOUT)) {
      connected.quit();
    }
    if (answer == null) {
      throw new IOException("the preview process gave no answer");
    }
    return answer;
  }

  private IPreviewService connectPreview() throws IOException {
    synchronized (lock) {
      if (service != null && service.asBinder().isBinderAlive()) {
        return service;
      }
      service = null;
      if (!bound) {
        bound = app.bindService(PreviewService.intent(app), connection, Context.BIND_AUTO_CREATE);
        if (!bound) {
          throw new IOException("the preview process cannot be started");
        }
      }
      long end = System.currentTimeMillis() + CONNECT_SECONDS * 1000L;
      try {
        while (service == null && System.currentTimeMillis() < end) {
          lock.wait(200);
        }
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      if (service == null) {
        throw new IOException("the preview process did not start");
      }
      return service;
    }
  }

  /** Has the terminal service link the overlay; returns "" or the reason it failed. */
  private String link(File work, File apk) {
    final ITerminalService[] terminal = new ITerminalService[1];
    final CountDownLatch connected = new CountDownLatch(1);
    final TerminalConnection terminalConnection =
        new TerminalConnection(
            app,
            new TerminalConnection.Listener() {
              @Override
              public void onConnected(ITerminalService connectedService) {
                terminal[0] = connectedService;
                connected.countDown();
              }

              @Override
              public void onDisconnected() {
                connected.countDown();
              }
            });
    main.post(terminalConnection::connect);
    try {
      if (!connected.await(CONNECT_SECONDS, TimeUnit.SECONDS) || terminal[0] == null) {
        return "the terminal service is not available";
      }
      return terminal[0].buildOverlay(work.getPath(), apk.getPath());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return "interrupted";
    } catch (RemoteException | IllegalArgumentException e) {
      return String.valueOf(e.getMessage());
    } finally {
      main.post(terminalConnection::disconnect);
    }
  }

  private static String safe(String name) {
    return name.replaceAll("[^A-Za-z0-9_.-]", "_");
  }

  private static void deleteTree(File file) {
    File[] children = file.listFiles();
    if (children != null) {
      for (File child : children) {
        deleteTree(child);
      }
    }
    file.delete();
  }
}
