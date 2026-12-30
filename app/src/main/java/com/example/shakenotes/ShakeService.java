package com.example.shakenotes;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** سرویس پیش‌زمینه که شتاب‌سنج را گوش می‌دهد و با تکان، صفحه‌ی ضبط صدا را باز می‌کند. */
public final class ShakeService extends Service implements ShakeDetector.Listener {

    public static final String ACTION_STOP = "com.example.shakenotes.SHAKE_STOP";
    public static final String ACTION_REFRESH = "com.example.shakenotes.SHAKE_REFRESH";

    private static final long COOLDOWN_MS = 3500L;

    private static volatile boolean running;

    public static boolean isRunning() {
        return running;
    }

    public static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, ShakeService.class));
        } catch (Exception ignored) {
            // اندروید اجازه‌ی شروع از پس‌زمینه را نداد
        }
    }

    public static void stop(Context c) {
        c.stopService(new Intent(c, ShakeService.class));
    }

    public static void refresh(Context c) {
        if (running) {
            try {
                c.startForegroundService(new Intent(c, ShakeService.class).setAction(ACTION_REFRESH));
            } catch (Exception ignored) {
                // مهم نیست
            }
        }
    }

    private final Handler h = new Handler(Looper.getMainLooper());
    private Prefs prefs;
    private SensorManager sm;
    private Sensor acc;
    private ShakeDetector detector;
    private PowerManager.WakeLock wl;
    private boolean registered;
    private long lastShake;
    private BroadcastReceiver screenReceiver;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        prefs = Prefs.of(this);
        Notifs.ensureChannels(this);
        startFg();
        running = true;

        detector = new ShakeDetector(this);
        detector.setSensitivity(prefs.sensitivity());
        sm = getSystemService(SensorManager.class);
        acc = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        registerSensor();
        applyWakeLock();

        screenReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                // بعضی گوشی‌ها با خاموش شدن صفحه، شنونده‌ی حسگر را رها می‌کنند؛ دوباره ثبتش می‌کنیم.
                h.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        unregisterSensor();
                        registerSensor();
                    }
                }, 500);
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(screenReceiver, f);
        }
    }

    private void startFg() {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifs.ID_SERVICE, Notifs.shakeService(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(Notifs.ID_SERVICE, Notifs.shakeService(this));
        }
    }

    private void registerSensor() {
        if (registered || sm == null || acc == null) return;
        detector.reset();
        registered = sm.registerListener(detector, acc, SensorManager.SENSOR_DELAY_GAME);
    }

    private void unregisterSensor() {
        if (registered && sm != null) sm.unregisterListener(detector);
        registered = false;
    }

    private void applyWakeLock() {
        boolean want = prefs.screenOffListening();
        if (want) {
            if (wl == null) {
                PowerManager pm = getSystemService(PowerManager.class);
                wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ShakeNotes:shake");
                wl.setReferenceCounted(false);
            }
            if (!wl.isHeld()) wl.acquire();
        } else if (wl != null && wl.isHeld()) {
            wl.release();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(a)) {
            prefs.setServiceEnabled(false);
            stopSelf();
            return START_NOT_STICKY;
        }
        startFg();
        if (ACTION_REFRESH.equals(a)) {
            detector.setSensitivity(prefs.sensitivity());
            applyWakeLock();
        }
        return START_STICKY;
    }

    @Override
    public void onShake() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastShake < COOLDOWN_MS) return;
        if (DictateActivity.isActive() || AlarmService.isRinging()) return;
        lastShake = now;
        if (prefs.vibrate()) buzz();
        launchDictation();
    }

    private void buzz() {
        try {
            Vibrator v = getSystemService(Vibrator.class);
            if (v != null) v.vibrate(VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {
            // مهم نیست
        }
    }

    private void launchDictation() {
        final long before = System.currentTimeMillis();
        try {
            startActivity(Notifs.dictateIntent(this, "shake"));
        } catch (Exception e) {
            Notifs.promptDictation(this);
            return;
        }
        // اندروید/شیائومی گاهی بدون خطا جلوی باز شدن را می‌گیرد؛ اگر صفحه باز نشد، اعلان لمسی نشان بده.
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (prefs.lastDictateStart() < before) Notifs.promptDictation(ShakeService.this);
            }
        }, 1800);
    }

    @Override
    public void onDestroy() {
        running = false;
        h.removeCallbacksAndMessages(null);
        unregisterSensor();
        if (screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver);
            } catch (Exception ignored) {
                // مهم نیست
            }
        }
        if (wl != null && wl.isHeld()) wl.release();
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
