package com.example.shakenotes;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * قاعده‌ی تکرار هشدار/کار. ماهانه و سالانه بر پایه‌ی تقویم شمسی است.
 * روزهای هفته: بیت ۰ = شنبه … بیت ۶ = جمعه.
 */
public final class Repeat {

    public static final int NONE = 0;
    public static final int DAILY = 1;
    public static final int WEEKLY = 2;
    public static final int MONTHLY = 3;
    public static final int YEARLY = 4;

    private static final String[] WD = {"شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه"};

    private Repeat() { }

    public static String weekdayName(int idx) {
        return WD[idx];
    }

    /** شاخص روز هفته (شنبه = ۰) */
    public static int wdIndex(Calendar c) {
        return c.get(Calendar.DAY_OF_WEEK) % 7;
    }

    private static Calendar cal(long ms, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(ms);
        return c;
    }

    /** نوبت بعدیِ بعد از cur (بدون در نظر گرفتن «الان»). */
    public static long advance(long cur, int type, int interval, int days, TimeZone tz) {
        int n = Math.max(1, interval);
        Calendar c = cal(cur, tz);
        switch (type) {
            case DAILY:
                c.add(Calendar.DAY_OF_YEAR, n);
                return c.getTimeInMillis();
            case WEEKLY: {
                int mask = days & 0x7F;
                int wd = wdIndex(c);
                if (mask == 0) mask = 1 << wd;
                for (int d = wd + 1; d <= 6; d++) {
                    if ((mask & (1 << d)) != 0) {
                        c.add(Calendar.DAY_OF_YEAR, d - wd);
                        return c.getTimeInMillis();
                    }
                }
                c.add(Calendar.DAY_OF_YEAR, -wd + 7 * n);
                for (int d = 0; d <= 6; d++) {
                    if ((mask & (1 << d)) != 0) {
                        c.add(Calendar.DAY_OF_YEAR, d);
                        return c.getTimeInMillis();
                    }
                }
                return c.getTimeInMillis();
            }
            case MONTHLY:
            case YEARLY: {
                int[] j = Jalali.fromGregorian(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
                int anchor = days > 0 && days <= 31 ? days : j[2];
                int jy = j[0];
                int jm = j[1];
                if (type == MONTHLY) {
                    int idx = jm - 1 + n;
                    jy += idx / 12;
                    jm = idx % 12 + 1;
                } else {
                    jy += n;
                }
                int jd = Math.min(anchor, Jalali.daysInMonth(jy, jm));
                int[] g = Jalali.toGregorian(jy, jm, jd);
                c.set(g[0], g[1] - 1, g[2]);
                return c.getTimeInMillis();
            }
            default:
                return cur;
        }
    }

    /**
     * اولین نوبتی که از start (شامل خودش) با قاعده می‌خواند.
     * فقط برای هفتگی با روزهای مشخص، start را به نزدیک‌ترین روزِ انتخاب‌شده می‌برد.
     */
    public static long firstOnOrAfter(long start, int type, int days, TimeZone tz) {
        if (type != WEEKLY) return start;
        int mask = days & 0x7F;
        if (mask == 0) return start;
        Calendar c = cal(start, tz);
        for (int d = 0; d < 7; d++) {
            if ((mask & (1 << wdIndex(c))) != 0) return c.getTimeInMillis();
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        return start;
    }

    /** اولین نوبتِ پس از after، با شروع از cur. */
    public static long next(long after, long cur, int type, int interval, int days, TimeZone tz) {
        long t = cur;
        for (int i = 0; i < 40000; i++) {
            long nx = advance(t, type, interval, days, tz);
            if (nx <= t) return 0;
            t = nx;
            if (t > after) return t;
        }
        return 0;
    }

    private static String digitsOf(int v) {
        return Fa.digits(v);
    }

    public static String describe(int type, int interval, int days) {
        int n = Math.max(1, interval);
        switch (type) {
            case DAILY:
                return n == 1 ? "هر روز" : "هر " + digitsOf(n) + " روز";
            case WEEKLY: {
                String base = n == 1 ? "هر هفته" : "هر " + digitsOf(n) + " هفته";
                int mask = days & 0x7F;
                if (mask == 0) return base;
                StringBuilder sb = new StringBuilder();
                for (int d = 0; d <= 6; d++) {
                    if ((mask & (1 << d)) != 0) {
                        if (sb.length() > 0) sb.append("، ");
                        sb.append(WD[d]);
                    }
                }
                return base + " (" + sb + ")";
            }
            case MONTHLY:
                return n == 1 ? "هر ماه" : "هر " + digitsOf(n) + " ماه";
            case YEARLY:
                return n == 1 ? "هر سال" : "هر " + digitsOf(n) + " سال";
            default:
                return "بدون تکرار";
        }
    }
}
