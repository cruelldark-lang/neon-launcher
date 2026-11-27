package com.neon.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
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
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int PURPLE = 0xFFB026FF;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int PANEL = 0xB3140026;
    private static final int MAX_PINS = 5;

    private static class App {
        String label;
        ComponentName component;
        Drawable icon;
    }

    private final List<App> apps = new ArrayList<>();
    private final List<App> shown = new ArrayList<>();
    private SharedPreferences prefs;
    private GridBackground background;
    private LinearLayout home, drawer, dock;
    private TextView battery;
    private EditText search;
    private AppAdapter adapter;
    private GestureDetector gestures;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("neon", MODE_PRIVATE);

        FrameLayout root = new FrameLayout(this);
        background = new GridBackground(this);
        root.addView(background, match());

        FrameLayout content = new FrameLayout(this);
        content.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                    in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });
        root.addView(content, match());
        content.addView(home = buildHome(), match());
        content.addView(drawer = buildDrawer(), match());
        drawer.setVisibility(View.GONE);
        setContentView(root);

        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a != null && home.getVisibility() == View.VISIBLE
                        && a.getY() - b.getY() > dp(80) && Math.abs(vy) > Math.abs(vx)) {
                    openDrawer();
                    return true;
                }
                return false;
            }
        });
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        gestures.onTouchEvent(e);
        return super.dispatchTouchEvent(e);
    }

    @Override protected void onResume() {
        super.onResume();
        background.setRunning(true);
        updateBattery();
        loadApps(); // picks up installs and uninstalls
    }

    @Override protected void onPause() {
        background.setRunning(false);
        super.onPause();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        closeDrawer(); // Home button returns to the home screen
    }

    @Override public void onBackPressed() {
        closeDrawer(); // a launcher never exits on Back
    }

    // ---------- Screens ----------

    private LinearLayout buildHome() {
        LinearLayout v = column();
        v.setPadding(dp(24), dp(32), dp(24), dp(16));

        v.addView(text("// SYSTEM ONLINE", 12, PURPLE));

        TextClock time = new TextClock(this);
        time.setFormat12Hour("hh:mm");
        time.setFormat24Hour("HH:mm");
        style(time, 80, WHITE);
        time.setShadowLayer(dp(16), 0, 0, PURPLE);
        v.addView(time);

        TextClock date = new TextClock(this);
        date.setFormat12Hour("EEE dd.MM.yyyy");
        date.setFormat24Hour("EEE dd.MM.yyyy");
        date.setAllCaps(true);
        style(date, 16, PURPLE);
        v.addView(date);

        battery = text("", 14, WHITE);
        battery.setPadding(0, dp(12), 0, 0);
        v.addView(battery);

        v.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f)); // spacer

        dock = column();
        v.addView(dock, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout bar = new LinearLayout(this);
        bar.setPadding(0, dp(16), 0, 0);
        TextView all = button("[ ALL APPS ]");
        all.setOnClickListener(x -> openDrawer());
        bar.addView(all, new LinearLayout.LayoutParams(0, dp(52), 2f));
        TextView sys = button("[ SYS ]");
        sys.setOnClickListener(x -> safeStart(new Intent(Settings.ACTION_SETTINGS)));
        sys.setOnLongClickListener(x -> {
            safeStart(new Intent(Settings.ACTION_HOME_SETTINGS));
            return true;
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(52), 1f);
        p.leftMargin = dp(12);
        bar.addView(sys, p);
        v.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        return v;
    }

    private LinearLayout buildDrawer() {
        LinearLayout v = column();
        v.setBackgroundColor(0xEB08000F);
        v.setPadding(dp(12), dp(16), dp(12), 0);

        search = new EditText(this);
        search.setHint("> SEARCH_");
        search.setHintTextColor(0x99FFFFFF);
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        style(search, 18, WHITE);
        search.setBackground(frame());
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

        GridView grid = new GridView(this);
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
                a.icon = neonize(r.loadIcon(pm));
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

    /** Recolors an icon on a purple-to-white ramp based on its brightness. */
    private Drawable neonize(Drawable source) {
        Drawable d = source.mutate();
        float[] low = {110, 10, 190};
        float[] m = new float[20];
        for (int row = 0; row < 3; row++) {
            float k = (255 - low[row]) / 255f;
            m[row * 5] = 0.299f * k;
            m[row * 5 + 1] = 0.587f * k;
            m[row * 5 + 2] = 0.114f * k;
            m[row * 5 + 4] = low[row];
        }
        m[18] = 1f; // keep transparency
        d.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(m)));
        return d;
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
        new AlertDialog.Builder(this).setTitle(a.label).setItems(items, (dialog, which) -> {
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
        }).show();
    }

    private App find(String key) {
        for (App a : apps) if (a.component.flattenToString().equals(key)) return a;
        return null;
    }

    private void refreshDock() {
        dock.removeAllViews();
        for (String key : pins()) {
            App a = find(key);
            if (a == null) continue;
            TextView row = button("> " + a.label.toUpperCase(Locale.getDefault()));
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setSingleLine(true);
            row.setEllipsize(TextUtils.TruncateAt.END);
            row.setPadding(dp(16), 0, dp(16), 0);
            row.setOnClickListener(x -> launch(a));
            row.setOnLongClickListener(x -> {
                showMenu(a);
                return true;
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
            p.topMargin = dp(8);
            dock.addView(row, p);
        }
        if (dock.getChildCount() == 0) {
            dock.addView(text("Swipe up, then long-press an app to pin it here.", 13, WHITE));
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
            a.icon.setBounds(0, 0, dp(52), dp(52));
            v.setCompoundDrawables(null, a.icon, null, null);
            return v;
        }
    }

    // ---------- Helpers ----------

    private void updateBattery() {
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null) return;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = scale > 0 ? level * 100 / scale : 0;
        StringBuilder bar = new StringBuilder();
        for (int n = 0; n < 10; n++) bar.append(n < (pct + 5) / 10 ? '█' : '░');
        battery.setText("PWR " + bar + " " + pct + "%");
    }

    private TextView text(String s, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(s);
        style(v, sp, color);
        return v;
    }

    private void style(TextView v, int sp, int color) {
        v.setTextSize(sp);
        v.setTextColor(color);
        v.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        v.setShadowLayer(dp(6), 0, 0, PURPLE);
    }

    private TextView button(String label) {
        TextView v = text(label, 15, WHITE);
        v.setGravity(Gravity.CENTER);
        v.setBackground(frame());
        v.setClickable(true);
        return v;
    }

    /** Neon outline with two clipped-looking corners. */
    private GradientDrawable frame() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(PANEL);
        g.setStroke(dp(2), PURPLE);
        float r = dp(14);
        g.setCornerRadii(new float[]{r, r, 0, 0, r, r, 0, 0});
        return g;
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
