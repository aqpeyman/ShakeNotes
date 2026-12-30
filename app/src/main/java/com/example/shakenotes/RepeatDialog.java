package com.example.shakenotes;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** گفت‌وگوی تنظیم تکرار: روزانه، هفتگی (با انتخاب روزها)، ماهانه، سالانه و هر N واحد. */
final class RepeatDialog {

    interface Callback {
        void onChanged();
    }

    private static final String[] TYPE_NAMES = {"بدون تکرار", "روزانه", "هفتگی", "ماهانه", "سالانه"};
    private static final String[] UNITS = {"", "روز", "هفته", "ماه", "سال"};

    private int type;
    private int interval;
    private int days;

    private TextView[] typeChips;
    private TextView[] dayChips;
    private LinearLayout intervalRow;
    private LinearLayout daysBox;
    private TextView unitLabel;
    private TextView numLabel;
    private TextView summary;

    private RepeatDialog() { }

    static void show(final Activity a, final long noteId, final Callback cb) {
        Note n = NoteStore.get(a).get(noteId);
        if (n == null) return;
        final RepeatDialog r = new RepeatDialog();
        r.type = n.repType;
        r.interval = Math.max(1, n.repInterval);
        r.days = n.repDays;
        View v = r.build(a);
        Ui.show(Ui.dialog(a).setTitle("تکرار").setView(v)
                .setPositiveButton("ذخیره", (d, w) -> {
                    int dd = r.type == Repeat.WEEKLY ? r.days : 0;
                    Items.setRepeat(a, noteId, r.type, r.interval, dd);
                    cb.onChanged();
                })
                .setNegativeButton("انصراف", null));
    }

    private View build(final Activity a) {
        LinearLayout box = Ui.vbox(a);
        int p = Ui.dp(a, 20);
        box.setPadding(p, Ui.dp(a, 8), p, 0);
        Ui.rtl(box);

        // نوع تکرار (دو ردیف)
        typeChips = new TextView[5];
        LinearLayout r1 = Ui.hbox(a);
        LinearLayout r2 = Ui.hbox(a);
        for (int i = 0; i < 5; i++) {
            final int t = i;
            TextView c = Ui.chip(a, TYPE_NAMES[i], false);
            c.setOnClickListener(x -> {
                type = t;
                refresh(a);
            });
            typeChips[i] = c;
            (i < 3 ? r1 : r2).addView(c, Ui.wrap(a, 0, 0, 6, 6));
        }
        box.addView(r1);
        box.addView(r2);

        // هر N واحد
        intervalRow = Ui.hbox(a);
        intervalRow.addView(Ui.text(a, "هر", 15, R.color.text, true), Ui.wrap(a, 0, 0, 8, 0));
        TextView minus = Ui.button(a, "−", Ui.SOFT);
        minus.setOnClickListener(x -> {
            if (interval > 1) interval--;
            refresh(a);
        });
        numLabel = Ui.text(a, "", 17, R.color.text, true);
        numLabel.setGravity(Gravity.CENTER);
        numLabel.setMinWidth(Ui.dp(a, 36));
        TextView plus = Ui.button(a, "+", Ui.SOFT);
        plus.setOnClickListener(x -> {
            if (interval < 365) interval++;
            refresh(a);
        });
        unitLabel = Ui.text(a, "", 15, R.color.text, true);
        intervalRow.addView(minus, Ui.wrap(a, 0, 0, 0, 0));
        intervalRow.addView(numLabel, Ui.wrap(a, 4, 0, 4, 0));
        intervalRow.addView(plus, Ui.wrap(a, 0, 0, 8, 0));
        intervalRow.addView(unitLabel, Ui.wrap(a, 0, 0, 0, 0));
        box.addView(intervalRow, Ui.match(a, 0, 10, 0, 0));

        // روزهای هفته
        daysBox = Ui.vbox(a);
        daysBox.addView(Ui.text(a, "در این روزها:", 13, R.color.text2, false), Ui.wrap(a, 0, 0, 0, 4));
        dayChips = new TextView[7];
        LinearLayout d1 = Ui.hbox(a);
        LinearLayout d2 = Ui.hbox(a);
        for (int i = 0; i < 7; i++) {
            final int di = i;
            TextView c = Ui.chip(a, Repeat.weekdayName(i), false);
            c.setOnClickListener(x -> {
                days ^= 1 << di;
                refresh(a);
            });
            dayChips[i] = c;
            (i < 4 ? d1 : d2).addView(c, Ui.wrap(a, 0, 0, 6, 6));
        }
        daysBox.addView(d1);
        daysBox.addView(d2);
        box.addView(daysBox, Ui.match(a, 0, 10, 0, 0));

        summary = Ui.text(a, "", 14, R.color.accent, true);
        box.addView(summary, Ui.match(a, 0, 14, 0, 4));

        refresh(a);
        return box;
    }

    private void refresh(Activity a) {
        for (int i = 0; i < 5; i++) restyle(a, typeChips[i], TYPE_NAMES[i], i == type);
        for (int i = 0; i < 7; i++) restyle(a, dayChips[i], Repeat.weekdayName(i), (days & (1 << i)) != 0);
        intervalRow.setVisibility(type == Repeat.NONE ? View.GONE : View.VISIBLE);
        daysBox.setVisibility(type == Repeat.WEEKLY ? View.VISIBLE : View.GONE);
        numLabel.setText(Fa.digits(interval));
        unitLabel.setText(type > 0 ? UNITS[type] : "");
        int dd = type == Repeat.WEEKLY ? days : 0;
        summary.setText(Repeat.describe(type, interval, dd) + (type == Repeat.MONTHLY || type == Repeat.YEARLY
                ? "\n(در همان روز از ماه/سالِ شمسیِ اولین نوبت)" : ""));
    }

    private static void restyle(Activity a, TextView t, String label, boolean sel) {
        t.setTextColor(a.getColor(sel ? R.color.on_accent : R.color.text));
        t.setTypeface(Ui.font(a, sel));
        t.setBackground(Ui.ripple(Ui.rect(a, sel ? R.color.accent : R.color.divider, 16)));
    }
}
