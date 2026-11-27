package com.neon.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/** Cyberpunk city. A cached still layer plus rain, traffic and glow that move with time. */
class Scene {
    private static final int PURPLE = 0xFFB026FF;
    private static final int CYAN = 0xFF00E5FF;
    private final boolean lock; // the lock version adds a portal ring and searchlights
    private final float density;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private Bitmap still;

    Scene(boolean lock, float density) {
        this.lock = lock;
        this.density = density;
    }

    void draw(Canvas c, int w, int h, long millis) {
        if (w <= 0 || h <= 0) return;
        if (still == null || still.getWidth() != w || still.getHeight() != h) build(w, h);
        c.drawBitmap(still, 0, 0, null);
        float t = millis / 1000f, d = density, street = h * 0.74f;
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);

        if (lock) {
            float cx = w / 2f, cy = h * 0.42f;
            for (int i = 0; i < 4; i++) { // rotating broken rings
                float r = w * (0.24f + 0.07f * i);
                oval.set(cx - r, cy - r, cx + r, cy + r);
                p.setStrokeWidth((4 - i) * d);
                p.setColor(i % 2 == 0 ? CYAN : PURPLE);
                float spin = (t * (18 + 9 * i) * (i % 2 == 0 ? 1 : -1)) % 360;
                for (int part = 0; part < 3; part++) {
                    c.drawArc(oval, spin + 120 * part, 40 + 15 * i, false, p);
                }
            }
            p.setStrokeWidth(26 * d);
            for (int i = 0; i < 2; i++) { // searchlights
                float swing = (float) Math.sin(t * 0.4f + i * 2.5f) * w * 0.4f;
                p.setColor(i == 0 ? 0x1800E5FF : 0x18B026FF);
                c.drawLine(w * (0.15f + 0.7f * i), street, w / 2f + swing, 0, p);
            }
        }

        // flying traffic
        p.setStrokeWidth(2 * d);
        for (int i = 0; i < 6; i++) {
            float speed = 0.07f + 0.025f * i;
            float x = ((t * speed + i * 0.37f) % 1.4f - 0.2f) * w;
            if (i % 2 == 1) x = w - x;
            float y = h * (0.30f + 0.055f * i);
            float tail = (i % 2 == 1 ? 1 : -1) * 34 * d;
            p.setColor(i % 2 == 0 ? CYAN : PURPLE);
            c.drawLine(x, y, x + tail * 0.3f, y, p);
            p.setAlpha(60);
            c.drawLine(x, y, x + tail, y, p);
        }

        // rain
        p.setStrokeWidth(d);
        Random rnd = new Random(11);
        for (int i = 0; i < (lock ? 90 : 60); i++) {
            float x = rnd.nextFloat() * w, speed = 0.5f + rnd.nextFloat() * 0.6f;
            float y = ((rnd.nextFloat() + t * speed) % 1f) * h;
            p.setColor(i % 3 == 0 ? 0x55B026FF : 0x4400E5FF);
            c.drawLine(x, y, x - 2 * d, y + 14 * d, p);
        }

        // ripples of light on the wet street
        for (int i = 0; i < 12; i++) {
            float k = (i / 12f + t * 0.12f) % 1f;
            float y = street + (h - street) * k * k;
            p.setColor(((int) (20 + 110 * k) << 24) | (CYAN & 0xFFFFFF));
            c.drawLine(0, y, w, y, p);
        }
    }

    private void build(int w, int h) {
        still = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(still);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random rnd = new Random(lock ? 42 : 5);
        float d = density, street = h * 0.74f;

        q.setShader(new LinearGradient(0, 0, 0, street,
                new int[]{0xFF020008, 0xFF16003A, lock ? 0xFF4A0A7A : 0xFF30105E},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, q);
        float cx = w * (lock ? 0.5f : 0.7f), cy = h * (lock ? 0.42f : 0.36f), r = w * 0.2f;
        q.setShader(new RadialGradient(cx, cy, r * 2.2f,
                new int[]{0xFF7DF6FF, 0x88B026FF, 0x00000000},
                new float[]{0f, 0.4f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r * 2.2f, q);
        q.setShader(null);

        // three rows of towers, nearer ones darker and shorter
        int[] bodies = {0xFF1B0840, 0xFF0E0428, 0xFF050112};
        for (int row = 0; row < 3; row++) {
            float x = -rnd.nextInt(30) * d;
            while (x < w) {
                float bw = (26 + rnd.nextInt(34)) * d;
                float top = street - h * (0.30f - 0.08f * row) * (0.35f + rnd.nextFloat() * 0.65f);
                q.setColor(bodies[row]);
                c.drawRect(x, top, x + bw, street, q);
                int glow = rnd.nextBoolean() ? CYAN : PURPLE;
                q.setColor(glow);
                c.drawRect(x, top, x + bw, top + 1.5f * d, q);
                if (rnd.nextInt(3) == 0) c.drawRect(x + bw / 2, top - 18 * d, x + bw / 2 + d, top, q);
                for (float wy = top + 8 * d; wy < street - 6 * d; wy += 9 * d) {
                    for (float wx = x + 5 * d; wx < x + bw - 5 * d; wx += 8 * d) {
                        if (rnd.nextInt(4) != 0) continue;
                        q.setColor((glow & 0xFFFFFF) | ((90 + 55 * row) << 24));
                        c.drawRect(wx, wy, wx + 3 * d, wy + 3 * d, q);
                    }
                }
                x += bw + rnd.nextInt(8) * d;
            }
        }

        q.setShader(new LinearGradient(0, street, 0, h, 0xFF22054A, 0xFF010005,
                Shader.TileMode.CLAMP));
        c.drawRect(0, street, w, h, q);
        q.setShader(null);
        q.setStrokeWidth(d);
        for (int i = -9; i <= 9; i++) {
            q.setColor(0x66B026FF);
            c.drawLine(w / 2f + i * w * 0.05f, street, w / 2f + i * w * 0.3f, h, q);
        }
        q.setStrokeWidth(2 * d);
        q.setColor(CYAN);
        c.drawLine(0, street, w, street, q);
    }
}
