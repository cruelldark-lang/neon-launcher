package com.neon.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;

/** Animated background of the home screen. Moves only while the launcher is in front. */
public class Wallpaper extends View {
    private final Scene scene;
    private boolean running;

    public Wallpaper(Context c) {
        super(c);
        scene = new Scene(false, getResources().getDisplayMetrics().density);
    }

    void setRunning(boolean on) {
        running = on;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        scene.draw(c, getWidth(), getHeight(), SystemClock.uptimeMillis());
        if (running) postInvalidateDelayed(40);
    }
}
