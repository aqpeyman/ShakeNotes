package com.example.shakenotes;

import android.content.Context;

import java.util.Calendar;
import java.util.TimeZone;
import java.util.regex.Pattern;

/**
 * متنِ گفته‌شده (یا تایپ‌شده) را تحلیل می‌کند و یادداشت/کار/قرار/رویداد را با هشدار و تکرار ذخیره می‌کند.
 */
final class Saver {

    static final class Saved {
        long id;
        String text;
        int kind;
        /** صفر یعنی زمانی ندارد */
        long alarmAt;
        boolean alarmOn;
        /** زمان از روی گفته‌ها فهمیده نشد و زمان پیش‌فرض تنظیمات گذاشته شد */
        boolean defaultTime;
        String repeat = "";
    }

    private static final Pattern DAY_HINT = Pattern.compile(
            "(?<![\\p{L}\\p{N}])(?:امروز|فردا|پس\\s*فردا|امشب|دیگه|دیگر|بعد|"
                    + "فروردین|اردیبهشت|خرداد|تیر|مرداد|شهریور|مهر|آبان|آذر|دی|بهمن|اسفند)(?![\\p{L}\\p{N}])"
                    + "|\\d{4}\\s*[/-]\\s*\\d");

    private Saver() { }

    static long defaultStart(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 8);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= now) c.add(Calendar.DAY_OF_YEAR, 1);
        return c.getTimeInMillis();
    }

    static long defaultAlarmTime(int m, long now) {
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

    /**
     * برای تکرارشونده‌ها: اگر در گفتار روز مشخص نشده باشد، فقط ساعت را از متن می‌گیرد
     * (با راهنمای «فردا» تا «ساعت ۹» صبحِ ۹ حساب شود) و شروع را امروز/فردا می‌گذارد.
     */
    static long repeatStart(String timeText, long now, TimeZone tz) {
        if (DAY_HINT.matcher(TimeParser.norm(timeText)).find()) {
            long w = TimeParser.parseWhen(timeText, now, tz);
            return w > now ? w : defaultStart(now);
        }
        long hint = TimeParser.parseWhen(timeText + " فردا", now, tz);
        if (hint <= 0) return defaultStart(now);
        Calendar h = Calendar.getInstance(tz);
        h.setTimeInMillis(hint);
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, h.get(Calendar.HOUR_OF_DAY));
        c.set(Calendar.MINUTE, h.get(Calendar.MINUTE));
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= now + 10_000L) c.add(Calendar.DAY_OF_YEAR, 1);
        return c.getTimeInMillis();
    }

    /** نتیجه‌ی تحلیل (بدون ذخیره): خالص و قابل آزمایش. */
    static final class Plan {
        Note note = new Note();
        boolean defaultTime;
    }

    static Plan plan(String raw, int forcedKind, long now, TimeZone tz, java.util.List<String> alertWords, int defaultMinutes) {
        TaskParser.Result tp = TaskParser.strip(raw);
        int kind = tp.kind > 0 ? tp.kind : forcedKind;
        String text = tp.text;

        TimeParser.Result r = TimeParser.analyze(text, now, tz, alertWords);
        boolean alarmWord = r.alarmRequested;
        RepeatParser.Spec rep = RepeatParser.parse(text);
        boolean repeating = rep.type != Repeat.NONE && (alarmWord || kind > 0);

        Plan pl = new Plan();
        Note n = pl.note;
        n.kind = kind;
        n.body = r.noteText;

        if (repeating) {
            long start = repeatStart(rep.timeText, now, tz);
            long first = Repeat.firstOnOrAfter(start, rep.type, rep.days, tz);
            if (first <= now) first = Repeat.next(now, first, rep.type, rep.interval, rep.days, tz);
            n.alarmAt = first;
            n.alarmOn = alarmWord;
            n.repType = rep.type;
            n.repInterval = rep.interval;
            n.repDays = rep.type == Repeat.MONTHLY || rep.type == Repeat.YEARLY ? 0 : rep.days;
            if (n.repType == Repeat.WEEKLY && n.repDays == 0) {
                Calendar cc = Calendar.getInstance(tz);
                cc.setTimeInMillis(first);
                n.repDays = 1 << Repeat.wdIndex(cc);
            }
        } else {
            long w = (alarmWord || kind > 0) ? TimeParser.parseWhen(text, now, tz) : 0;
            if (w > now + 10_000L) {
                n.alarmAt = w;
                n.alarmOn = alarmWord;
            } else if (alarmWord) {
                n.alarmAt = defaultAlarmTime(defaultMinutes, now);
                n.alarmOn = true;
                pl.defaultTime = true;
            }
        }
        return pl;
    }

    /** ذخیره‌ی گفتار؛ forcedKind برای «افزودن سریع» (۰ یعنی از روی جمله تشخیص بده). */
    static Saved save(Context c, String raw, boolean allowClockApp, int forcedKind) {
        Prefs p = Prefs.of(c);
        Plan pl = plan(raw, forcedKind, System.currentTimeMillis(), TimeZone.getDefault(), p.alertWords(), p.defaultAlarmMinutes());
        Note n = pl.note;

        Saved s = new Saved();
        s.kind = n.kind;
        s.text = n.body;
        s.alarmAt = n.alarmAt;
        s.alarmOn = n.alarmOn;
        s.defaultTime = pl.defaultTime;
        if (n.repType != Repeat.NONE) s.repeat = Repeat.describe(n.repType, n.repInterval, n.repDays);

        s.id = NoteStore.get(c).insert(n);
        if (n.alarmOn && n.alarmAt > 0) {
            AlarmScheduler.schedule(c, s.id, n.alarmAt);
            if (allowClockApp && p.alsoClockApp() && !n.isRepeating()) {
                AlarmScheduler.setInClockApp(c, n.alarmAt, n.body);
            }
        }
        return s;
    }

    static Saved save(Context c, String raw, boolean allowClockApp) {
        return save(c, raw, allowClockApp, TaskParser.NOTE);
    }
}
