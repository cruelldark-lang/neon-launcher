package com.neon.launcher;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Every menu and pop-up of the launcher, in the neon style. */
class NeonDialog {
    private final Context context;
    private final Dialog dialog;
    private final LinearLayout body;
    private final float density;

    private NeonDialog(Context c, String title) {
        context = c;
        density = c.getResources().getDisplayMetrics().density;
        dialog = new Dialog(c);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        body = new LinearLayout(c);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(18), dp(18), dp(18));
        TextView heading = label(title, 19, 0xFF00E5FF);
        heading.setPadding(dp(8), 0, 0, dp(8));
        body.addView(heading);
    }

    static void menu(Context c, String title, String[] items, IntConsumer chosen) {
        NeonDialog d = new NeonDialog(c, title);
        for (int i = 0; i < items.length; i++) {
            int index = i;
            d.button(items[i], () -> chosen.accept(index));
        }
        d.show();
    }

    static void confirm(Context c, String title, String message, String yes, Runnable action) {
        NeonDialog d = new NeonDialog(c, title);
        TextView text = d.label(message, 14, 0xFFD8FBFF);
        text.setPadding(d.dp(8), 0, d.dp(8), d.dp(8));
        d.body.addView(text);
        d.button(yes, action);
        d.button("Cancel", () -> {});
        d.show();
    }

    static void input(Context c, String title, String current, Consumer<String> saved) {
        NeonDialog d = new NeonDialog(c, title);
        EditText field = new EditText(c);
        field.setSingleLine(true);
        field.setText(current);
        field.setHint("Town name");
        field.setTextColor(0xFFD8FBFF);
        field.setHintTextColor(0x80D8FBFF);
        d.body.addView(field);
        d.button("Save", () -> saved.accept(field.getText().toString().trim()));
        d.button("Cancel", () -> {});
        d.show();
    }

    private void button(String name, Runnable action) {
        TextView v = label(name, 15, 0xFFD8FBFF);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(dp(18), 0, dp(18), 0);
        v.setBackground(new NeonFrame(0xFFB026FF, 0xFF00E5FF, dp(12), density, 0x3300E5FF));
        v.setOnClickListener(x -> {
            dialog.dismiss();
            action.run();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(50));
        p.topMargin = dp(6);
        body.addView(v, p);
    }

    private void show() {
        ScrollView scroll = new ScrollView(context);
        scroll.addView(body);
        scroll.setBackground(new NeonFrame(0xFFB026FF, 0xFF00E5FF, dp(24), density, 0xF20C001F));
        scroll.setPadding(dp(4), dp(4), dp(4), dp(4));
        dialog.setContentView(scroll);
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0));
        dialog.show();
        w.setLayout(context.getResources().getDisplayMetrics().widthPixels - dp(40), -2);
    }

    private TextView label(String s, int size, int color) {
        TextView v = new TextView(context);
        v.setText(s);
        v.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        v.setTextColor(color);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return v;
    }

    private int dp(int n) {
        return Math.round(n * density);
    }
}
