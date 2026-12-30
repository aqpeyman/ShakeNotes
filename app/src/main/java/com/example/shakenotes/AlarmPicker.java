package com.example.shakenotes;

import android.app.Activity;
import android.app.TimePickerDialog;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** انتخاب زمان (موعد/هشدار) برای یک یادداشت یا کار: گزینه‌های سریع، تاریخ دلخواه، تکرار و حذف. */
final class AlarmPicker {

    interface Callback {
        void onChanged();
    }

    private AlarmPicker() { }

    static void show(final Activity a, final long noteId, final Callback cb) {
        Note n = NoteStore.get(a).get(noteId);
        if (n == null) return;
        final long now = System.currentTimeMillis();
        final long cur = n.alarmAt;
        final List<String> labels = new ArrayList<>();
        final List<Long> times = new ArrayList<>();

        int[] mins = {10, 30, 60, 120, 360};
        String[] names = {"۱۰ دقیقه دیگر", "۳۰ دقیقه دیگر", "۱ ساعت دیگر", "۲ ساعت دیگر", "۶ ساعت دیگر"};
        for (int i = 0; i < mins.length; i++) {
            long t = now + mins[i] * 60_000L;
            labels.add(names[i] + "  (" + Fa.time(t) + ")");
            times.add(t);
        }
        labels.add("فردا صبح  (۰۸:۰۰)");
        times.add(tomorrow8(now));
        labels.add("هفته‌ی بعد  (همین ساعت)");
        times.add(now + 7L * 24 * 3600 * 1000);
        labels.add("انتخاب تاریخ و ساعت دلخواه…");
        times.add(-1L);
        labels.add(n.isRepeating() ? "تکرار: " + Repeat.describe(n.repType, n.repInterval, n.repDays) + " (تغییر)" : "تکرار…");
        times.add(-3L);
        if (cur > 0) {
            labels.add("حذف زمان و هشدار");
            times.add(-2L);
        }

        Ui.show(Ui.dialog(a).setTitle("زمان و هشدار")
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    long t = times.get(which);
                    if (t == -1L) {
                        pickDateTime(a, noteId, cur > now ? cur : now + 3600_000L, cb);
                    } else if (t == -3L) {
                        RepeatDialog.show(a, noteId, cb::onChanged);
                    } else if (t == -2L) {
                        Items.clearTime(a, noteId);
                        Ui.toast(a, "زمان و هشدار حذف شد");
                        cb.onChanged();
                    } else {
                        Items.setTime(a, noteId, t);
                        Ui.toast(a, "هشدار: " + Fa.when(t, System.currentTimeMillis()));
                        cb.onChanged();
                    }
                })
                .setNegativeButton("بستن", null));
    }

    private static long tomorrow8(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.add(Calendar.DAY_OF_YEAR, 1);
        c.set(Calendar.HOUR_OF_DAY, 8);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** تاریخ شمسی دلخواه (هر سالی) و بعد ساعت. */
    static void pickDateTime(final Activity a, final long noteId, final long initial, final Callback cb) {
        JalaliDateDialog.show(a, initial, day -> {
            Calendar init = Calendar.getInstance();
            init.setTimeInMillis(initial);
            TimePickerDialog tp = new TimePickerDialog(a, R.style.DialogTheme, (view, hour, minute) -> {
                Calendar c = (Calendar) day.clone();
                c.set(Calendar.HOUR_OF_DAY, hour);
                c.set(Calendar.MINUTE, minute);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                if (c.getTimeInMillis() <= System.currentTimeMillis() + 5_000L) {
                    Ui.toast(a, "این زمان گذشته است؛ زمانی در آینده انتخاب کنید");
                    return;
                }
                Items.setTime(a, noteId, c.getTimeInMillis());
                Ui.toast(a, "هشدار: " + Fa.when(c.getTimeInMillis(), System.currentTimeMillis()));
                cb.onChanged();
            }, init.get(Calendar.HOUR_OF_DAY), init.get(Calendar.MINUTE), true);
            tp.setTitle("چه ساعتی؟");
            tp.show();
        });
    }
}
