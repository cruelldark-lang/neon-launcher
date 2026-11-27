package com.neon.launcher;

import android.app.Activity;
import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int PURPLE = 0xFFB026FF;
    private static final int WHITE = 0xFFD8FBFF; // cyan-tinted white
    private static final int CYAN = 0xFF00E5FF;
    private static final long WEATHER_MAX_AGE = 30 * 60 * 1000;
    private static final int MAX_PINS = 5;
    private static final int BIG_CARD = 164; // clock and music height, in dp

    private static class App {
        String label;
        ComponentName component;
        Drawable icon;
    }

    private final List<App> apps = new ArrayList<>();
    private final List<App> shown = new ArrayList<>();
    private SharedPreferences prefs;
    private LinearLayout home, drawer, dock;
    private BatteryRing battery;
    private TextView weatherIcon, weatherTemp, weatherInfo;
    private long weatherTime;
    private boolean weatherBusy;
    private MusicCard music;
    private LinearLayout news;
    private long newsTime;
    private boolean newsBusy;
    private GridView grid;
    private Wallpaper wallpaper;
    private Pager pager;
    private LinearLayout shade, notices, feed;
    private ScrollView noticeScroll;
    private EditText search;
    private AppAdapter adapter;
    private GestureDetector gestures;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("neon", MODE_PRIVATE);

        FrameLayout root = new FrameLayout(this);
        root.addView(wallpaper = new Wallpaper(this), match());

        FrameLayout content = new FrameLayout(this);
        content.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                    in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });
        root.addView(content, match());
        pager = new Pager(this, buildFeed(), home = buildHome());
        pager.onOpened = this::updateNews;
        content.addView(pager, match());
        content.addView(drawer = buildDrawer(), match());
        content.addView(shade = buildShade(), match());
        shade.setVisibility(View.GONE);
        drawer.setVisibility(View.GONE);
        setContentView(root);

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            private boolean listAtTop, aboveList, noticesAtEnd;

            @Override public boolean onDown(MotionEvent e) {
                // remember where the finger started, before any list scrolls
                int[] position = new int[2];
                grid.getLocationOnScreen(position);
                aboveList = e.getRawY() < position[1];
                listAtTop = !grid.canScrollVertically(-1);
                noticesAtEnd = !noticeScroll.canScrollVertically(1);
                return false;
            }

            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null) return false;
                float dx = b.getX() - a.getX(), dy = b.getY() - a.getY();
                if (Math.abs(dy) < dp(80) || Math.abs(dy) < Math.abs(dx)) return false;
                if (drawer.getVisibility() == View.VISIBLE) {
                    // down from the top of the list, or up on the search bar
                    if (dy > 0 ? listAtTop || aboveList : aboveList) {
                        closeDrawer();
                        return true;
                    }
                } else if (shade.getVisibility() == View.VISIBLE) {
                    if (dy < 0 && noticesAtEnd) {
                        closeShade();
                        return true;
                    }
                } else if (pager.atHome()) {
                    if (dy < 0) openDrawer();
                    else openShade();
                    return true;
                }
                return false;
            }
        });
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (gestures.onTouchEvent(e)) {
            // a swipe must not also tap whatever was under the finger
            MotionEvent cancel = MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            return true;
        }
        return super.dispatchTouchEvent(e);
    }

    @Override protected void onResume() {
        super.onResume();
        Intent level = registerReceiver(batteryWatcher,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (level != null) updateBattery(level);
        updateWeather();
        updateNews();
        music.start();
        wallpaper.setRunning(true);
        MediaAccess.onChange = this::refreshNotices;
        refreshNotices();
        loadApps(); // picks up installs and uninstalls
    }

    @Override protected void onPause() {
        unregisterReceiver(batteryWatcher);
        music.stop();
        wallpaper.setRunning(false);
        MediaAccess.onChange = null;
        super.onPause();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        goHome(); // Home button returns to the home screen
    }

    @Override public void onBackPressed() {
        goHome(); // a launcher never exits on Back
    }

    // ---------- Screens ----------

    private void goHome() {
        closeDrawer();
        closeShade();
        pager.open(false);
    }

    private LinearLayout buildHome() {
        LinearLayout v = column();
        v.setPadding(dp(10), dp(8), dp(10), dp(4));

        // clock panel
        LinearLayout clock = column();
        clock.setGravity(Gravity.CENTER_HORIZONTAL);
        clock.setPadding(dp(12), dp(14), dp(12), dp(18));
        clock.setBackground(frame(PURPLE, CYAN, 28));
        TextClock time = new TextClock(this) {
            @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
                super.onSizeChanged(w, h, ow, oh);
                getPaint().setShader(new LinearGradient(w * 0.2f, 0, w * 0.8f, 0,
                        PURPLE, CYAN, Shader.TileMode.CLAMP));
            }
        };
        time.setFormat12Hour("h:mm");
        time.setFormat24Hour("HH:mm");
        time.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 84);
        time.setTextColor(WHITE);
        time.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        time.setGravity(Gravity.CENTER);
        clock.addView(time, new LinearLayout.LayoutParams(-1, -2));
        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEE, d MMM");
        date.setFormat24Hour("EEE, d MMM");
        style(date, 20, WHITE);
        clock.addView(date, new LinearLayout.LayoutParams(-2, -2));
        v.addView(clock, new LinearLayout.LayoutParams(-1, dp(BIG_CARD)));

        // weather and battery cards
        LinearLayout cards = new LinearLayout(this);
        LinearLayout weather = new LinearLayout(this);
        weather.setGravity(Gravity.CENTER_VERTICAL);
        weather.setPadding(dp(16), dp(8), dp(10), dp(8));
        weather.setBackground(frame(PURPLE, CYAN, 22));
        weatherIcon = text("☁️", 36, WHITE);
        Paint tint = new Paint(); // recolours the weather emoji
        tint.setColorFilter(new PorterDuffColorFilter(CYAN, PorterDuff.Mode.SRC_ATOP));
        weatherIcon.setLayerType(View.LAYER_TYPE_HARDWARE, tint);
        weather.addView(weatherIcon);
        LinearLayout lines = column();
        lines.setPadding(dp(12), 0, 0, 0);
        weatherTemp = text("--°C", 28, WHITE);
        lines.addView(weatherTemp);
        weatherInfo = text("Tap to set your town", 12, WHITE);
        weatherInfo.setMaxLines(2);
        weatherInfo.setEllipsize(TextUtils.TruncateAt.END);
        lines.addView(weatherInfo);
        weather.addView(lines, new LinearLayout.LayoutParams(0, -2, 1f));
        weather.setOnClickListener(x -> askTown());
        cards.addView(weather, new LinearLayout.LayoutParams(0, -1, 1.7f));

        FrameLayout power = new FrameLayout(this);
        power.setPadding(dp(8), dp(8), dp(8), dp(8));
        power.setBackground(frame(PURPLE, CYAN, 18));
        power.addView(battery = new BatteryRing(this), match());
        power.setOnClickListener(x -> safeStart(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)));
        cards.addView(power, new LinearLayout.LayoutParams(0, -1, 1f));
        v.addView(cards, new LinearLayout.LayoutParams(-1, dp(112)));

        music = new MusicCard(this, new MusicCard.Actions() {
            @Override public void openMusic() {
                openApp(MusicCard.PACKAGE, "https://music.youtube.com");
            }

            @Override public void requestAccess() { explainMusicAccess(); }
        });
        music.setBackground(frame(PURPLE, CYAN, 24));
        v.addView(music, new LinearLayout.LayoutParams(-1, dp(BIG_CARD)));

        news = column();
        news.setGravity(Gravity.CENTER_VERTICAL);
        news.setPadding(dp(18), dp(8), dp(18), dp(8));
        news.setBackground(frame(PURPLE, CYAN, 16));
        news.setOnClickListener(x -> {
            newsTime = 0;
            updateNews();
        });
        showNewsMessage("Loading news…");
        v.addView(news, new LinearLayout.LayoutParams(-1, dp(92)));

        // open space showing the wallpaper; pushes the apps to the bottom
        View space = new View(this);
        space.setOnLongClickListener(x -> {
            showHomeMenu();
            return true;
        });
        v.addView(space, new LinearLayout.LayoutParams(-1, 0, 1f));

        dock = new LinearLayout(this);
        v.addView(dock, new LinearLayout.LayoutParams(-1, -2));
        return v;
    }

    private void showHomeMenu() {
        String[] items = {"Settings", "Notifications", "Live wallpaper",
                "Lock screen wallpaper", "Weather town"};
        NeonDialog.menu(this, "NEON MENU", items, which -> {
            if (which == 0) showSettings();
            else if (which == 1) openShade();
            else if (which == 2) chooseLiveWallpaper();
            else if (which == 3) confirmLockWallpaper();
            else askTown();
        });
    }

    private void showSettings() {
        String[] names = {"Wi-Fi", "Bluetooth", "Display", "Sound", "Battery", "Apps",
                "Notification access", "Default home app", "All phone settings"};
        String[] screens = {Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_BLUETOOTH_SETTINGS,
                Settings.ACTION_DISPLAY_SETTINGS, Settings.ACTION_SOUND_SETTINGS,
                Intent.ACTION_POWER_USAGE_SUMMARY,
                Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS,
                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
                Settings.ACTION_HOME_SETTINGS, Settings.ACTION_SETTINGS};
        NeonDialog.menu(this, "SETTINGS", names, i -> safeStart(new Intent(screens[i])));
    }

    private void chooseLiveWallpaper() {
        safeStart(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        new ComponentName(this, NeonWallpaperService.class)));
    }

    private void confirmLockWallpaper() {
        NeonDialog.confirm(this, "Neon lock screen",
                "This replaces your current lock screen wallpaper.", "Replace",
                this::setLockWallpaper);
    }

    private void setLockWallpaper() {
        View screen = getWindow().getDecorView();
        int w = screen.getWidth(), h = screen.getHeight();
        Bitmap picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Scene(true, getResources().getDisplayMetrics().density)
                .draw(new Canvas(picture), w, h, 2400);
        new Thread(() -> {
            String result = "Lock screen wallpaper set";
            try {
                WallpaperManager.getInstance(this)
                        .setBitmap(picture, null, true, WallpaperManager.FLAG_LOCK);
            } catch (Exception e) {
                result = "Your phone did not allow the change";
            }
            String message = result;
            runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_LONG).show());
        }).start();
    }

    // ---------- Notifications ----------

    private LinearLayout buildShade() {
        LinearLayout v = page("NOTIFICATIONS");
        notices = column();
        noticeScroll = new ScrollView(this);
        noticeScroll.addView(notices);
        v.addView(noticeScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        v.addView(action("Clear all", () -> {
            if (MediaAccess.connected != null) MediaAccess.connected.cancelAllNotifications();
        }), spaced(50));
        v.addView(action("Close", this::closeShade), spaced(50));
        return v;
    }

    private void openShade() {
        refreshNotices();
        shade.setVisibility(View.VISIBLE);
        shade.setTranslationY(-dp(60));
        shade.setAlpha(0f);
        shade.animate().translationY(0).alpha(1f).setDuration(180).start();
    }

    private void closeShade() {
        shade.setVisibility(View.GONE);
    }

    private void refreshNotices() {
        notices.removeAllViews();
        StatusBarNotification[] list = null;
        try {
            if (MediaAccess.connected != null) {
                list = MediaAccess.connected.getActiveNotifications();
            }
        } catch (RuntimeException e) {
            // the service was disconnected; treated as no access
        }
        if (list == null) {
            notices.addView(action("Allow notification access", this::explainMusicAccess),
                    spaced(56));
            return;
        }
        Arrays.sort(list, (x, y) -> Long.compare(y.getPostTime(), x.getPostTime()));
        for (StatusBarNotification n : list) {
            Notification content = n.getNotification();
            if ((content.flags & Notification.FLAG_GROUP_SUMMARY) != 0) continue;
            CharSequence title = content.extras.getCharSequence(Notification.EXTRA_TITLE);
            CharSequence body = content.extras.getCharSequence(Notification.EXTRA_TEXT);
            if (title == null && body == null) continue;

            LinearLayout row = new LinearLayout(this);
            row.setBackground(frame(PURPLE, CYAN, 14));
            row.setPadding(dp(16), dp(10), dp(6), dp(10));
            LinearLayout lines = column();
            lines.addView(text(appName(n.getPackageName()), 11, CYAN));
            if (title != null) lines.addView(oneLine(text(title.toString(), 15, WHITE), 1));
            if (body != null) lines.addView(oneLine(text(body.toString(), 13, WHITE), 3));
            row.addView(lines, new LinearLayout.LayoutParams(0, -2, 1f));
            if (n.isClearable()) {
                TextView dismiss = text("✕", 18, CYAN);
                dismiss.setGravity(Gravity.CENTER);
                dismiss.setContentDescription("Dismiss");
                dismiss.setOnClickListener(x -> dismiss(n.getKey()));
                row.addView(dismiss, new LinearLayout.LayoutParams(dp(48), dp(48)));
            }
            row.setOnClickListener(x -> openNotice(n));
            notices.addView(row, spaced(-2));
        }
        if (notices.getChildCount() == 0) {
            notices.addView(text("No notifications", 15, WHITE));
        }
    }

    private void dismiss(String key) {
        if (MediaAccess.connected != null) MediaAccess.connected.cancelNotification(key);
    }

    private void openNotice(StatusBarNotification n) {
        PendingIntent target = n.getNotification().contentIntent;
        if (target == null) return;
        try {
            Bundle options = null;
            if (Build.VERSION.SDK_INT >= 34) {
                options = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle();
            }
            target.send(this, 0, null, null, null, null, options);
            if ((n.getNotification().flags & Notification.FLAG_AUTO_CANCEL) != 0) {
                dismiss(n.getKey());
            }
            closeShade();
        } catch (PendingIntent.CanceledException e) {
            Toast.makeText(this, "Could not open it", Toast.LENGTH_SHORT).show();
        }
    }

    private String appName(String name) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(name, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return name;
        }
    }

    // ---------- Page helpers ----------

    private LinearLayout page(String title) {
        LinearLayout v = column();
        v.setBackgroundColor(0xF005000C);
        v.setPadding(dp(14), dp(18), dp(14), dp(10));
        v.setClickable(true); // touches must not reach the screen underneath
        v.addView(text(title, 22, CYAN));
        return v;
    }

    private TextView action(String name, Runnable run) {
        TextView v = text(name, 15, WHITE);
        v.setGravity(Gravity.CENTER);
        v.setBackground(frame(PURPLE, CYAN, 14));
        v.setOnClickListener(x -> run.run());
        return v;
    }

    private LinearLayout.LayoutParams spaced(int height) {
        LinearLayout.LayoutParams p =
                new LinearLayout.LayoutParams(-1, height < 0 ? height : dp(height));
        p.topMargin = dp(8);
        return p;
    }

    private TextView oneLine(TextView v, int lines) {
        v.setMaxLines(lines);
        v.setEllipsize(TextUtils.TruncateAt.END);
        return v;
    }

    // ---------- Weather ----------

    private void askTown() {
        NeonDialog.input(this, "Weather town", prefs.getString("town", ""), town -> {
            prefs.edit().putString("town", town).apply();
            weatherTime = 0;
            weatherTemp.setText("--°C");
            weatherInfo.setText("Loading…");
            updateWeather();
        });
    }

    private void updateWeather() {
        String town = prefs.getString("town", "");
        if (town.isEmpty()) {
            weatherInfo.setText("Tap to set your town");
            return;
        }
        if (weatherBusy || System.currentTimeMillis() - weatherTime < WEATHER_MAX_AGE) return;
        weatherBusy = true;
        new Thread(() -> {
            Weather result = null;
            String problem = "Town not found";
            try {
                result = Weather.fetch(town);
            } catch (Exception e) {
                problem = "Weather unavailable";
            }
            Weather w = result;
            String message = problem;
            runOnUiThread(() -> {
                weatherBusy = false;
                if (!town.equals(prefs.getString("town", ""))) {
                    updateWeather(); // town changed while loading
                } else if (w == null) {
                    weatherTemp.setText("--°C");
                    weatherInfo.setText(message);
                } else {
                    weatherTime = System.currentTimeMillis();
                    weatherIcon.setText(w.icon);
                    weatherTemp.setText(w.temperature + "°C");
                    weatherInfo.setText(w.summary + "\n⌖ " + w.place);
                }
            });
        }).start();
    }

    private void explainMusicAccess() {
        String[] items = {"Open notification access", "App info (restricted settings)"};
        NeonDialog.menu(this, "Allow notification access", items, which -> {
            if (which == 0) {
                safeStart(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } else {
                safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
            }
        });
    }

    /** Opens an installed app, or its website if it is not installed. */
    private void openApp(String name, String website) {
        Intent i = getPackageManager().getLaunchIntentForPackage(name);
        safeStart(i != null ? i : new Intent(Intent.ACTION_VIEW, Uri.parse(website)));
    }

    // ---------- News ----------

    private void openNews() {
        openApp("com.google.android.apps.magazines", "https://news.google.com");
    }

    private LinearLayout buildFeed() {
        LinearLayout v = page("NEWS");
        feed = column();
        feed.addView(text("Loading news…", 15, WHITE));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(feed);
        v.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        v.addView(action("Refresh", () -> {
            newsTime = 0;
            updateNews();
        }), spaced(50));
        v.addView(action("Open Google News", this::openNews), spaced(50));
        return v;
    }

    private void showNewsMessage(String message) {
        news.removeAllViews();
        news.addView(text(message, 13, WHITE));
        feed.removeAllViews();
        feed.addView(text(message, 15, WHITE));
    }

    private void updateNews() {
        if (newsBusy || System.currentTimeMillis() - newsTime < WEATHER_MAX_AGE) return;
        newsBusy = true;
        new Thread(() -> {
            List<News> result = null;
            try {
                result = News.fetch(25);
            } catch (Exception e) {
                // shown below
            }
            List<News> items = result;
            runOnUiThread(() -> {
                newsBusy = false;
                if (items == null) {
                    // keep older headlines if we have them
                    if (newsTime == 0) showNewsMessage("News unavailable. Tap to retry.");
                    return;
                }
                newsTime = System.currentTimeMillis();
                showNews(items);
            });
        }).start();
    }

    private void showNews(List<News> items) {
        news.removeAllViews();
        TextView heading = text("NEWS", 11, CYAN);
        heading.setOnClickListener(x -> pager.open(true));
        news.addView(heading);
        for (News n : items.subList(0, Math.min(2, items.size()))) {
            TextView row = oneLine(text("• " + n.title, 13, WHITE), 1);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setOnClickListener(x -> openLink(n));
            news.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));
        }
        feed.removeAllViews();
        for (News n : items) {
            TextView card = oneLine(text(n.title, 15, WHITE), 4);
            card.setPadding(dp(18), dp(14), dp(18), dp(14));
            card.setBackground(frame(PURPLE, CYAN, 14));
            card.setOnClickListener(x -> openLink(n));
            feed.addView(card, spaced(-2));
        }
    }

    private void openLink(News n) {
        safeStart(new Intent(Intent.ACTION_VIEW, Uri.parse(n.link)));
    }

    private LinearLayout buildDrawer() {
        LinearLayout v = column();
        v.setBackgroundColor(0xF005000C);
        v.setPadding(dp(12), dp(16), dp(12), 0);

        search = new EditText(this);
        search.setHint("Search apps");
        search.setHintTextColor(0x99FFFFFF);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        style(search, 18, WHITE);
        search.setBackground(frame(PURPLE, CYAN, 16));
        search.setPadding(dp(16), dp(12), dp(16), dp(12));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filter(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        search.setOnEditorActionListener((x, action, event) -> {
            if (!shown.isEmpty()) launch(shown.get(0));
            return true;
        });
        v.addView(search, new LinearLayout.LayoutParams(-1, -2));

        grid = new GridView(this);
        grid.setNumColumns(4);
        grid.setVerticalSpacing(dp(20));
        grid.setPadding(0, dp(20), 0, dp(20));
        grid.setClipToPadding(false);
        grid.setAdapter(adapter = new AppAdapter());
        grid.setOnItemClickListener((a, x, i, id) -> launch(shown.get(i)));
        grid.setOnItemLongClickListener((a, x, i, id) -> {
            showMenu(shown.get(i));
            return true;
        });
        v.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1f));
        return v;
    }

    private void openDrawer() {
        home.setVisibility(View.GONE);
        drawer.setVisibility(View.VISIBLE);
        drawer.setAlpha(0f);
        drawer.animate().alpha(1f).setDuration(160).start();
    }

    private void closeDrawer() {
        if (drawer == null) return;
        search.setText("");
        search.clearFocus();
        InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        im.hideSoftInputFromWindow(search.getWindowToken(), 0);
        drawer.setVisibility(View.GONE);
        home.setVisibility(View.VISIBLE);
    }

    // ---------- Apps ----------

    private void loadApps() {
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<App> found = new ArrayList<>();
            for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
                if (r.activityInfo.packageName.equals(getPackageName())) continue;
                App a = new App();
                a.label = r.loadLabel(pm).toString();
                a.component = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
                a.icon = NeonIcon.make(getResources(), r.loadIcon(pm));
                found.add(a);
            }
            found.sort((x, y) -> x.label.compareToIgnoreCase(y.label));
            runOnUiThread(() -> {
                apps.clear();
                apps.addAll(found);
                filter();
                refreshDock();
            });
        }).start();
    }

    private void filter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        shown.clear();
        for (App a : apps) {
            if (a.label.toLowerCase(Locale.getDefault()).contains(q)) shown.add(a);
        }
        adapter.notifyDataSetChanged();
    }

    private void launch(App a) {
        Intent i = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setComponent(a.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        safeStart(i);
        closeDrawer();
    }

    private void safeStart(Intent i) {
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "ACCESS DENIED", Toast.LENGTH_SHORT).show();
        }
    }

    private List<String> pins() {
        String saved = prefs.getString("pins", "");
        List<String> list = new ArrayList<>();
        if (!saved.isEmpty()) list.addAll(Arrays.asList(saved.split("\n")));
        return list;
    }

    private void showMenu(App a) {
        String key = a.component.flattenToString();
        boolean pinned = pins().contains(key);
        String[] items = {pinned ? "Unpin from home" : "Pin to home", "App info", "Uninstall"};
        NeonDialog.menu(this, a.label, items, which -> {
            Uri pkg = Uri.parse("package:" + a.component.getPackageName());
            if (which == 0) {
                List<String> list = pins();
                // drop pins whose app has been uninstalled
                list.removeIf(k -> find(k) == null);
                if (pinned) list.remove(key);
                else if (list.size() < MAX_PINS) list.add(key);
                else Toast.makeText(this, "Home is full (max " + MAX_PINS + ")",
                            Toast.LENGTH_SHORT).show();
                prefs.edit().putString("pins", TextUtils.join("\n", list)).apply();
                refreshDock();
            } else if (which == 1) {
                safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg));
            } else {
                // asks the system to remove the app
                safeStart(new Intent(Intent.ACTION_DELETE, pkg));
            }
        });
    }

    private App find(String key) {
        for (App a : apps) if (a.component.flattenToString().equals(key)) return a;
        return null;
    }

    private void refreshDock() {
        dock.removeAllViews();
        List<App> pinned = new ArrayList<>();
        for (String key : pins()) {
            App a = find(key);
            if (a != null) pinned.add(a);
        }
        for (int i = 0; i < MAX_PINS; i++) {
            App a = i < pinned.size() ? pinned.get(i) : null;
            LinearLayout slot = column();
            slot.setGravity(Gravity.CENTER_HORIZONTAL);

            TextView tile = text(a == null ? "+" : "", 24, WHITE);
            tile.setGravity(Gravity.CENTER);
            if (a == null) tile.setBackground(frame(PURPLE, CYAN, 16));
            FrameLayout box = new FrameLayout(this);
            box.addView(tile, match());
            if (a != null) {
                ImageView icon = new ImageView(this);
                // separate instance, so the drawer's icon bounds are left alone
                icon.setImageDrawable(a.icon.getConstantState() == null
                        ? a.icon : a.icon.getConstantState().newDrawable());
                box.addView(icon, match());
            }
            slot.addView(box, new LinearLayout.LayoutParams(dp(64), dp(64)));

            TextView label = text(a == null ? "Add" : a.label, 12, WHITE);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            slot.addView(label, new LinearLayout.LayoutParams(-1, -2));

            if (a == null) {
                slot.setOnClickListener(x -> {
                    openDrawer();
                    Toast.makeText(this, "Long-press an app to pin it", Toast.LENGTH_SHORT).show();
                });
            } else {
                slot.setOnClickListener(x -> launch(a));
                slot.setOnLongClickListener(x -> {
                    showMenu(a);
                    return true;
                });
            }
            dock.addView(slot, new LinearLayout.LayoutParams(0, -2, 1f));
        }
    }

    private class AppAdapter extends BaseAdapter {
        @Override public int getCount() { return shown.size(); }
        @Override public Object getItem(int i) { return shown.get(i); }
        @Override public long getItemId(int i) { return i; }

        @Override public View getView(int i, View old, ViewGroup parent) {
            TextView v = (TextView) old;
            if (v == null) {
                v = text("", 11, WHITE);
                v.setGravity(Gravity.CENTER_HORIZONTAL);
                v.setMaxLines(1);
                v.setEllipsize(TextUtils.TruncateAt.END);
                v.setCompoundDrawablePadding(dp(6));
            }
            App a = shown.get(i);
            v.setText(a.label);
            a.icon.setBounds(0, 0, dp(60), dp(60));
            v.setCompoundDrawables(null, a.icon, null, null);
            return v;
        }
    }

    // ---------- Helpers ----------

    private final BroadcastReceiver batteryWatcher = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateBattery(i); }
    };

    private void updateBattery(Intent i) {
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        battery.setPercent(scale > 0 ? level * 100 / scale : 0);
    }

    private TextView text(String s, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(s);
        style(v, sp, color);
        return v;
    }

    private void style(TextView v, int sp, int color) {
        v.setTextSize(TypedValue.COMPLEX_UNIT_DIP, sp);
        v.setTextColor(color);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        v.setShadowLayer(dp(4), 0, 0, 0xFF000000);
    }

    private NeonFrame frame(int from, int to, int cut) {
        return new NeonFrame(from, to, dp(cut), getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    private FrameLayout.LayoutParams match() {
        return new FrameLayout.LayoutParams(-1, -1);
    }

    private int dp(int n) {
        return Math.round(n * getResources().getDisplayMetrics().density);
    }
}
