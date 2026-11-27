package com.neon.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** YouTube Music card: cover, song and playback buttons. */
class MusicCard extends LinearLayout {
    static final String PACKAGE = "com.google.android.apps.youtube.music";

    interface Actions {
        void openMusic();
        void requestAccess();
    }

    private final Actions actions;
    private final MediaSessionManager sessions;
    private final ImageView cover;
    private final TextView note, title, artist, play;
    private MediaController controller;
    private boolean allowed, listening;

    private final MediaController.Callback watcher = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata m) { show(); }
        @Override public void onPlaybackStateChanged(PlaybackState s) { show(); }
        @Override public void onSessionDestroyed() { attach(null); }
    };

    private final MediaSessionManager.OnActiveSessionsChangedListener changes = this::pick;

    MusicCard(Context c, Actions actions) {
        super(c);
        this.actions = actions;
        sessions = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
        setOrientation(VERTICAL);
        setPadding(dp(18), dp(14), dp(18), dp(10));

        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.FrameLayout art = new android.widget.FrameLayout(c);
        art.setBackground(new NeonFrame(0xFFB026FF, 0xFF00E5FF, dp(12),
                getResources().getDisplayMetrics().density));
        note = label("♫", 30);
        note.setGravity(Gravity.CENTER);
        art.addView(note, new android.widget.FrameLayout.LayoutParams(-1, -1));
        cover = new ImageView(c);
        cover.setColorFilter(0x779040FF, android.graphics.PorterDuff.Mode.SRC_ATOP);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setPadding(dp(8), dp(8), dp(8), dp(8));
        art.addView(cover, new android.widget.FrameLayout.LayoutParams(-1, -1));
        top.addView(art, new LayoutParams(dp(76), dp(76)));

        LinearLayout lines = new LinearLayout(c);
        lines.setOrientation(VERTICAL);
        lines.setPadding(dp(14), 0, 0, 0);
        TextView name = label("YOUTUBE MUSIC", 11);
        name.setTextColor(0xFF00E5FF);
        lines.addView(name);
        lines.addView(title = label("", 17));
        lines.addView(artist = label("", 13));
        top.addView(lines, new LayoutParams(0, -2, 1f));
        top.setOnClickListener(x -> actions.openMusic());
        artist.setOnClickListener(x -> {
            if (allowed) actions.openMusic(); else actions.requestAccess();
        });
        addView(top, new LayoutParams(-1, 0, 1f));

        LinearLayout buttons = new LinearLayout(c);
        buttons.addView(button("⏮︎", "Previous", KeyEvent.KEYCODE_MEDIA_PREVIOUS),
                new LayoutParams(0, -1, 1f));
        play = button("▶︎", "Play or pause", KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);
        buttons.addView(play, new LayoutParams(0, -1, 1f));
        buttons.addView(button("⏭︎", "Next", KeyEvent.KEYCODE_MEDIA_NEXT),
                new LayoutParams(0, -1, 1f));
        addView(buttons, new LayoutParams(-1, dp(48)));
        show();
    }

    void start() {
        stop();
        ComponentName me = new ComponentName(getContext(), MediaAccess.class);
        try {
            sessions.addOnActiveSessionsChangedListener(changes, me);
            listening = true;
            allowed = true;
            pick(sessions.getActiveSessions(me));
        } catch (SecurityException e) { // notification access not granted
            allowed = false;
            attach(null);
        }
    }

    void stop() {
        if (listening) sessions.removeOnActiveSessionsChangedListener(changes);
        listening = false;
        attach(null);
    }

    private void pick(List<MediaController> list) {
        MediaController found = null;
        if (list != null) {
            for (MediaController m : list) {
                if (PACKAGE.equals(m.getPackageName())) found = m;
            }
        }
        attach(found);
    }

    private void attach(MediaController next) {
        if (controller != null) controller.unregisterCallback(watcher);
        controller = next;
        if (controller != null) controller.registerCallback(watcher);
        show();
    }

    private boolean playing() {
        PlaybackState s = controller == null ? null : controller.getPlaybackState();
        return s != null && s.getState() == PlaybackState.STATE_PLAYING;
    }

    private void show() {
        MediaMetadata m = controller == null ? null : controller.getMetadata();
        String song = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_TITLE);
        String by = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_ARTIST);
        Bitmap image = null;
        if (m != null) {
            image = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (image == null) image = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
        }
        cover.setImageBitmap(image);
        note.setVisibility(image == null ? View.VISIBLE : View.INVISIBLE);
        title.setText(song != null ? song : allowed ? "Nothing playing" : "Your music");
        artist.setText(by != null ? by : allowed ? "Tap to open" : "Tap to show song titles ›");
        play.setText(playing() ? "⏸︎" : "▶︎");
    }

    private TextView button(String symbol, String description, int key) {
        TextView v = label(symbol, 24);
        v.setGravity(Gravity.CENTER);
        v.setContentDescription(description);
        v.setOnClickListener(x -> press(key));
        return v;
    }

    private void press(int key) {
        if (controller != null) {
            MediaController.TransportControls t = controller.getTransportControls();
            if (key == KeyEvent.KEYCODE_MEDIA_PREVIOUS) t.skipToPrevious();
            else if (key == KeyEvent.KEYCODE_MEDIA_NEXT) t.skipToNext();
            else if (playing()) t.pause();
            else t.play();
        } else if (allowed) {
            actions.openMusic(); // YouTube Music is not running yet
        } else {
            // without access, buttons control whichever app played last
            AudioManager audio = (AudioManager) getContext().getSystemService(Context.AUDIO_SERVICE);
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
        }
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
