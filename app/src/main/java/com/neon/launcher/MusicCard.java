package com.neon.launcher;

import android.content.Context;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Music card: opens YouTube Music and sends playback buttons. Needs no permissions. */
class MusicCard extends LinearLayout {
    static final String PACKAGE = "com.google.android.apps.youtube.music";

    MusicCard(Context c, Runnable open) {
        super(c);
        setOrientation(VERTICAL);
        setPadding(dp(18), dp(14), dp(18), dp(10));

        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView note = label("♫", 30);
        note.setGravity(Gravity.CENTER);
        note.setBackground(new NeonFrame(0xFFB026FF, 0xFF00E5FF, dp(12),
                getResources().getDisplayMetrics().density));
        top.addView(note, new LayoutParams(dp(76), dp(76)));

        LinearLayout lines = new LinearLayout(c);
        lines.setOrientation(VERTICAL);
        lines.setPadding(dp(14), 0, 0, 0);
        TextView name = label("YOUTUBE MUSIC", 11);
        name.setTextColor(0xFF00E5FF);
        lines.addView(name);
        lines.addView(label("Your music", 17));
        lines.addView(label("Tap to open", 13));
        top.addView(lines, new LayoutParams(0, -2, 1f));
        top.setOnClickListener(x -> open.run());
        addView(top, new LayoutParams(-1, 0, 1f));

        LinearLayout buttons = new LinearLayout(c);
        buttons.addView(button("⏮︎", "Previous", KeyEvent.KEYCODE_MEDIA_PREVIOUS),
                new LayoutParams(0, -1, 1f));
        buttons.addView(button("⏯︎", "Play or pause", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE),
                new LayoutParams(0, -1, 1f));
        buttons.addView(button("⏭︎", "Next", KeyEvent.KEYCODE_MEDIA_NEXT),
                new LayoutParams(0, -1, 1f));
        addView(buttons, new LayoutParams(-1, dp(48)));
    }

    /** Buttons control whichever app played media last. */
    private TextView button(String symbol, String description, int key) {
        TextView v = label(symbol, 24);
        v.setGravity(Gravity.CENTER);
        v.setContentDescription(description);
        v.setOnClickListener(x -> {
            AudioManager audio = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
        });
        return v;
    }

    private TextView label(String s, int size) {
        TextView v = new TextView(getContext());
        v.setText(s);
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        v.setTextColor(0xFFD8FBFF);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }
}
