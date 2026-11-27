package com.neon.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** Animated perspective grid and horizon glow. Animates only while visible. */
public class GridBackground extends View {
    private final Paint sky = new Paint();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean running;
    private float phase;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            phase = (phase + 0.02f) % 1f;
            invalidate();
            postDelayed(this, 50); // 20 fps is smooth enough and easy on battery
        }
    };

    public GridBackground(Context c) { super(c); }

    public void setRunning(boolean on) {
        removeCallbacks(tick);
        running = on;
        if (on) post(tick);
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        sky.setShader(new LinearGradient(0, 0, 0, h,
                new int[]{0xFF05000A, 0xFF2A0050, 0xFF08000F, 0xFF14002A},
                new float[]{0f, 0.65f, 0.66f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), horizon = h * 0.65f;
        float d = getResources().getDisplayMetrics().density;
        c.drawRect(0, 0, w, h, sky);

        line.setStrokeWidth(d);
        for (int i = -10; i <= 10; i++) {
            line.setColor(0x70B026FF);
            c.drawLine(w / 2 + i * w * 0.04f, horizon, w / 2 + i * w * 0.28f, h, line);
        }
        for (int i = 0; i < 10; i++) {
            float t = (i + phase) / 10f;
            float y = horizon + (h - horizon) * t * t;
            line.setColor(((int) (40 + 150 * t) << 24) | 0x00B026FF);
            c.drawLine(0, y, w, y, line);
        }
        // glowing horizon: wide faint strokes under a thin white core
        int[] colors = {0x22B026FF, 0x55B026FF, 0xCCB026FF, 0xFFFFFFFF};
        float[] widths = {18, 9, 4, 1};
        for (int i = 0; i < colors.length; i++) {
            line.setColor(colors[i]);
            line.setStrokeWidth(widths[i] * d);
            c.drawLine(0, horizon, w, horizon, line);
        }
    }
}
