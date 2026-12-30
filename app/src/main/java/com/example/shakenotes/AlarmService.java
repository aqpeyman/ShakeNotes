package com.example.shakenotes;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** سرویس زنگ هشدار: صدا، لرزش و اعلان تمام‌صفحه. */
public final class AlarmService extends Service {

    public static final String ACTION_FIRE = "com.example.shakenotes.RING_FIRE";
    public static final String ACTION_STOP = "com.example.shakenotes.RING_STOP";
    public static final String ACTION_SNOOZE = "com.example.shakenotes.RING_SNOOZE";

    private static final long RING_MS = 90_000L;

    private static volatile boolean ringing;
    private static volatile long currentNoteId = -1;

    public static boolean isRinging() {
        return ringing;
    }

    public static long currentNote() {
        return currentNoteId;
    }

    private final Handler h = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private PowerManager.WakeLock wl;
    private final Runnable timeout = new Runnable() {
        @Override
        public void run() {
            stopAll(true);
        }
    };

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void startFg(Notification n) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(Notifs.ID_RING, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(Notifs.ID_RING, n);
        }
    }

    @Override
    public int onStartCommand(Intent in, int flags, int startId) {
        String a = in == null ? null : in.getAction();
        long id = in == null ? -1 : in.getLongExtra(AlarmScheduler.EXTRA_NOTE_ID, -1);

        if (ACTION_STOP.equals(a)) {
            stopAll(false);
            return START_NOT_STICKY;
        }
        if (ACTION_SNOOZE.equals(a)) {
            long target = id >= 0 ? id : currentNoteId;
            if (target >= 0) {
                long at = System.currentTimeMillis() + Prefs.of(this).snoozeMinutes() * 60_000L;
                Note sn = NoteStore.get(this).get(target);
                if (sn != null && sn.isRepeating()) {
                    // نوبت بعدیِ تکرار سر جایش می‌ماند؛ فقط یک زنگ موقت می‌گذاریم.
                    AlarmScheduler.scheduleRaw(this, target, at);
                } else {
                    NoteStore.get(this).setAlarm(target, at);
                    AlarmScheduler.schedule(this, target, at);
                }
            }
            stopAll(false);
            return START_NOT_STICKY;
        }

        // زنگ خوردن
        Note n = id >= 0 ? NoteStore.get(this).get(id) : null;
        startFg(Notifs.ringing(this, n));
        if (n == null || n.done) {
            stopAll(false);
            return START_NOT_STICKY;
        }
        Items.onFired(this, n);
        currentNoteId = n.id;
        if (!ringing) {
            ringing = true;
            acquireWake();
            startSound();
            startVibration();
        }
        h.removeCallbacks(timeout);
        h.postDelayed(timeout, RING_MS);
        return START_NOT_STICKY;
    }

    private void acquireWake() {
        try {
            PowerManager pm = getSystemService(PowerManager.class);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ShakeNotes:alarm");
            wl.acquire(RING_MS + 10_000L);
        } catch (Exception ignored) {
            // مهم نیست
        }
    }

    private void startSound() {
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            player.setDataSource(this, uri);
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Exception e) {
            releasePlayer();
        }
    }

    private void startVibration() {
        try {
            Vibrator v = getSystemService(Vibrator.class);
            if (v != null) v.vibrate(VibrationEffect.createWaveform(new long[]{0, 700, 400}, 0));
        } catch (Exception ignored) {
            // مهم نیست
        }
    }

    private void releasePlayer() {
        if (player != null) {
            try {
                player.stop();
            } catch (Exception ignored) {
                // مهم نیست
            }
            player.release();
            player = null;
        }
    }

    private void stopAll(boolean timedOut) {
        h.removeCallbacks(timeout);
        long id = currentNoteId;
        releasePlayer();
        try {
            Vibrator v = getSystemService(Vibrator.class);
            if (v != null) v.cancel();
        } catch (Exception ignored) {
            // مهم نیست
        }
        if (wl != null && wl.isHeld()) wl.release();
        ringing = false;
        currentNoteId = -1;
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (timedOut && id >= 0) {
            Notifs.missedAlarm(this, NoteStore.get(this).get(id));
        }
        stopSelf();
    }

    @Override
    public void onDestroy() {
        h.removeCallbacks(timeout);
        releasePlayer();
        if (wl != null && wl.isHeld()) wl.release();
        ringing = false;
        super.onDestroy();
    }

    static void sendAction(Context c, String action, long noteId) {
        c.startService(new Intent(c, AlarmService.class).setAction(action).putExtra(AlarmScheduler.EXTRA_NOTE_ID, noteId));
    }
}
