package com.example.shakenotes;

import android.app.Activity;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

import java.util.Calendar;

/** انتخاب تاریخ شمسی بدون محدودیت (سال ۱۳۰۰ تا ۱۷۰۰). */
final class JalaliDateDialog {

    interface OnPick {
        /** روز انتخاب‌شده (ساعت و دقیقه‌ی آن دست‌نخورده از مقدار اولیه) */
        void onPick(Calendar day);
    }

    private static final int Y_MIN = 1300;
    private static final int Y_MAX = 1700;

    private JalaliDateDialog() { }

    static void show(Activity a, long initialMs, final OnPick cb) {
        final Calendar base = Calendar.getInstance();
        base.setTimeInMillis(initialMs);
        int[] j = Jalali.fromGregorian(base.get(Calendar.YEAR), base.get(Calendar.MONTH) + 1, base.get(Calendar.DAY_OF_MONTH));

        final NumberPicker pd = new NumberPicker(a);
        final NumberPicker pm = new NumberPicker(a);
        final NumberPicker py = new NumberPicker(a);

        String[] days = new String[31];
        for (int i = 0; i < 31; i++) days[i] = Fa.digits(i + 1);
        pd.setMinValue(1);
        pd.setMaxValue(31);
        pd.setDisplayedValues(days);
        pd.setValue(j[2]);
        pd.setWrapSelectorWheel(true);

        pm.setMinValue(1);
        pm.setMaxValue(12);
        pm.setDisplayedValues(Fa.MONTHS);
        pm.setValue(j[1]);
        pm.setWrapSelectorWheel(true);

        String[] years = new String[Y_MAX - Y_MIN + 1];
        for (int i = 0; i < years.length; i++) years[i] = Fa.digits(Y_MIN + i);
        py.setMinValue(Y_MIN);
        py.setMaxValue(Y_MAX);
        py.setDisplayedValues(years);
        py.setValue(Math.max(Y_MIN, Math.min(Y_MAX, j[0])));
        py.setWrapSelectorWheel(false);

        final TextView summary = Ui.text(a, "", 14.5f, R.color.accent, true);
        summary.setGravity(Gravity.CENTER);

        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                int dim = Jalali.daysInMonth(py.getValue(), pm.getValue());
                if (pd.getValue() > dim) pd.setValue(dim);
                int[] g = Jalali.toGregorian(py.getValue(), pm.getValue(), pd.getValue());
                Calendar c = Calendar.getInstance();
                c.set(g[0], g[1] - 1, g[2], 12, 0, 0);
                summary.setText(Fa.date(c.getTimeInMillis()));
            }
        };
        NumberPicker.OnValueChangeListener l = (p, o, n) -> refresh.run();
        pd.setOnValueChangedListener(l);
        pm.setOnValueChangedListener(l);
        py.setOnValueChangedListener(l);
        refresh.run();

        LinearLayout row = Ui.hbox(a);
        row.setGravity(Gravity.CENTER);
        // در چیدمان راست‌به‌چپ، اولین فرزند سمت راست است: روز، ماه، سال
        row.addView(pd, Ui.wrap(a, 6, 0, 6, 0));
        row.addView(pm, Ui.wrap(a, 6, 0, 6, 0));
        row.addView(py, Ui.wrap(a, 6, 0, 6, 0));

        LinearLayout box = Ui.vbox(a);
        int p = Ui.dp(a, 16);
        box.setPadding(p, p, p, 0);
        box.addView(row, Ui.match(a, 0, 0, 0, 0));
        box.addView(summary, Ui.match(a, 0, 12, 0, 0));
        Ui.rtl(box);

        Ui.show(Ui.dialog(a).setTitle("کدام روز؟").setView(box)
                .setPositiveButton("ادامه", (d, w) -> {
                    refresh.run();
                    int[] g = Jalali.toGregorian(py.getValue(), pm.getValue(), pd.getValue());
                    Calendar c = (Calendar) base.clone();
                    c.set(g[0], g[1] - 1, g[2]);
                    cb.onPick(c);
                })
                .setNeutralButton("امروز", (d, w) -> {
                    Calendar c = (Calendar) base.clone();
                    Calendar t = Calendar.getInstance();
                    c.set(t.get(Calendar.YEAR), t.get(Calendar.MONTH), t.get(Calendar.DAY_OF_MONTH));
                    cb.onPick(c);
                })
                .setNegativeButton("انصراف", null));
    }
}
