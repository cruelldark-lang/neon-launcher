package com.neon.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/** Gradient arc showing the charge level. */
public class BatteryRing extends View {
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private int percent;

    public BatteryRing(Context c) {
        super(c);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(0xFFFFFFFF);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    void setPercent(int value) {
        percent = value;
        setContentDescription("Battery " + value + "%");
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float size = Math.min(getWidth(), getHeight());
        float stroke = size * 0.08f, half = size / 2 - stroke;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        oval.set(cx - half, cy - half, cx + half, cy + half);
        arc.setStrokeWidth(stroke);
        arc.setShader(null);
        arc.setColor(0x33FFFFFF);
        c.drawArc(oval, 135, 270, false, arc);
        arc.setColor(0xFFFFFFFF);
        arc.setShader(new LinearGradient(oval.left, 0, oval.right, 0,
                0xFFB026FF, 0xFF00E5FF, Shader.TileMode.CLAMP));
        c.drawArc(oval, 135, 270 * percent / 100f, false, arc);
        text.setTextSize(size * 0.24f);
        c.drawText(percent + "%", cx, cy + size * 0.08f, text);
        text.setTextSize(size * 0.12f);
        c.drawText("Battery", cx, cy + size * 0.34f, text);
    }
}
