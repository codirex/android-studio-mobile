package org.codirex.asm.feature.preview;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Process;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Renders layouts of the built project in a process of its own (ADR-0040). The work happens on the
 * main thread of this process, as views want it; a Binder thread waits for it.
 */
public final class PreviewService extends Service {

  private static final long TIMEOUT_SECONDS = 25;

  private final Handler main = new Handler(Looper.getMainLooper());

  static Intent intent(Context context) {
    return new Intent(context, PreviewService.class);
  }

  @Override
  public IBinder onBind(Intent intent) {
    final Context app = getApplicationContext();
    return new IPreviewService.Stub() {
      @Override
      public Bundle render(final Bundle request) {
        final Bundle[] result = new Bundle[1];
        final CountDownLatch done = new CountDownLatch(1);
        main.post(
            () -> {
              try {
                result[0] = PreviewRenderer.render(app, request);
              } finally {
                done.countDown();
              }
            });
        try {
          if (done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS) && result[0] != null) {
            return result[0];
          }
        } catch (InterruptedException e) {
          Thread.currentThread().interrupt();
        }
        Bundle failed = new Bundle();
        failed.putBoolean(PreviewProtocol.OK, false);
        failed.putBoolean(PreviewProtocol.TIMEOUT, true);
        failed.putString(PreviewProtocol.ERROR, "a view took too long to be created or drawn");
        return failed;
      }

      @Override
      public void quit() {
        Process.killProcess(Process.myPid());
      }
    };
  }
}
