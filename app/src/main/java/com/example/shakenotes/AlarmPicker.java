package com.example.shakenotes;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** گفت‌وگوی انتخاب یا حذف هشدار یک یادداشت. */
final class AlarmPicker {

    interface Callback {
        /** زمان تازه‌ی هشدار؛ صفر یعنی هشدار حذف شد. */
        void onChanged(long alarmAt);
    }

    private AlarmPicker() { }

    static void show(final Activity a, final long noteId, final long current, final Callback cb) {
        final long now = System.currentTimeMillis();
        final List<String> labels = new ArrayList<>();
        final List<Long> times = new ArrayList<>();

        int[] mins = {10, 30, 60, 120, 360};
        String[] names = {"۱۰ دقیقه دیگر", "۳۰ دقیقه دیگر", "۱ ساعت دیگر", "۲ ساعت دیگر", "۶ ساعت دیگر"};
        for (int i = 0; i < mins.length; i++) {
            long t = now + mins[i] * 60_000L;
            labels.add(names[i] + "  (" + Fa.time(t) + ")");
            times.add(t);
        }
        long tomorrow = tomorrow8(now);
        labels.add("فردا صبح  (۰۸:۰۰)");
        times.add(tomorrow);
        labels.add("انتخاب روز و ساعت…");
        times.add(-1L);
        if (current > 0) {
            labels.add("حذف هشدار");
            times.add(-2L);
        }

        AlertDialog.Builder b = Ui.dialog(a).setTitle("هشدار برای این یادداشت")
                .setItems(labels.toArray(new String[0]), (d, which) -> {
                    long t = times.get(which);
                    if (t == -1L) {
                        pickDay(a, noteId, cb);
                    } else if (t == -2L) {
                        NoteStore.get(a).clearAlarm(noteId);
                        AlarmScheduler.cancel(a, noteId);
                        Ui.toast(a, "هشدار حذف شد");
                        cb.onChanged(0);
                    } else {
                        apply(a, noteId, t, cb);
                    }
                })
                .setNegativeButton("بستن", null);
        Ui.show(b);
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

    private static void pickDay(final Activity a, final long noteId, final Callback cb) {
        final long now = System.currentTimeMillis();
        final String[] days = new String[8];
        final Calendar[] cals = new Calendar[8];
        for (int i = 0; i < 8; i++) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(now);
            c.add(Calendar.DAY_OF_YEAR, i);
            cals[i] = c;
            String prefix = i == 0 ? "امروز — " : i == 1 ? "فردا — " : i == 2 ? "پس‌فردا — " : "";
            days[i] = prefix + Fa.date(c.getTimeInMillis());
        }
        Ui.show(Ui.dialog(a).setTitle("کدام روز؟")
                .setItems(days, (d, which) -> pickTime(a, noteId, cals[which], cb))
                .setNegativeButton("بستن", null));
    }

    private static void pickTime(final Activity a, final long noteId, final Calendar day, final Callback cb) {
        Calendar init = Calendar.getInstance();
        int h = init.get(Calendar.HOUR_OF_DAY);
        int m = init.get(Calendar.MINUTE);
        TimePickerDialog tp = new TimePickerDialog(a, R.style.DialogTheme, (view, hour, minute) -> {
            Calendar c = (Calendar) day.clone();
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            if (c.getTimeInMillis() <= System.currentTimeMillis() + 5_000L) {
                Ui.toast(a, "این زمان گذشته است؛ زمان آینده انتخاب کنید");
                return;
            }
            apply(a, noteId, c.getTimeInMillis(), cb);
        }, h, m, true);
        tp.setTitle("چه ساعتی؟");
        tp.show();
    }

    private static void apply(Activity a, long noteId, long at, Callback cb) {
        NoteStore.get(a).setAlarm(noteId, at);
        AlarmScheduler.schedule(a, noteId, at);
        Prefs p = Prefs.of(a);
        if (p.alsoClockApp()) {
            Note n = NoteStore.get(a).get(noteId);
            AlarmScheduler.setInClockApp(a, at, n == null ? "" : n.body);
        }
        Ui.toast(a, "هشدار: " + Fa.when(at, System.currentTimeMillis()));
        cb.onChanged(at);
    }
}
