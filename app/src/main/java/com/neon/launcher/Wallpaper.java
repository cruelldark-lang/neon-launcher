package com.neon.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Random;

/** Static scene: stars, ringed-light planet, mountains and water. Redrawn only on resize. */
public class Wallpaper extends View {
    private static final int PURPLE = 0xFFB026FF;
    private static final int CYAN = 0xFF00E5FF;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public Wallpaper(Context c) { super(c); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float d = getResources().getDisplayMetrics().density;
        float shore = h * 0.66f;
        Random rnd = new Random(7); // same picture every time

        c.drawColor(0xFF03000A);
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 90; i++) {
            p.setColor(((40 + rnd.nextInt(150)) << 24) | 0xFFFFFF);
            c.drawCircle(rnd.nextFloat() * w, rnd.nextFloat() * shore, d * (0.4f + rnd.nextFloat()), p);
        }

        // planet: halo, dark body, bright gradient rim
        float cx = w * 0.57f, cy = h * 0.58f, r = w * 0.36f;
        p.setColor(0xFFFFFFFF);
        p.setShader(new RadialGradient(cx, cy, r * 1.35f,
                new int[]{0x00000000, 0x886A22FF, 0x00000000},
                new float[]{0.68f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 1.35f, p);
        p.setShader(new RadialGradient(cx, cy - r * 0.2f, r * 1.3f,
                new int[]{0xFF050014, 0xFF0A1245, 0xFF007FA8},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setShader(new LinearGradient(cx - r, 0, cx + r, 0, PURPLE, CYAN, Shader.TileMode.CLAMP));
        for (int i = 0; i < 3; i++) {
            p.setAlpha(i == 2 ? 255 : 40 + 40 * i);
            p.setStrokeWidth((i == 2 ? 2 : 12 - 6 * i) * d);
            c.drawCircle(cx, cy, r, p);
        }
        p.setAlpha(255);
        p.setShader(null);

        // mountains: two layers, highest at the edges
        range(c, rnd, w, shore, h * 0.17f, 0xFF17063A, 0xAAB026FF, d);
        range(c, rnd, w, shore, h * 0.11f, 0xFF07021A, 0xAA00E5FF, d);

        // water and reflections
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, shore, 0, h,
                new int[]{0xFF180B4A, 0xFF05001A, 0xFF010005},
                new float[]{0f, 0.35f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, shore, w, h, p);
        p.setShader(null);
        p.setStrokeWidth(d);
        for (int i = 0; i < 110; i++) {
            float depth = rnd.nextFloat();
            float y = shore + depth * (h - shore) * 0.75f;
            float x = rnd.nextFloat() * w;
            float len = (4 + rnd.nextInt(30)) * d;
            int alpha = (int) (170 * (1 - depth));
            p.setColor((alpha << 24) | ((x < w / 2 ? PURPLE : CYAN) & 0xFFFFFF));
            c.drawLine(x - len / 2, y, x + len / 2, y, p);
        }
    }

    private void range(Canvas c, Random rnd, float w, float base, float height,
                       int body, int ridge, float d) {
        Path top = new Path();
        int steps = 24;
        for (int i = 0; i <= steps; i++) {
            float x = w * i / steps;
            float side = Math.abs(i - steps / 2f) / (steps / 2f); // 0 centre, 1 edge
            float jag = (i % 2 == 0 ? 1f : 0.65f) * (0.75f + rnd.nextFloat() * 0.25f);
            float y = base - height * (0.08f + 0.92f * side) * jag;
            if (i == 0) top.moveTo(x, y); else top.lineTo(x, y);
        }
        Path shape = new Path(top);
        shape.lineTo(w, base);
        shape.lineTo(0, base);
        shape.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(body);
        c.drawPath(shape, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(d);
        p.setColor(ridge);
        c.drawPath(top, p);
    }
}
