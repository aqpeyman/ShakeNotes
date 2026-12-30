package com.example.shakenotes;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** تشخیص عبارت تکرار در گفتار: «هر روز»، «هر دوشنبه و چهارشنبه»، «هر ۲ هفته»، «ماهانه» و … */
public final class RepeatParser {

    public static final class Spec {
        public int type = Repeat.NONE;
        public int interval = 1;
        public int days;
        /** متنی که برای فهمیدن زمان به TimeParser داده می‌شود (عبارت تکرار و روزهای هفته از آن برداشته شده) */
        public String timeText = "";
    }

    private static final String L = "(?<![\\p{L}\\p{N}])";
    private static final String R = "(?![\\p{L}\\p{N}])";

    private static final String[] WD_RE = {
            L + "(?<!یک\\s)(?<!دو\\s)(?<!سه\\s)(?<!چهار\\s)(?<!پنج\\s)شنبه" + R,
            L + "یک\\s?شنبه" + R,
            L + "دو\\s?شنبه" + R,
            L + "سه\\s?شنبه" + R,
            L + "چهار\\s?شنبه" + R,
            L + "پنج\\s?شنبه" + R,
            L + "جمعه" + R};

    private static final Map<String, Integer> NUMW = new HashMap<>();

    static {
        String[] w = {"یک", "یه", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه", "ده", "پانزده", "بیست", "سی"};
        int[] v = {1, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 15, 20, 30};
        for (int i = 0; i < w.length; i++) NUMW.put(w[i], v[i]);
    }

    private static final String ANYWD;

    static {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < WD_RE.length; i++) {
            if (i > 0) sb.append('|');
            sb.append("(?:").append(WD_RE[i]).append(')');
        }
        ANYWD = sb.toString();
    }

    private static final String NUM = "(\\d{1,3}|یک|یه|دو|سه|چهار|پنج|شش|هفت|هشت|نه|ده|پانزده|بیست|سی)";
    private static final Pattern EVERY_N = Pattern.compile(L + "هر\\s+" + NUM + "\\s+(روز|هفته|ماه|سال)" + R);
    private static final Pattern EVERY_WD = Pattern.compile(
            L + "هر\\s+(?:" + ANYWD + ")(?:\\s*(?:و|،|,)?\\s*(?:" + ANYWD + "))*");
    private static final Pattern EVERY_UNIT = Pattern.compile(L + "هر\\s+(روز|هفته|ماه|سال)" + R);
    private static final Pattern PERIODIC = Pattern.compile(L + "(روزانه|هر\\s*روزه|همه\\s*روزه|هفتگی|هفتگی|ماهانه|ماهیانه|سالانه|سالیانه)" + R);
    private static final Pattern EVERY_PERIOD = Pattern.compile(L + "هر\\s+(?=(?:صبح|ظهر|عصر|شب|غروب)" + R + ")");

    private RepeatParser() { }

    private static int numOf(String s) {
        Integer v = NUMW.get(s);
        if (v != null) return v;
        try {
            return Math.max(1, Math.min(365, Integer.parseInt(s)));
        } catch (Exception e) {
            return 1;
        }
    }

    private static int typeOfUnit(String u) {
        switch (u) {
            case "روز":
                return Repeat.DAILY;
            case "هفته":
                return Repeat.WEEKLY;
            case "ماه":
                return Repeat.MONTHLY;
            default:
                return Repeat.YEARLY;
        }
    }

    private static String blank(String s, int from, int to) {
        StringBuilder sb = new StringBuilder(s);
        for (int i = from; i < to && i < sb.length(); i++) sb.setCharAt(i, ' ');
        return sb.toString();
    }

    public static Spec parse(String raw) {
        Spec sp = new Spec();
        if (raw == null) return sp;
        String n = TimeParser.norm(raw);
        String time = raw;

        Matcher m = EVERY_N.matcher(n);
        if (m.find()) {
            sp.type = typeOfUnit(m.group(2));
            sp.interval = numOf(m.group(1));
            sp.timeText = blank(time, m.start(), m.end());
            return sp;
        }
        m = EVERY_WD.matcher(n);
        if (m.find()) {
            String seg = n.substring(m.start(), m.end());
            int mask = 0;
            for (int i = 0; i < WD_RE.length; i++) {
                if (Pattern.compile(WD_RE[i]).matcher(seg).find()) mask |= 1 << i;
            }
            sp.type = Repeat.WEEKLY;
            sp.interval = 1;
            sp.days = mask;
            sp.timeText = blank(time, m.start(), m.end());
            return sp;
        }
        m = EVERY_UNIT.matcher(n);
        if (m.find()) {
            sp.type = typeOfUnit(m.group(1));
            sp.timeText = blank(time, m.start(), m.end());
            return sp;
        }
        m = PERIODIC.matcher(n);
        if (m.find()) {
            String w = m.group(1);
            if (w.startsWith("روز") || w.contains("روزه")) sp.type = Repeat.DAILY;
            else if (w.startsWith("هفت")) sp.type = Repeat.WEEKLY;
            else if (w.startsWith("ماه")) sp.type = Repeat.MONTHLY;
            else sp.type = Repeat.YEARLY;
            sp.timeText = blank(time, m.start(), m.end());
            return sp;
        }
        m = EVERY_PERIOD.matcher(n);
        if (m.find()) {
            sp.type = Repeat.DAILY;
            // فقط «هر» برداشته می‌شود؛ «شب/صبح/…» می‌ماند تا ساعت از آن فهمیده شود.
            sp.timeText = blank(time, m.start(), m.end());
            return sp;
        }
        sp.timeText = time;
        return sp;
    }
}
