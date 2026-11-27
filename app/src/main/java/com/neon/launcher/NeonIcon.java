package com.neon.launcher;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;

/** Redraws an app icon as a translucent cyan tile with a purple-to-cyan outline. */
class NeonIcon {
    private static final int SIZE = 192;

    static Drawable make(Resources res, Drawable source) {
        Bitmap tile = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(tile);
        NeonFrame frame = new NeonFrame(0xFFB026FF, 0xFF00E5FF, SIZE * 0.24f, SIZE / 60f,
                0x4000E5FF);
        frame.setBounds(0, 0, SIZE, SIZE);
        frame.draw(c);

        Drawable mono = null;
        if (Build.VERSION.SDK_INT >= 33 && source instanceof AdaptiveIconDrawable) {
            mono = ((AdaptiveIconDrawable) source).getMonochrome();
        }
        Bitmap glyph = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(glyph);
        if (mono != null) {
            // single-colour version supplied by the app: fill it with a gradient
            mono = mono.mutate();
            int edge = Math.round(SIZE * 0.04f);
            mono.setBounds(-edge, -edge, SIZE + edge, SIZE + edge);
            mono.draw(g);
            Paint tint = new Paint();
            tint.setShader(new LinearGradient(0, SIZE, SIZE, 0,
                    0xFFD58CFF, 0xFF7DF6FF, Shader.TileMode.CLAMP));
            tint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
            g.drawRect(0, 0, SIZE, SIZE, tint);
            c.drawBitmap(glyph, 0, 0, null);
        } else {
            // otherwise map dark-to-light onto purple-to-cyan, slightly see-through
            Drawable d = source.mutate();
            int in = Math.round(SIZE * 0.2f);
            d.setBounds(in, in, SIZE - in, SIZE - in);
            d.draw(g);
            float[] dark = {95, 10, 175};
            float[] light = {170, 255, 255};
            float[] m = new float[20];
            for (int row = 0; row < 3; row++) {
                float k = (light[row] - dark[row]) / 255f;
                m[row * 5] = 0.299f * k;
                m[row * 5 + 1] = 0.587f * k;
                m[row * 5 + 2] = 0.114f * k;
                m[row * 5 + 4] = dark[row];
            }
            m[18] = 0.88f;
            Paint recolor = new Paint(Paint.FILTER_BITMAP_FLAG);
            recolor.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(m)));
            c.drawBitmap(glyph, 0, 0, recolor);
        }
        return new BitmapDrawable(res, tile);
    }
}
