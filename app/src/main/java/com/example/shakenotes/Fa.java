package com.example.shakenotes;

import java.util.Calendar;

/** قالب‌بندی تاریخ شمسی، ساعت و ارقام فارسی. بدون وابستگی به اندروید. */
public final class Fa {

    private Fa() { }

    public static final String[] MONTHS = {
            "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
            "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"};

    /** اندیس = Calendar.DAY_OF_WEEK - 1 */
    private static final String[] DOW = {
            "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه", "شنبه"};

    public static String digits(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            sb.append(c >= '0' && c <= '9' ? (char) ('\u06F0' + (c - '0')) : c);
        }
        return sb.toString();
    }

    public static String digits(long v) {
        return digits(String.valueOf(v));
    }

    private static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    private static Calendar cal(long ms) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ms);
        return c;
    }

    /** مثال: ۲۱:۵۷ */
    public static String time(long ms) {
        Calendar c = cal(ms);
        return digits(two(c.get(Calendar.HOUR_OF_DAY)) + ":" + two(c.get(Calendar.MINUTE)));
    }

    /** مثال: دوشنبه ۷ دی ۱۴۰۵ */
    public static String date(long ms) {
        Calendar c = cal(ms);
        int[] j = Jalali.fromGregorian(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
        return DOW[c.get(Calendar.DAY_OF_WEEK) - 1] + " " + digits(j[2]) + " " + MONTHS[j[1] - 1] + " " + digits(j[0]);
    }

    /** مثال: ۷ دی ۱۴۰۵ */
    public static String dateNoWeekday(long ms) {
        Calendar c = cal(ms);
        int[] j = Jalali.fromGregorian(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
        return digits(j[2]) + " " + MONTHS[j[1] - 1] + " " + digits(j[0]);
    }

    /** مثال: ۱۴۰۵/۱۰/۰۷ */
    public static String dateShort(long ms) {
        Calendar c = cal(ms);
        int[] j = Jalali.fromGregorian(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
        return digits(j[0] + "/" + two(j[1]) + "/" + two(j[2]));
    }

    private static int dayNumber(Calendar c) {
        Calendar m = (Calendar) c.clone();
        m.set(Calendar.HOUR_OF_DAY, 12);
        m.set(Calendar.MINUTE, 0);
        m.set(Calendar.SECOND, 0);
        m.set(Calendar.MILLISECOND, 0);
        return (int) Math.floorDiv(m.getTimeInMillis() + m.get(Calendar.ZONE_OFFSET) + m.get(Calendar.DST_OFFSET), 86400000L);
    }

    /** مثال: «امروز ساعت ۲۱:۵۷» یا «فردا ساعت ۰۸:۰۰» یا «چهارشنبه ۹ دی ۱۴۰۵ ساعت ۱۰:۰۰» */
    public static String when(long ms, long now) {
        int diff = dayNumber(cal(ms)) - dayNumber(cal(now));
        String day;
        if (diff == 0) day = "امروز";
        else if (diff == 1) day = "فردا";
        else if (diff == 2) day = "پس‌فردا";
        else day = date(ms);
        return day + " ساعت " + time(ms);
    }

    /** مثال: «۷ دی ۱۴۰۵ · ۲۱:۵۷» */
    public static String stamp(long ms) {
        return dateNoWeekday(ms) + " · " + time(ms);
    }

    /** متن را تک‌خطی و کوتاه می‌کند. */
    public static String snippet(String s, int max) {
        if (s == null) return "";
        String one = s.replaceAll("\\s+", " ").trim();
        if (one.length() <= max) return one;
        return one.substring(0, Math.max(0, max - 1)).trim() + "…";
    }
}
