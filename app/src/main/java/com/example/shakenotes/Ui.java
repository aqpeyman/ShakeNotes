package com.example.shakenotes;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** ابزارهای ساخت رابط کاربری با کد (بدون فایل XML). */
final class Ui {

    static final int FILLED = 0;
    static final int SOFT = 1;
    static final int TEXT = 2;
    static final int DANGER = 3;

    private static Typeface regular;
    private static Typeface bold;
    private static boolean fontTried;

    private Ui() { }

    static Typeface font(Context c, boolean b) {
        if (!fontTried) {
            fontTried = true;
            try {
                regular = c.getResources().getFont(R.font.vazirmatn);
                bold = Typeface.create(regular, Typeface.BOLD);
            } catch (Exception e) {
                regular = Typeface.DEFAULT;
                bold = Typeface.DEFAULT_BOLD;
            }
        }
        return b ? bold : regular;
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable rect(Context c, int colorRes, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c.getColor(colorRes));
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static GradientDrawable rectTop(Context c, int colorRes, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(c.getColor(colorRes));
        float r = dp(c, radiusDp);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    static GradientDrawable oval(Context c, int colorRes) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(c.getColor(colorRes));
        return g;
    }

    static Drawable ripple(Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(0x33808080), content, null);
    }

    static TextView text(Context c, CharSequence s, float sp, int colorRes, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(c.getColor(colorRes));
        t.setTypeface(font(c, bold));
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    static TextView button(Context c, CharSequence label, int kind) {
        int bg;
        int fg;
        switch (kind) {
            case FILLED:
                bg = R.color.accent;
                fg = R.color.on_accent;
                break;
            case DANGER:
                bg = R.color.danger_soft;
                fg = R.color.danger;
                break;
            case TEXT:
                bg = R.color.card;
                fg = R.color.accent;
                break;
            default:
                bg = R.color.accent_soft;
                fg = R.color.accent;
                break;
        }
        TextView b = text(c, label, 14.5f, fg, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 16), dp(c, 11), dp(c, 16), dp(c, 11));
        Drawable base = kind == TEXT ? new ColorDrawable(Color.TRANSPARENT) : rect(c, bg, 14);
        b.setBackground(ripple(base));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    static LinearLayout vbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout hbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout card(Context c) {
        LinearLayout l = vbox(c);
        l.setBackground(rect(c, R.color.card, 18));
        int p = dp(c, 16);
        l.setPadding(p, p, p, p);
        return l;
    }

    /** پارامترهای چیدمان با حاشیه‌ها بر حسب dp. */
    static LinearLayout.LayoutParams lp(Context c, int w, int h, float weight, float l, float t, float r, float b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    static LinearLayout.LayoutParams wrap(Context c, float l, float t, float r, float b) {
        return lp(c, LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0, l, t, r, b);
    }

    static LinearLayout.LayoutParams match(Context c, float l, float t, float r, float b) {
        return lp(c, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0, l, t, r, b);
    }

    static LinearLayout.LayoutParams weight(Context c, float l, float t, float r, float b) {
        return lp(c, 0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f, l, t, r, b);
    }

    static EditText edit(Context c, String hint) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setTextColor(c.getColor(R.color.text));
        e.setHintTextColor(c.getColor(R.color.text2));
        e.setTypeface(font(c, false));
        return e;
    }

    static void rtl(View v) {
        v.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    }

    static AlertDialog.Builder dialog(Context c) {
        return new AlertDialog.Builder(c, R.style.DialogTheme);
    }

    static AlertDialog show(AlertDialog.Builder b) {
        AlertDialog d = b.create();
        d.show();
        if (d.getWindow() != null) rtl(d.getWindow().getDecorView());
        return d;
    }

    /** نوار بالای صفحه: عنوان + دکمه‌ی بازگشت (اختیاری) + دکمه‌های سمت چپ. */
    static LinearLayout header(Context c, String title, View.OnClickListener back, View... trailing) {
        LinearLayout h = hbox(c);
        h.setPadding(dp(c, 8), dp(c, 10), dp(c, 12), dp(c, 6));
        if (back != null) {
            TextView b = text(c, "→", 24, R.color.text, true);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
            b.setBackground(ripple(new ColorDrawable(Color.TRANSPARENT)));
            b.setOnClickListener(back);
            h.addView(b, wrap(c, 0, 0, 0, 0));
        } else {
            h.setPadding(dp(c, 16), dp(c, 10), dp(c, 12), dp(c, 6));
        }
        TextView t = text(c, title, 21, R.color.text, true);
        h.addView(t, weight(c, 4, 0, 4, 0));
        for (View v : trailing) h.addView(v, wrap(c, 2, 0, 2, 0));
        return h;
    }

    /** دکمه‌ی گرد کوچک با یک نویسه (مثل ⚙ یا ✎). */
    static TextView iconButton(Context c, String glyph, View.OnClickListener l) {
        TextView b = text(c, glyph, 20, R.color.text, false);
        b.setGravity(Gravity.CENTER);
        int s = dp(c, 44);
        b.setMinWidth(s);
        b.setMinHeight(s);
        b.setBackground(ripple(new ColorDrawable(Color.TRANSPARENT)));
        b.setOnClickListener(l);
        b.setClickable(true);
        return b;
    }

    /** ردیف کلید روشن/خاموش با عنوان و توضیح؛ خودِ Switch در tag ردیف است. */
    static LinearLayout switchRow(Context c, String title, String desc, boolean checked,
                                  android.widget.CompoundButton.OnCheckedChangeListener l) {
        LinearLayout row = hbox(c);
        row.setPadding(0, dp(c, 8), 0, dp(c, 8));
        LinearLayout tx = vbox(c);
        tx.addView(text(c, title, 15.5f, R.color.text, true));
        if (desc != null) {
            TextView d = text(c, desc, 12.5f, R.color.text2, false);
            tx.addView(d, wrap(c, 0, 2, 0, 0));
        }
        row.addView(tx, weight(c, 0, 0, 8, 0));
        android.widget.Switch sw = new android.widget.Switch(c);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener(l);
        row.addView(sw, wrap(c, 0, 0, 0, 0));
        row.setTag(sw);
        row.setOnClickListener(v -> sw.toggle());
        return row;
    }

    /** مربع تیک‌خوردنی (۲۲dp) داخل یک ناحیه‌ی لمسی بزرگ‌تر. */
    static View checkbox(Context c, boolean checked, View.OnClickListener l) {
        android.widget.FrameLayout w = new android.widget.FrameLayout(c);
        TextView b = new TextView(c);
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, 6));
        if (checked) {
            g.setColor(c.getColor(R.color.accent));
            g.setStroke(dp(c, 2), c.getColor(R.color.accent));
            b.setText("✓");
            b.setTextColor(c.getColor(R.color.on_accent));
            b.setTypeface(font(c, true));
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        } else {
            g.setColor(Color.TRANSPARENT);
            g.setStroke(dp(c, 2), c.getColor(R.color.text2));
        }
        b.setBackground(g);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(dp(c, 22), dp(c, 22), Gravity.CENTER);
        w.addView(b, lp);
        w.setMinimumWidth(dp(c, 40));
        w.setMinimumHeight(dp(c, 36));
        w.setOnClickListener(l);
        return w;
    }

    /** برچسب کوچک انتخابی (برای نوع، روزهای هفته و …). */
    static TextView chip(Context c, String label, boolean selected) {
        TextView t = text(c, label, 13.5f, selected ? R.color.on_accent : R.color.text, selected);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 12), dp(c, 7), dp(c, 12), dp(c, 7));
        t.setBackground(ripple(rect(c, selected ? R.color.accent : R.color.divider, 16)));
        t.setClickable(true);
        return t;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(c.getColor(R.color.divider));
        v.setLayoutParams(lp(c, LinearLayout.LayoutParams.MATCH_PARENT, 1, 0, 0, 4, 0, 4));
        return v;
    }

    static void toast(Context c, String s) {
        Toast.makeText(c, s, Toast.LENGTH_SHORT).show();
    }
}
