package com.neon.launcher;

import android.graphics.Canvas;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

/** The same city as an Android live wallpaper. */
public class NeonWallpaperService extends WallpaperService {
    @Override public Engine onCreateEngine() {
        return new CityEngine();
    }

    private class CityEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Scene scene = new Scene(false, getResources().getDisplayMetrics().density);
        private boolean visible;
        private int width, height;
        private final Runnable frame = this::drawFrame;

        @Override public void onVisibilityChanged(boolean on) {
            visible = on;
            handler.removeCallbacks(frame);
            if (on) drawFrame();
        }

        @Override public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            width = w;
            height = h;
            handler.removeCallbacks(frame);
            drawFrame();
        }

        @Override public void onSurfaceDestroyed(SurfaceHolder holder) {
            visible = false;
            handler.removeCallbacks(frame);
        }

        private void drawFrame() {
            SurfaceHolder holder = getSurfaceHolder();
            Canvas c = holder.lockHardwareCanvas();
            if (c != null) {
                try {
                    scene.draw(c, width, height, SystemClock.uptimeMillis());
                } finally {
                    holder.unlockCanvasAndPost(c);
                }
            }
            if (visible) handler.postDelayed(frame, 40);
        }
    }
}
