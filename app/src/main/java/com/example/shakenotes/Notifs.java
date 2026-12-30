package com.example.shakenotes;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

/** کانال‌ها و ساخت اعلان‌ها. */
final class Notifs {

    static final String CH_SERVICE = "shake_service";
    static final String CH_RING = "alarm_ring";
    static final String CH_BACKUP = "alarm_backup";
    static final String CH_PROMPT = "dictate_prompt";
    static final String CH_INFO = "info";

    static final int ID_SERVICE = 1001;
    static final int ID_RING = 1002;
    static final int ID_PROMPT = 1003;
    static final int ID_INFO_BASE = 2000;

    private Notifs() { }

    static void ensureChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;

        NotificationChannel svc = new NotificationChannel(CH_SERVICE, "گوش‌به‌زنگ تکان", NotificationManager.IMPORTANCE_LOW);
        svc.setDescription("اعلان دائمی که نشان می‌دهد تکان دادن گوشی فعال است");
        svc.setShowBadge(false);
        nm.createNotificationChannel(svc);

        NotificationChannel ring = new NotificationChannel(CH_RING, "زنگ هشدار یادداشت", NotificationManager.IMPORTANCE_HIGH);
        ring.setDescription("هنگام زنگ خوردن هشدار نمایش داده می‌شود");
        ring.setSound(null, null);
        ring.enableVibration(false);
        nm.createNotificationChannel(ring);

        AudioAttributes alarmAttrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        Uri alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        NotificationChannel backup = new NotificationChannel(CH_BACKUP, "هشدار (پشتیبان)", NotificationManager.IMPORTANCE_HIGH);
        backup.setDescription("اگر زنگ اصلی اجازه‌ی اجرا نگرفت، با این اعلان هشدار داده می‌شود");
        backup.setSound(alarmSound, alarmAttrs);
        backup.enableVibration(true);
        backup.setVibrationPattern(new long[]{0, 500, 300, 500, 300, 500});
        nm.createNotificationChannel(backup);

        NotificationChannel prompt = new NotificationChannel(CH_PROMPT, "شروع ضبط صدا", NotificationManager.IMPORTANCE_HIGH);
        prompt.setDescription("اگر اندروید اجازه‌ی باز شدن خودکار را ندهد، با این اعلان می‌توانید ضبط را شروع کنید");
        prompt.setSound(null, null);
        nm.createNotificationChannel(prompt);

        NotificationChannel info = new NotificationChannel(CH_INFO, "اطلاعیه‌ها", NotificationManager.IMPORTANCE_DEFAULT);
        info.setDescription("هشدارهای از دست رفته و پیام‌های دیگر");
        nm.createNotificationChannel(info);
    }

    static PendingIntent activity(Context c, int requestCode, Intent i) {
        return PendingIntent.getActivity(c, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent openMain(Context c) {
        return activity(c, 1, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP));
    }

    static Intent dictateIntent(Context c, String source) {
        Intent i = new Intent(c, DictateActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra(DictateActivity.EXTRA_SOURCE, source);
        return i;
    }

    @SuppressWarnings("deprecation")
    static Notification shakeService(Context c) {
        PendingIntent stop = PendingIntent.getService(c, 2,
                new Intent(c, ShakeService.class).setAction(ShakeService.ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent rec = activity(c, 3, dictateIntent(c, "notification"));
        Notification.Builder b = new Notification.Builder(c, CH_SERVICE)
                .setSmallIcon(R.drawable.ic_stat_mic)
                .setContentTitle("تکان دادن گوشی فعال است")
                .setContentText("گوشی را تکان دهید تا ضبط صدا شروع شود")
                .setOngoing(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setContentIntent(openMain(c))
                .addAction(0, "شروع ضبط", rec)
                .addAction(0, "خاموش کردن", stop);
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.build();
    }

    /** وقتی اندروید اجازه‌ی باز شدن خودکار صفحه را نداد. */
    static void promptDictation(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        PendingIntent pi = activity(c, 11, dictateIntent(c, "prompt"));
        Notification n = new Notification.Builder(c, CH_PROMPT)
                .setSmallIcon(R.drawable.ic_stat_mic)
                .setContentTitle("برای شروع ضبط صدا لمس کنید")
                .setContentText("اندروید اجازه‌ی باز شدن خودکار را نداد (راهنمای تنظیمات را ببینید).")
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .setAutoCancel(true)
                .setTimeoutAfter(30000)
                .build();
        nm.notify(ID_PROMPT, n);
    }

    @SuppressWarnings("deprecation")
    static Notification ringing(Context c, Note n) {
        String text = n == null ? "هشدار" : Fa.snippet(n.body, 160);
        long id = n == null ? -1 : n.id;
        Intent full = new Intent(c, AlarmActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(AlarmScheduler.EXTRA_NOTE_ID, id);
        PendingIntent fullPi = activity(c, 21, full);
        PendingIntent stop = PendingIntent.getService(c, 22,
                new Intent(c, AlarmService.class).setAction(AlarmService.ACTION_STOP).putExtra(AlarmScheduler.EXTRA_NOTE_ID, id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent snooze = PendingIntent.getService(c, 23,
                new Intent(c, AlarmService.class).setAction(AlarmService.ACTION_SNOOZE).putExtra(AlarmScheduler.EXTRA_NOTE_ID, id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        int mins = Prefs.of(c).snoozeMinutes();
        return new Notification.Builder(c, CH_RING)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle("⏰ هشدار " + (n == null ? "" : TaskParser.kindName(n.kind)))
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setCategory(Notification.CATEGORY_ALARM)
                .setPriority(Notification.PRIORITY_MAX)
                .setOngoing(true)
                .setContentIntent(fullPi)
                .setFullScreenIntent(fullPi, true)
                .addAction(0, "توقف", stop)
                .addAction(0, Fa.digits(mins) + " دقیقه بعد", snooze)
                .build();
    }

    /** اگر سرویس زنگ شروع نشد، با اعلانِ صدادار هشدار می‌دهد. */
    static void backupAlarm(Context c, Note n) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null || n == null) return;
        PendingIntent open = activity(c, 31, new Intent(c, NoteEditorActivity.class)
                .putExtra(NoteEditorActivity.EXTRA_ID, n.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Notification nt = new Notification.Builder(c, CH_BACKUP)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle("⏰ هشدار یادداشت")
                .setContentText(Fa.snippet(n.body, 160))
                .setStyle(new Notification.BigTextStyle().bigText(n.body))
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build();
        nm.notify(ID_INFO_BASE + (int) (n.id % 1000), nt);
    }

    static void missedAlarm(Context c, Note n) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null || n == null) return;
        PendingIntent open = activity(c, 32, new Intent(c, NoteEditorActivity.class)
                .putExtra(NoteEditorActivity.EXTRA_ID, n.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Notification nt = new Notification.Builder(c, CH_INFO)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle("هشدار از دست رفته · " + Fa.when(n.alarmAt, System.currentTimeMillis()))
                .setContentText(Fa.snippet(n.body, 160))
                .setStyle(new Notification.BigTextStyle().bigText(n.body))
                .setAutoCancel(true)
                .setContentIntent(open)
                .build();
        nm.notify(ID_INFO_BASE + (int) (n.id % 1000), nt);
    }
}
