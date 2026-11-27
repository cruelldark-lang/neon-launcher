package com.neon.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Cut-corner panel with a glowing gradient outline. */
class NeonFrame extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int from, to;
    private final float cut, density;

    NeonFrame(int from, int to, float cut, float density) {
        this(from, to, cut, density, 0xB306000F);
    }

    NeonFrame(int from, int to, float cut, float density, int background) {
        this.from = from;
        this.to = to;
        this.cut = cut;
        this.density = density;
        fill.setColor(background);
        edge.setStyle(Paint.Style.STROKE);
    }

    @Override protected void onBoundsChange(Rect b) {
        float in = 4 * density;
        float l = b.left + in, t = b.top + in, r = b.right - in, u = b.bottom - in;
        float c = Math.min(cut, Math.min(r - l, u - t) / 3);
        path.reset();
        path.moveTo(l + c, t);
        path.lineTo(r - c, t);
        path.lineTo(r, t + c);
        path.lineTo(r, u - c);
        path.lineTo(r - c, u);
        path.lineTo(l + c, u);
        path.lineTo(l, u - c);
        path.lineTo(l, t + c);
        path.close();
        edge.setShader(new LinearGradient(l, t, r, t, from, to, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas canvas) {
        canvas.drawPath(path, fill);
        float[] widths = {7, 4, 1.5f};
        int[] alphas = {35, 80, 255};
        for (int i = 0; i < widths.length; i++) {
            edge.setStrokeWidth(widths[i] * density);
            edge.setAlpha(alphas[i]);
            canvas.drawPath(path, edge);
        }
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter filter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
