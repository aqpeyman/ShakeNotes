package com.example.shakenotes;

import android.content.Context;

import java.util.Calendar;
import java.util.TimeZone;

/** متنِ گفته‌شده را تحلیل می‌کند، یادداشت را ذخیره و در صورت لزوم هشدار را تنظیم می‌کند. */
final class Saver {

    static final class Saved {
        long id;
        String text;
        /** صفر یعنی هشداری ندارد */
        long alarmAt;
        /** زمان از روی گفته‌ها فهمیده نشد و زمان پیش‌فرض تنظیمات گذاشته شد */
        boolean defaultTime;
    }

    private Saver() { }

    static long defaultAlarmTime(Prefs p, long now) {
        int m = p.defaultAlarmMinutes();
        if (m == Prefs.DEFAULT_TOMORROW_8) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(now);
            c.add(Calendar.DAY_OF_YEAR, 1);
            c.set(Calendar.HOUR_OF_DAY, 8);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            return c.getTimeInMillis();
        }
        return now + m * 60_000L;
    }

    /** @param allowClockApp فقط از صفحه‌ی در پیش‌زمینه درست است (برنامه‌ی ساعت را باز می‌کند) */
    static Saved save(Context c, String raw, boolean allowClockApp) {
        Prefs p = Prefs.of(c);
        long now = System.currentTimeMillis();
        TimeParser.Result r = TimeParser.analyze(raw, now, TimeZone.getDefault(), p.alertWords());
        Saved s = new Saved();
        s.text = r.noteText;
        if (r.alarmRequested) {
            if (r.when > now + 10_000L) {
                s.alarmAt = r.when;
            } else {
                s.alarmAt = defaultAlarmTime(p, now);
                s.defaultTime = true;
            }
        }
        s.id = NoteStore.get(c).insert(s.text, s.alarmAt);
        if (s.alarmAt > 0) {
            AlarmScheduler.schedule(c, s.id, s.alarmAt);
            if (allowClockApp && p.alsoClockApp()) AlarmScheduler.setInClockApp(c, s.alarmAt, s.text);
        }
        return s;
    }
}
