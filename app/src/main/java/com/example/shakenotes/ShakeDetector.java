package com.example.shakenotes;

import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.Sensor;

/**
 * تشخیص تکان دادن گوشی.
 *
 * یک «تکان» یعنی چند اوجِ پیاپی و پشت‌سرهم با جهت‌های مخالف (رفت‌وبرگشت) که هر کدام
 * از آستانه بالاتر باشند و فاصله‌ی هر دو اوج کمتر از حدود ۱۵۰ میلی‌ثانیه باشد.
 * راه رفتن و دویدن (آهسته‌تر از تکان) به این شکل تکان حساب نمی‌شوند.
 */
public final class ShakeDetector implements SensorEventListener {

    public interface Listener {
        void onShake();
    }

    public interface LevelListener {
        /** شدت لحظه‌ای (m/s²) و این‌که این نمونه یک اوج شمرده شد یا نه */
        void onLevel(float level, boolean peak);
    }

    // اندیس ۱ تا ۵ = حساسیت (۱ سخت‌گیر … ۵ خیلی حساس)
    private static final float[] THRESHOLD = {0f, 21f, 17f, 14f, 11.5f, 9.5f};
    private static final int[] REQUIRED = {0, 6, 5, 5, 4, 4};

    private static final long MIN_GAP_NS = 45_000_000L;
    private static final long MAX_GAP_NS = 150_000_000L;
    private static final float ALPHA = 0.9f;

    private final Listener listener;
    private LevelListener levelListener;
    private float threshold = THRESHOLD[3];
    private int required = REQUIRED[3];

    private boolean init;
    private float gx;
    private float gy;
    private float gz;
    private boolean hasPeak;
    private float px;
    private float py;
    private float pz;
    private long lastPeakNs;
    private int burst;

    public ShakeDetector(Listener l) {
        this.listener = l;
    }

    public void setLevelListener(LevelListener l) {
        this.levelListener = l;
    }

    public void setSensitivity(int level) {
        int s = Math.max(1, Math.min(5, level));
        threshold = THRESHOLD[s];
        required = REQUIRED[s];
    }

    public void reset() {
        init = false;
        hasPeak = false;
        burst = 0;
        lastPeakNs = 0;
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        feed(e.values[0], e.values[1], e.values[2], e.timestamp);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // لازم نیست
    }

    /** هسته‌ی الگوریتم؛ جدا از SensorEvent تا بشود آزمایشش کرد. */
    void feed(float x, float y, float z, long tNs) {
        if (!init) {
            gx = x;
            gy = y;
            gz = z;
            init = true;
            return;
        }
        gx = ALPHA * gx + (1 - ALPHA) * x;
        gy = ALPHA * gy + (1 - ALPHA) * y;
        gz = ALPHA * gz + (1 - ALPHA) * z;
        float lx = x - gx;
        float ly = y - gy;
        float lz = z - gz;
        float mag = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);

        boolean isPeak = false;
        if (mag > threshold && tNs - lastPeakNs >= MIN_GAP_NS) {
            float dot = lx * px + ly * py + lz * pz;
            if (!hasPeak || dot < 0) {
                if (!hasPeak || tNs - lastPeakNs > MAX_GAP_NS) burst = 0;
                burst++;
                px = lx;
                py = ly;
                pz = lz;
                hasPeak = true;
                lastPeakNs = tNs;
                isPeak = true;
                if (burst >= required) {
                    burst = 0;
                    hasPeak = false;
                    if (listener != null) listener.onShake();
                }
            }
        }
        if (levelListener != null) levelListener.onLevel(mag, isPeak);
    }
}
