package com.example.shakenotes;

import android.content.Context;

import java.util.TimeZone;

/** منطق مشترک کار با یادداشت‌ها/کارها: زمان، تکرار، تیک انجام‌شدن، زنگ خوردن. */
final class Items {

    static final int TICK_DONE = 1;
    static final int TICK_UNDONE = 2;
    static final int TICK_NEXT = 3;

    private Items() { }

    /** وضعیت AlarmManager را با دیتابیس هماهنگ می‌کند. */
    static void reschedule(Context c, long id) {
        NoteStore st = NoteStore.get(c);
        Note n = st.get(id);
        if (n == null) {
            AlarmScheduler.cancel(c, id);
            return;
        }
        AlarmScheduler.cancelAlarm(c, id);
        long now = System.currentTimeMillis();
        if (n.alarmOn && n.alarmAt > 0 && !n.done && !n.alarmDone) {
            if (n.alarmAt > now + 1000) {
                AlarmScheduler.schedule(c, id, n.alarmAt);
                return;
            }
            if (n.isRepeating()) {
                long nx = Repeat.next(now, n.alarmAt, n.repType, n.repInterval, n.repDays, TimeZone.getDefault());
                if (nx > 0) {
                    st.setTime(id, nx);
                    AlarmScheduler.schedule(c, id, nx);
                    return;
                }
            }
        }
        st.logCancelPending(id);
    }

    /** زمان تازه (و روشن کردن زنگ). */
    static void setTime(Context c, long id, long at) {
        NoteStore st = NoteStore.get(c);
        st.setTime(id, at);
        st.setAlarmOn(id, true);
        reschedule(c, id);
        Prefs p = Prefs.of(c);
        if (p.alsoClockApp()) {
            Note n = st.get(id);
            if (n != null && !n.isRepeating()) AlarmScheduler.setInClockApp(c, at, n.body);
        }
    }

    static void clearTime(Context c, long id) {
        NoteStore.get(c).clearTime(id);
        AlarmScheduler.cancel(c, id);
    }

    static void setRing(Context c, long id, boolean on) {
        NoteStore.get(c).setAlarmOn(id, on);
        reschedule(c, id);
    }

    static void setRepeat(Context c, long id, int type, int interval, int days) {
        NoteStore st = NoteStore.get(c);
        Note n = st.get(id);
        if (n == null) return;
        st.setRepeat(id, type, interval, days);
        if (type != Repeat.NONE) {
            long now = System.currentTimeMillis();
            long at = n.alarmAt;
            if (at <= 0) {
                at = Saver.defaultStart(now);
                st.setAlarmOn(id, true);
            }
            if (at <= now) {
                long nx = Repeat.next(now, at, type, interval, days, TimeZone.getDefault());
                if (nx > 0) at = nx;
            }
            at = Repeat.firstOnOrAfter(at, type, days, TimeZone.getDefault());
            if (at != n.alarmAt) st.setTime(id, at);
        }
        reschedule(c, id);
    }

    /** تیک می‌خورد یا برمی‌دارد. خروجی: TICK_DONE / TICK_UNDONE / TICK_NEXT (تکرارشونده به نوبت بعد رفت). */
    static int toggleDone(Context c, Note n) {
        NoteStore st = NoteStore.get(c);
        long now = System.currentTimeMillis();
        if (n.done) {
            st.setDone(n.id, false, 0);
            reschedule(c, n.id);
            return TICK_UNDONE;
        }
        st.logComplete(n.id, n.alarmAt);
        if (n.isRepeating() && n.alarmAt > 0) {
            long nx = Repeat.next(Math.max(now, n.alarmAt), n.alarmAt, n.repType, n.repInterval, n.repDays, TimeZone.getDefault());
            if (nx > 0) {
                st.setTime(n.id, nx);
                reschedule(c, n.id);
                return TICK_NEXT;
            }
        }
        st.setDone(n.id, true, now);
        AlarmScheduler.cancelAlarm(c, n.id);
        return TICK_DONE;
    }

    static void delete(Context c, long id) {
        AlarmScheduler.cancelAlarm(c, id);
        NoteStore.get(c).delete(id);
    }

    /** وقتی هشدار زنگ می‌خورد: نوبت را ثبت می‌کند و برای تکرارشونده‌ها نوبت بعدی را می‌گذارد. */
    static void onFired(Context c, Note n) {
        NoteStore st = NoteStore.get(c);
        long now = System.currentTimeMillis();
        st.logFired(n.id);
        if (n.isRepeating()) {
            if (n.alarmAt > now + 30_000L) {
                // این زنگ، «چند دقیقه بعد» بوده؛ نوبت اصلی را دوباره در AlarmManager می‌گذاریم.
                AlarmScheduler.schedule(c, n.id, n.alarmAt);
            } else {
                long nx = Repeat.next(now, n.alarmAt, n.repType, n.repInterval, n.repDays, TimeZone.getDefault());
                if (nx > 0) {
                    st.setTime(n.id, nx);
                    AlarmScheduler.schedule(c, n.id, nx);
                } else {
                    st.markAlarmDone(n.id);
                }
            }
        } else {
            st.markAlarmDone(n.id);
        }
    }
}
