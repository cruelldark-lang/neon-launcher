package com.neon.launcher;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/** Home screen with a page to its left that follows the finger, like Android's news feed. */
class Pager extends FrameLayout {
    private final View left, home;
    private final int slop;
    private float downX, downY, startShown, shown; // shown: 0 = home, 1 = left page
    private boolean dragging;
    private VelocityTracker speed;
    Runnable onOpened;

    Pager(Context c, View left, View home) {
        super(c);
        this.left = left;
        this.home = home;
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        addView(left, new LayoutParams(-1, -1));
        addView(home, new LayoutParams(-1, -1));
        left.setVisibility(INVISIBLE);
    }

    boolean atHome() { return shown == 0; }

    void open(boolean leftPage) { settle(leftPage ? 1 : 0); }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        place(shown);
    }

    private void place(float value) {
        shown = Math.max(0, Math.min(1, value));
        left.setVisibility(shown > 0 ? VISIBLE : INVISIBLE);
        left.setTranslationX((shown - 1) * getWidth());
        home.setTranslationX(shown * getWidth());
    }

    private void settle(float target) {
        left.animate().cancel();
        home.animate().cancel();
        shown = target;
        left.setVisibility(VISIBLE);
        left.animate().translationX((target - 1) * getWidth()).setDuration(220)
                .withEndAction(() -> place(shown)).start();
        home.animate().translationX(target * getWidth()).setDuration(220).start();
        if (target == 1 && onOpened != null) onOpened.run();
    }

    private void begin(MotionEvent e) {
        left.animate().cancel();
        home.animate().cancel();
        downX = e.getX();
        downY = e.getY();
        startShown = shown;
        dragging = false;
        if (speed != null) speed.recycle();
        speed = VelocityTracker.obtain();
        speed.addMovement(e);
    }

    private boolean horizontal(MotionEvent e) {
        float dx = e.getX() - downX, dy = e.getY() - downY;
        boolean usefulWay = (dx > 0 && startShown < 1) || (dx < 0 && startShown > 0);
        return usefulWay && Math.abs(dx) > slop && Math.abs(dx) > 1.3f * Math.abs(dy);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            begin(e);
        } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
            speed.addMovement(e);
            if (horizontal(e)) dragging = true;
        }
        return dragging;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) return true; // begun in onInterceptTouchEvent
        if (speed == null) return true;
        speed.addMovement(e);
        if (action == MotionEvent.ACTION_MOVE) {
            if (horizontal(e)) dragging = true;
            if (dragging) place(startShown + (e.getX() - downX) / getWidth());
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            if (dragging) {
                speed.computeCurrentVelocity(1000);
                float v = speed.getXVelocity();
                float limit = 400 * getResources().getDisplayMetrics().density;
                settle(Math.abs(v) > limit ? (v > 0 ? 1 : 0) : Math.round(shown));
            } else if (shown > 0 && shown < 1) {
                settle(Math.round(shown));
            }
            dragging = false;
        }
        return true;
    }
}
