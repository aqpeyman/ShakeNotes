package com.example.shakenotes;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.AlarmClock;

import java.util.Calendar;
import java.util.List;

/** برنامه‌ریزی هشدارها با AlarmManager. */
public final class AlarmScheduler {

    public static final String ACTION_FIRE = "com.example.shakenotes.ALARM_FIRE";
    public static final String EXTRA_NOTE_ID = "note_id";

    private AlarmScheduler() { }

    private static PendingIntent firePi(Context c, long id) {
        Intent i = new Intent(c, AlarmReceiver.class)
                .setAction(ACTION_FIRE)
                .setData(Uri.parse("shakenote://alarm/" + id))
                .putExtra(EXTRA_NOTE_ID, id);
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** هشدار را در AlarmManager می‌گذارد و در تاریخچه ثبت می‌کند. */
    public static void schedule(Context c, long noteId, long whenMs) {
        scheduleRaw(c, noteId, whenMs);
        NoteStore.get(c).logPending(noteId, whenMs);
    }

    /** فقط AlarmManager (بدون ثبت در تاریخچه). */
    public static void scheduleRaw(Context c, long noteId, long whenMs) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent op = firePi(c, noteId);
        try {
            if (Perms.canExact(c)) {
                PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(whenMs, show), op);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, op);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, op);
        }
    }

    /** فقط AlarmManager. */
    public static void cancelAlarm(Context c, long noteId) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent op = firePi(c, noteId);
        am.cancel(op);
        op.cancel();
    }

    /** هشدار را برمی‌دارد و نوبت‌های در انتظارش را «لغوشده» ثبت می‌کند. */
    public static void cancel(Context c, long noteId) {
        cancelAlarm(c, noteId);
        NoteStore.get(c).logCancelPending(noteId);
    }

    /** بعد از روشن شدن گوشی یا به‌روزرسانی برنامه. */
    public static void rescheduleAll(Context c) {
        NoteStore store = NoteStore.get(c);
        long now = System.currentTimeMillis();
        List<Note> list = store.alarmsPending();
        for (Note n : list) {
            if (n.alarmAt > now + 1000) {
                schedule(c, n.id, n.alarmAt);
            } else if (n.isRepeating()) {
                // نوبتِ از دست رفته؛ به نوبت بعدی می‌رویم.
                store.logMissed(n.id, n.alarmAt);
                Notifs.missedAlarm(c, n);
                long nx = Repeat.next(now, n.alarmAt, n.repType, n.repInterval, n.repDays, java.util.TimeZone.getDefault());
                if (nx > 0) {
                    store.setTime(n.id, nx);
                    schedule(c, n.id, nx);
                }
            } else {
                store.logMissed(n.id, n.alarmAt);
                Notifs.missedAlarm(c, n);
                store.markAlarmDone(n.id);
            }
        }
    }

    /** هشدار را در برنامه‌ی ساعت خود گوشی هم می‌گذارد (فقط برای کمتر از ۲۴ ساعت دیگر). */
    public static void setInClockApp(Context c, long whenMs, String label) {
        if (whenMs - System.currentTimeMillis() > 24L * 3600L * 1000L) return;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(whenMs);
        Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, cal.get(Calendar.HOUR_OF_DAY))
                .putExtra(AlarmClock.EXTRA_MINUTES, cal.get(Calendar.MINUTE))
                .putExtra(AlarmClock.EXTRA_MESSAGE, Fa.snippet(label, 60))
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i);
        } catch (Exception ignored) {
            // برنامه‌ی ساعت پیدا نشد
        }
    }
}
