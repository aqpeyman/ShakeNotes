package com.example.shakenotes;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * تحلیل متن فارسی گفتاری: پیدا کردن کلمه‌ی «هشدار» و زمانِ آن.
 * این کلاس به اندروید وابسته نیست.
 *
 * نمونه‌ی جمله‌هایی که فهمیده می‌شود:
 *   «ده دقیقه دیگه هشدار بذار»، «نیم ساعت دیگه»، «یک ساعت و نیم دیگه»،
 *   «فردا ساعت ۸ صبح»، «ساعت هشت و نیم شب»، «ساعت ۱۴:۳۰»، «ده دقیقه به هشت»،
 *   «پس‌فردا ساعت ۹»، «دوشنبه ساعت ۱۰ صبح»، «۱۵ دی ساعت ۱۰»، «سه روز دیگه»،
 *   «فردا صبح»، «امشب»، «ظهر»، «هفته‌ی بعد».
 */
public final class TimeParser {

    private TimeParser() { }

    public static final String DEFAULT_ALERT_WORDS = "هشدار,آلارم,الارم,یادآوری,یادآور,alarm,reminder";

    public static final class Result {
        /** کلمه‌ی هشدار در متن گفته شده است؟ */
        public boolean alarmRequested;
        /** متن یادداشت بدون عبارت فرمان («هشدار بذار» و مانند آن). */
        public String noteText = "";
        /** زمان هشدار (میلی‌ثانیه)؛ صفر یعنی زمان تشخیص داده نشد. */
        public long when;
    }

    // ───────────────────────── الگوها و جدول‌ها ─────────────────────────

    private static final String L = "(?<![\\p{L}\\p{N}])";
    private static final String R = "(?![\\p{L}\\p{N}])";

    private static final Pattern SEP_NOT_DIGIT = Pattern.compile("(?<!\\d)[.:/\\-]|[.:/\\-](?!\\d)");
    private static final Pattern PUNCT = Pattern.compile("[,!?;\"\u201C\u201D\u00AB\u00BB()\\[\\]{}\u2026*_]");
    private static final Pattern DIGIT_LETTER = Pattern.compile("(?<=\\d)(?=\\p{L})|(?<=\\p{L})(?=\\d)");
    private static final Pattern DATE_TOK = Pattern.compile("(\\d{4})[/-](\\d{1,2})[/-](\\d{1,2})");

    private static final List<Object[]> PHRASES = new ArrayList<>();
    private static final Map<String, Integer> ONES = new HashMap<>();
    private static final Map<String, Integer> TEENS = new HashMap<>();
    private static final Map<String, Integer> TENS = new HashMap<>();
    private static final Map<String, Integer> HUNDREDS = new HashMap<>();
    private static final Map<String, Integer> ORD_ONES = new HashMap<>();
    private static final Map<String, Integer> ORD_TEENS = new HashMap<>();
    private static final Map<String, Integer> ORD_TENS = new HashMap<>();
    private static final Map<String, Integer> MONTHS = new HashMap<>();
    private static final Map<String, int[]> UNIT = new HashMap<>();
    private static final Set<String> FUTURE = new HashSet<>();
    private static final Set<String> PERIODS = new HashSet<>();

    private static void ph(String re, String token) {
        PHRASES.add(new Object[]{Pattern.compile(L + "(?:" + re + ")" + R), token});
    }

    private static void fill(Map<String, Integer> m, String words, String vals) {
        String[] w = words.split(",");
        String[] v = vals.split(",");
        for (int i = 0; i < w.length; i++) m.put(w[i], Integer.parseInt(v[i]));
    }

    static {
        // روزهای هفته (شنبه=0 … جمعه=6)
        ph("یک\\s*شنبه", "wd1");
        ph("دو\\s*شنبه", "wd2");
        ph("سه\\s*شنبه", "wd3");
        ph("چهار\\s*شنبه", "wd4");
        ph("پنج\\s*شنبه", "wd5");
        ph("جمعه", "wd6");
        ph("شنبه", "wd0");
        // روز
        ph("پس\\s*فردا", "dayafter");
        ph("فردا", "tomorrow");
        ph("امروز", "today");
        ph("امشب", "tonight");
        ph("نیمه\\s*شب", "pmidnight");
        ph("بعد\\s*از\\s*ظهر", "pafternoon");
        ph("هفته\\s*(?:ی\\s*)?(?:بعد|بعدی|آینده|آتی)", "nextweek");
        ph("صبح|بامداد|سحر", "pmorning");
        ph("ظهر", "pnoon");
        ph("عصر|غروب", "pevening");
        ph("شب", "pnight");
        // کسرها و واحدها
        ph("ربع", "quarter");
        ph("نیم", "half");
        ph("بدون", "minus");
        ph("دقیقه", "min");
        ph("ثانیه", "sec");
        ph("ساعت", "hour");
        ph("روز", "day");
        ph("(?:یک\\s*)?ماه\\s*(?:ی\\s*)?(?:بعد|بعدی|آینده)", "1 month دیگه");
        ph("(?:یک\\s*)?سال\\s*(?:ی\\s*)?(?:بعد|بعدی|آینده)", "1 year دیگه");
        ph("هفته", "week");
        ph("ماه", "month");
        ph("سال", "year");

        fill(ONES, "صفر,یک,یه,دو,سه,چهار,چار,پنج,شش,شیش,هفت,هشت,نه", "0,1,1,2,3,4,4,5,6,6,7,8,9");
        fill(TEENS, "ده,یازده,دوازده,سیزده,چهارده,چارده,پانزده,پونزده,شانزده,شونزده,هفده,هجده,نوزده",
                "10,11,12,13,14,14,15,15,16,16,17,18,19");
        fill(TENS, "بیست,سی,چهل,پنجاه,شصت,هفتاد,هشتاد,نود", "20,30,40,50,60,70,80,90");
        fill(HUNDREDS, "صد,یکصد,دویست,سیصد,چهارصد,پانصد,ششصد,هفتصد,هشتصد,نهصد",
                "100,100,200,300,400,500,600,700,800,900");
        fill(ORD_ONES, "اول,یکم,دوم,سوم,چهارم,پنجم,ششم,هفتم,هشتم,نهم", "1,1,2,3,4,5,6,7,8,9");
        fill(ORD_TEENS, "دهم,یازدهم,دوازدهم,سیزدهم,چهاردهم,پانزدهم,شانزدهم,هفدهم,هجدهم,نوزدهم",
                "10,11,12,13,14,15,16,17,18,19");
        fill(ORD_TENS, "بیستم,سیم,چهلم", "20,30,40");
        fill(MONTHS, "فروردین,اردیبهشت,خرداد,تیر,مرداد,شهریور,مهر,آبان,آذر,دی,بهمن,اسفند",
                "1,2,3,4,5,6,7,8,9,10,11,12");

        UNIT.put("sec", new int[]{1, 0});
        UNIT.put("min", new int[]{60, 1});
        UNIT.put("hour", new int[]{3600, 2});
        UNIT.put("day", new int[]{86400, 3});
        UNIT.put("week", new int[]{604800, 4});
        UNIT.put("month", new int[]{2592000, 5});
        UNIT.put("year", new int[]{31536000, 6});

        for (String s : new String[]{"دیگه", "دیگر", "بعد", "بعدش", "بعدا"}) FUTURE.add(s);
        for (String s : new String[]{"pmorning", "pnoon", "pafternoon", "pevening", "pnight", "pmidnight"}) PERIODS.add(s);
    }

    // ───────────────────────── نرمال‌سازی ─────────────────────────

    /**
     * نرمال‌سازی «یک‌به‌یک»: طول رشته تغییر نمی‌کند، پس اندیس‌ها با متن اصلی یکی است.
     */
    public static String norm(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\u064A':
                case '\u0649':
                    c = '\u06CC';
                    break;
                case '\u0643':
                    c = '\u06A9';
                    break;
                case '\u0629':
                    c = '\u0647';
                    break;
                case '\u0623':
                case '\u0625':
                case '\u0671':
                    c = '\u0627';
                    break;
                case '\u200C':
                case '\u200D':
                case '\u200E':
                case '\u200F':
                    c = ' ';
                    break;
                case '\u060C':
                case '\u061B':
                    c = ',';
                    break;
                case '\u061F':
                    c = '?';
                    break;
                default:
                    if (c >= '\u06F0' && c <= '\u06F9') c = (char) ('0' + (c - '\u06F0'));
                    else if (c >= '\u0660' && c <= '\u0669') c = (char) ('0' + (c - '\u0660'));
                    else c = Character.toLowerCase(c);
            }
            sb.append(c);
        }
        return sb.toString();
    }

    // ───────────────────────── تشخیص دستور هشدار ─────────────────────────

    public static Result analyze(String raw, long now, TimeZone tz, List<String> alertWords) {
        Result r = new Result();
        if (raw == null) return r;
        r.noteText = raw.trim();
        Matcher m = alertPattern(alertWords).matcher(norm(raw));
        StringBuilder out = new StringBuilder();
        int last = 0;
        boolean found = false;
        while (m.find()) {
            found = true;
            out.append(raw, last, m.start());
            last = m.end();
        }
        if (!found) return r;
        out.append(raw, last, raw.length());
        r.alarmRequested = true;
        String cleaned = tidy(out.toString());
        r.noteText = cleaned.isEmpty() ? raw.trim() : cleaned;
        r.when = parseWhen(raw, now, tz);
        return r;
    }

    private static Pattern alertPattern(List<String> words) {
        List<String> ws = new ArrayList<>();
        if (words != null) {
            for (String w : words) {
                String n = norm(w).trim();
                if (!n.isEmpty()) ws.add(Pattern.quote(n));
            }
        }
        if (ws.isEmpty()) {
            for (String w : DEFAULT_ALERT_WORDS.split(",")) ws.add(Pattern.quote(norm(w)));
        }
        StringBuilder core = new StringBuilder();
        for (int i = 0; i < ws.size(); i++) {
            if (i > 0) core.append('|');
            core.append(ws.get(i));
        }
        String re = L + "(?:(?:یه|یک)\\s+)?(?:" + core + ")" + R
                + "(?:\\s+(?:هم|رو|را|برام|برایم|براش|برایش|برای\\s+من|لطفا))*"
                + "(?:\\s+(?:بذار|بگذار|بزار|بذارید|بگذارید|بنداز|بزن|بده|بذاری|بگذاری|ست\\s+کن|تنظیم\\s+کن|بساز|کن))?";
        return Pattern.compile(re, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    private static String tidy(String s) {
        s = s.replaceAll("\\s+", " ").trim();
        s = s.replaceAll("^[\\s,.:;\u060C\u061B\\-\u2013\u2014]+", "").replaceAll("[\\s,.:;\u060C\u061B\\-\u2013\u2014]+$", "");
        s = s.replaceAll("^(?:و|که|هم|ولی|اما)\\s+", "");
        s = s.replaceAll("\\s+(?:و|که|هم|ولی|اما|لطفا)$", "");
        return s.trim();
    }

    // ───────────────────────── تشخیص زمان ─────────────────────────

    /** @return زمان هشدار به میلی‌ثانیه؛ صفر یعنی چیزی فهمیده نشد. */
    public static long parseWhen(String raw, long now, TimeZone tz) {
        if (raw == null) return 0;
        List<String> t = tokens(raw);
        if (t.isEmpty()) return 0;
        boolean[] used = new boolean[t.size()];
        Dur dur = findDuration(t, used);
        Clock clock = findClock(t, used);
        DateInfo date = findDate(t, used);
        long v = compose(now, tz, dur, clock, date);
        return v > now ? v : 0;
    }

    private static List<String> tokens(String raw) {
        String s = norm(raw);
        s = SEP_NOT_DIGIT.matcher(s).replaceAll(" ");
        s = PUNCT.matcher(s).replaceAll(" ");
        s = DIGIT_LETTER.matcher(s).replaceAll(" ");
        for (Object[] p : PHRASES) {
            s = ((Pattern) p[0]).matcher(s).replaceAll(" " + p[1] + " ");
        }
        List<String> t = new ArrayList<>();
        for (String x : s.trim().split("\\s+")) {
            if (!x.isEmpty()) t.add(x);
        }
        return convertNumbers(t);
    }

    // ── اعداد حروفی ← رقم ──

    private static List<String> convertNumbers(List<String> t) {
        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < t.size()) {
            int[] r = numAt(t, i);
            if (r != null) {
                out.add(String.valueOf(r[0]));
                i = r[1];
            } else {
                out.add(t.get(i));
                i++;
            }
        }
        return out;
    }

    private static int[] numAt(List<String> t, int i) {
        Integer h = HUNDREDS.get(t.get(i));
        if (h != null) {
            int total = h;
            int j = i + 1;
            if (j + 1 < t.size() && t.get(j).equals("و")) {
                int[] sub = under100(t, j + 1);
                if (sub != null) {
                    total += sub[0];
                    j = sub[1];
                }
            }
            return new int[]{total, j};
        }
        return under100(t, i);
    }

    private static int[] under100(List<String> t, int i) {
        int n = t.size();
        String w = t.get(i);
        Integer v = TENS.get(w);
        if (v != null) {
            int total = v;
            int j = i + 1;
            if (w.equals("سی") && j < n && t.get(j).equals("ام")) return new int[]{30, j + 1};
            if (j + 1 < n && t.get(j).equals("و")) {
                Integer o = ONES.get(t.get(j + 1));
                if (o == null || o == 0) o = ORD_ONES.get(t.get(j + 1));
                if (o != null && o > 0) {
                    total += o;
                    j += 2;
                }
            }
            return new int[]{total, j};
        }
        v = TEENS.get(w);
        if (v != null) return new int[]{v, i + 1};
        v = ONES.get(w);
        if (v != null) return new int[]{v, i + 1};
        v = ORD_ONES.get(w);
        if (v != null) return new int[]{v, i + 1};
        v = ORD_TEENS.get(w);
        if (v != null) return new int[]{v, i + 1};
        v = ORD_TENS.get(w);
        if (v != null) return new int[]{v, i + 1};
        return null;
    }

    // ── ساختارهای کمکی ──

    private static final class Piece {
        final int next;
        final long sec;
        final int rank;

        Piece(int next, long sec, int rank) {
            this.next = next;
            this.sec = sec;
            this.rank = rank;
        }
    }

    private static final class Dur {
        long sec;
        boolean dayBased;
    }

    private static final class Clock {
        int h;
        int m;
        String period;
        boolean periodOnly;
    }

    private static final class DateInfo {
        int kind;     // 0 هیچ، 1 جابه‌جایی روز، 2 روز هفته، 3 شمسی، 4 میلادی
        int off;
        int wd;
        int y;
        int m;
        int d;
        boolean tonight;
    }

    private static boolean isNum(String s) {
        int n = s.length();
        if (n == 0 || n > 4) return false;
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static int num(String s) {
        return Integer.parseInt(s);
    }

    private static boolean isClockTok(String s) {
        int n = s.length();
        if (n < 4 || n > 5) return false;
        int sep = s.indexOf(':');
        if (sep < 0) sep = s.indexOf('.');
        if (sep < 1 || sep > 2 || n - sep - 1 != 2) return false;
        for (int i = 0; i < n; i++) {
            if (i == sep) continue;
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static Clock fromClockTok(String s) {
        int sep = s.indexOf(':');
        if (sep < 0) sep = s.indexOf('.');
        Clock c = new Clock();
        c.h = Integer.parseInt(s.substring(0, sep));
        c.m = Integer.parseInt(s.substring(sep + 1));
        return valid(c) ? c : null;
    }

    private static boolean valid(Clock c) {
        return c.h >= 0 && c.h <= 24 && c.m >= 0 && c.m <= 59;
    }

    private static boolean isPeriod(String s) {
        return PERIODS.contains(s);
    }

    private static void mark(boolean[] used, int s, int e) {
        for (int k = s; k < e && k < used.length; k++) used[k] = true;
    }

    // ── مدت‌زمان نسبی: «ده دقیقه دیگه»، «یک ساعت و نیم بعد»، «بعد از ۵ دقیقه» ──

    private static Piece piece(List<String> t, int j) {
        int n = t.size();
        if (j >= n) return null;
        String a = t.get(j);
        if (isNum(a) && j + 1 < n && UNIT.containsKey(t.get(j + 1))) {
            int[] u = UNIT.get(t.get(j + 1));
            return new Piece(j + 2, (long) num(a) * u[0], u[1]);
        }
        if (isNum(a) && j + 3 < n && t.get(j + 1).equals("و") && t.get(j + 2).equals("half")
                && UNIT.containsKey(t.get(j + 3))) {
            int[] u = UNIT.get(t.get(j + 3));
            return new Piece(j + 4, (long) num(a) * u[0] + u[0] / 2, u[1]);
        }
        if (a.equals("half") && j + 1 < n && UNIT.containsKey(t.get(j + 1))) {
            int[] u = UNIT.get(t.get(j + 1));
            return new Piece(j + 2, u[0] / 2, u[1]);
        }
        if (a.equals("quarter") && j + 1 < n && t.get(j + 1).equals("hour")) {
            return new Piece(j + 2, 900, 1);
        }
        if (isNum(a) && j + 1 < n && t.get(j + 1).equals("quarter")
                && !(j + 2 < n && t.get(j + 2).equals("به"))) {
            return new Piece(j + 2, (long) num(a) * 900, 1);
        }
        return null;
    }

    private static Dur findDuration(List<String> t, boolean[] used) {
        int n = t.size();
        for (int i = 0; i < n; i++) {
            if (used[i]) continue;
            Piece p = piece(t, i);
            if (p == null) continue;
            long total = p.sec;
            int j = p.next;
            int rank = p.rank;
            while (j < n) {
                int k = j;
                if (t.get(k).equals("و") && k + 1 < n) k++;
                String w = t.get(k);
                if ((w.equals("half") || w.equals("quarter")) && rank >= 2
                        && !(k + 1 < n && UNIT.containsKey(t.get(k + 1)))) {
                    long unit = rank == 2 ? 3600L : (rank == 3 ? 86400L : (rank == 4 ? 604800L : (rank == 5 ? 2592000L : 31536000L)));
                    total += w.equals("half") ? unit / 2 : unit / 4;
                    j = k + 1;
                    rank = 1;
                    break;
                }
                Piece q = piece(t, k);
                if (q == null || q.rank >= rank) break;
                total += q.sec;
                j = q.next;
                rank = q.rank;
            }
            boolean after = j < n && FUTURE.contains(t.get(j));
            boolean before = (i >= 1 && t.get(i - 1).equals("تا"))
                    || (i >= 2 && t.get(i - 1).equals("از") && t.get(i - 2).equals("بعد"));
            if (!after && !before) continue;
            mark(used, i, j);
            if (after) used[j] = true;
            if (before) {
                used[i - 1] = true;
                if (t.get(i - 1).equals("از")) used[i - 2] = true;
            }
            Dur d = new Dur();
            d.sec = total;
            d.dayBased = total >= 86400L && total % 86400L == 0;
            return d;
        }
        return null;
    }

    // ── ساعت: «ساعت ۸ و نیم صبح»، «۸:۳۰»، «ده دقیقه به هشت» ──

    /** @return {اندیس بعدی، تعدیل ساعت، دقیقه، نوع}؛ نوع: 0 هیچ، 1 «و نیم/ربع»، 2 «و N دقیقه»، 3 «بدون …» */
    private static int[] minutePart(List<String> t, int j, boolean[] used) {
        int n = t.size();
        if (j < n && !used[j]) {
            String w = t.get(j);
            if (w.equals("و") && j + 1 < n && !used[j + 1]) {
                String x = t.get(j + 1);
                if (x.equals("half")) return new int[]{j + 2, 0, 30, 1};
                if (x.equals("quarter")) return new int[]{j + 2, 0, 15, 1};
                if (isNum(x)) {
                    int v = num(x);
                    if (v >= 0 && v < 60) {
                        int k = j + 2;
                        if (k < n && t.get(k).equals("min")) k++;
                        return new int[]{k, 0, v, 2};
                    }
                }
            } else if (w.equals("minus") && j + 1 < n) {
                String x = t.get(j + 1);
                if (x.equals("quarter")) return new int[]{j + 2, -1, 45, 3};
                if (isNum(x)) {
                    int v = num(x);
                    if (v >= 1 && v < 60) {
                        int k = j + 2;
                        if (k < n && t.get(k).equals("min")) k++;
                        return new int[]{k, -1, 60 - v, 3};
                    }
                }
            }
        }
        return new int[]{j, 0, 0, 0};
    }

    /** «ده دقیقه به هشت»، «ربع به ۸»، «یک ربع به ۸» */
    private static Clock tryTo(List<String> t, boolean[] used, int j) {
        int n = t.size();
        if (j >= n || used[j]) return null;
        String a = t.get(j);
        int minutes = -1;
        int hIdx = -1;
        int endIdx = -1;
        if (isNum(a) && j + 3 < n && t.get(j + 1).equals("min") && t.get(j + 2).equals("به") && isNum(t.get(j + 3))) {
            minutes = num(a);
            hIdx = j + 3;
            endIdx = j + 4;
        } else if (a.equals("quarter") && j + 2 < n && t.get(j + 1).equals("به") && isNum(t.get(j + 2))) {
            minutes = 15;
            hIdx = j + 2;
            endIdx = j + 3;
        } else if (isNum(a) && j + 3 < n && t.get(j + 1).equals("quarter") && t.get(j + 2).equals("به")
                && isNum(t.get(j + 3))) {
            minutes = 15 * num(a);
            hIdx = j + 3;
            endIdx = j + 4;
        }
        if (minutes < 1 || minutes > 59) return null;
        int hh = num(t.get(hIdx));
        if (hh < 1 || hh > 24) return null;
        Clock c = new Clock();
        c.h = hh - 1;
        c.m = 60 - minutes;
        int s = j;
        int k = endIdx;
        if (k < n && isPeriod(t.get(k)) && !used[k]) {
            c.period = t.get(k);
            k++;
        } else if (j > 0 && isPeriod(t.get(j - 1)) && !used[j - 1]) {
            c.period = t.get(j - 1);
            s = j - 1;
        }
        mark(used, s, k);
        return c;
    }

    private static Clock findClock(List<String> t, boolean[] used) {
        int n = t.size();
        for (int i = 0; i < n; i++) {
            if (used[i]) continue;
            String a = t.get(i);

            if (a.equals("hour") && i + 1 < n && !used[i + 1]) {
                String b = t.get(i + 1);
                Clock c = tryTo(t, used, i + 1);
                if (c != null) {
                    used[i] = true;
                    return c;
                }
                if (isClockTok(b)) {
                    Clock cc = fromClockTok(b);
                    if (cc != null) {
                        int s = i;
                        int k = i + 2;
                        if (k < n && isPeriod(t.get(k)) && !used[k]) {
                            cc.period = t.get(k);
                            k++;
                        } else if (i > 0 && isPeriod(t.get(i - 1)) && !used[i - 1]) {
                            cc.period = t.get(i - 1);
                            s = i - 1;
                        }
                        mark(used, s, k);
                        return cc;
                    }
                }
                if (isNum(b)) {
                    int[] mp = minutePart(t, i + 2, used);
                    Clock cc = new Clock();
                    cc.h = num(b) + mp[1];
                    cc.m = mp[2];
                    int s = i;
                    int k = mp[0];
                    if (k < n && isPeriod(t.get(k)) && !used[k]) {
                        cc.period = t.get(k);
                        k++;
                    } else if (i > 0 && isPeriod(t.get(i - 1)) && !used[i - 1]) {
                        cc.period = t.get(i - 1);
                        s = i - 1;
                    }
                    if (valid(cc)) {
                        mark(used, s, k);
                        return cc;
                    }
                }
            }

            if (isClockTok(a)) {
                Clock cc = fromClockTok(a);
                if (cc != null) {
                    int s = i;
                    int k = i + 1;
                    if (k < n && isPeriod(t.get(k)) && !used[k]) {
                        cc.period = t.get(k);
                        k++;
                    } else if (i > 0 && isPeriod(t.get(i - 1)) && !used[i - 1]) {
                        cc.period = t.get(i - 1);
                        s = i - 1;
                    }
                    mark(used, s, k);
                    return cc;
                }
            }

            if (isNum(a) || a.equals("quarter")) {
                Clock c = tryTo(t, used, i);
                if (c != null) return c;
            }

            if (isNum(a) && num(a) <= 24) {
                int[] mp = minutePart(t, i + 1, used);
                int k = mp[0];
                boolean per = k < n && isPeriod(t.get(k)) && !used[k];
                if (per || mp[3] == 1 || mp[3] == 3) {
                    Clock cc = new Clock();
                    cc.h = num(a) + mp[1];
                    cc.m = mp[2];
                    if (per) {
                        cc.period = t.get(k);
                        k++;
                    }
                    if (valid(cc)) {
                        mark(used, i, k);
                        return cc;
                    }
                }
            }
        }
        // فقط بخش روز: «صبح»، «ظهر»، «عصر»، «شب»
        for (int i = 0; i < n; i++) {
            if (!used[i] && isPeriod(t.get(i))) {
                Clock cc = new Clock();
                cc.periodOnly = true;
                cc.period = t.get(i);
                used[i] = true;
                return cc;
            }
        }
        return null;
    }

    // ── تاریخ: «فردا»، «دوشنبه»، «۱۵ دی»، «۱۴۰۵/۱۰/۱۵» ──

    private static DateInfo off(int days) {
        DateInfo d = new DateInfo();
        d.kind = 1;
        d.off = days;
        return d;
    }

    private static DateInfo findDate(List<String> t, boolean[] used) {
        int n = t.size();
        DateInfo abs = null;
        DateInfo wdi = null;
        DateInfo offs = null;
        DateInfo nextWeek = null;
        for (int i = 0; i < n; i++) {
            String a = t.get(i);
            Matcher dm = DATE_TOK.matcher(a);
            if (dm.matches()) {
                int y = Integer.parseInt(dm.group(1));
                DateInfo di = new DateInfo();
                di.y = y;
                di.m = Integer.parseInt(dm.group(2));
                di.d = Integer.parseInt(dm.group(3));
                if (abs == null && y >= 1300 && y <= 1600) {
                    di.kind = 3;
                    abs = di;
                } else if (abs == null && y >= 1900 && y <= 2300) {
                    di.kind = 4;
                    abs = di;
                }
                continue;
            }
            if (isNum(a) && !used[i]) {
                int d = num(a);
                if (d >= 1 && d <= 31 && abs == null) {
                    int j = i + 1;
                    if (j < n && (t.get(j).equals("ام") || t.get(j).equals("م"))) j++;
                    Integer mo = j < n ? MONTHS.get(t.get(j)) : null;
                    if (mo != null) {
                        DateInfo di = new DateInfo();
                        di.kind = 3;
                        di.d = d;
                        di.m = mo;
                        int k = j + 1;
                        if (k < n && t.get(k).equals("ماه")) k++;
                        if (k < n && isNum(t.get(k)) && t.get(k).length() == 4) {
                            int y = num(t.get(k));
                            if (y >= 1300 && y <= 1600) di.y = y;
                        }
                        abs = di;
                    }
                }
                continue;
            }
            switch (a) {
                case "today":
                    if (offs == null) offs = off(0);
                    break;
                case "tomorrow":
                    offs = off(1);
                    break;
                case "dayafter":
                    offs = off(2);
                    break;
                case "tonight":
                    offs = off(0);
                    offs.tonight = true;
                    break;
                case "nextweek":
                    nextWeek = off(7);
                    break;
                default:
                    if (a.length() == 3 && a.startsWith("wd") && Character.isDigit(a.charAt(2))) {
                        wdi = new DateInfo();
                        wdi.kind = 2;
                        wdi.wd = a.charAt(2) - '0';
                    }
            }
        }
        if (abs != null) return abs;
        if (wdi != null) return wdi;
        if (offs != null) return offs;
        return nextWeek;
    }

    // ── ترکیب نهایی ──

    private static Calendar midnight(Calendar base, int addDays) {
        Calendar c = (Calendar) base.clone();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (addDays != 0) c.add(Calendar.DAY_OF_MONTH, addDays);
        return c;
    }

    private static int curWd(Calendar c) {
        return c.get(Calendar.DAY_OF_WEEK) % 7;   // شنبه=0، یکشنبه=1 … جمعه=6
    }

    private static Calendar jalaliMidnight(TimeZone tz, int jy, int jm, int jd) {
        if (jm < 1 || jm > 12 || jd < 1 || jd > Jalali.daysInMonth(jy, jm)) return null;
        int[] g = Jalali.toGregorian(jy, jm, jd);
        Calendar c = Calendar.getInstance(tz);
        c.clear();
        c.set(g[0], g[1] - 1, g[2], 0, 0, 0);
        return c;
    }

    private static List<int[]> resolve(Clock c, boolean explicit, boolean tonight) {
        List<int[]> r = new ArrayList<>();
        if (c == null) {
            r.add(new int[]{tonight ? 21 : 8, 0, 0});
            return r;
        }
        if (c.periodOnly) {
            switch (c.period) {
                case "pmorning":
                    r.add(new int[]{8, 0, 0});
                    break;
                case "pnoon":
                    r.add(new int[]{12, 0, 0});
                    break;
                case "pafternoon":
                    r.add(new int[]{16, 0, 0});
                    break;
                case "pevening":
                    r.add(new int[]{17, 0, 0});
                    break;
                case "pnight":
                    r.add(new int[]{21, 0, 0});
                    break;
                default:
                    r.add(new int[]{0, 0, 1});
                    break;
            }
            return r;
        }
        int h = c.h;
        int m = c.m;
        if (h == 24) {
            r.add(new int[]{0, m, 1});
            return r;
        }
        if (h > 12) {
            r.add(new int[]{h, m, 0});
            return r;
        }
        String p = c.period;
        if (p != null) {
            switch (p) {
                case "pmorning":
                    r.add(new int[]{h == 12 ? 0 : h, m, 0});
                    break;
                case "pnoon":
                    r.add(new int[]{h == 12 ? 12 : (h <= 4 ? h + 12 : h), m, 0});
                    break;
                case "pafternoon":
                case "pevening":
                    r.add(new int[]{h < 12 ? h + 12 : 12, m, 0});
                    break;
                case "pnight":
                    if (h == 12 || h == 0) {
                        r.add(new int[]{0, m, 1});
                    } else if (h >= 6) {
                        r.add(new int[]{h + 12, m, 0});
                    } else {
                        r.add(new int[]{h, m, 1});
                        if (!explicit) r.add(new int[]{h, m, 0});
                    }
                    break;
                default:   // pmidnight
                    if (h == 12 || h == 0) {
                        r.add(new int[]{0, m, 1});
                    } else {
                        r.add(new int[]{h, m, 1});
                        if (!explicit) r.add(new int[]{h, m, 0});
                    }
                    break;
            }
            return r;
        }
        if (h == 0) {
            r.add(new int[]{0, m, 0});
            return r;
        }
        if (explicit) {
            r.add(new int[]{h == 12 ? 12 : (h >= 7 ? h : h + 12), m, 0});
            return r;
        }
        int am = h % 12;
        r.add(new int[]{am, m, 0});
        r.add(new int[]{am + 12, m, 0});
        return r;
    }

    /** @return {بهترین زمانِ آینده یا 0، زودترین زمان (حتی گذشته)} */
    private static long[] candidates(Calendar day, Clock clock, boolean explicit, boolean tonight, long now) {
        long best = Long.MAX_VALUE;
        long earliest = Long.MAX_VALUE;
        for (int[] x : resolve(clock, explicit, tonight)) {
            Calendar d = (Calendar) day.clone();
            if (x[2] != 0) d.add(Calendar.DAY_OF_MONTH, x[2]);
            d.set(Calendar.HOUR_OF_DAY, x[0]);
            d.set(Calendar.MINUTE, x[1]);
            long v = d.getTimeInMillis();
            if (v < earliest) earliest = v;
            if (v > now + 1000 && v < best) best = v;
        }
        return new long[]{best == Long.MAX_VALUE ? 0 : best, earliest == Long.MAX_VALUE ? 0 : earliest};
    }

    private static long compose(long now, TimeZone tz, Dur dur, Clock clock, DateInfo date) {
        Calendar nowC = Calendar.getInstance(tz);
        nowC.setTimeInMillis(now);

        if (dur != null) {
            if (dur.dayBased && clock != null && !clock.periodOnly) {
                Calendar base = midnight(nowC, (int) (dur.sec / 86400L));
                long[] r = candidates(base, clock, true, false, now);
                return r[0];
            }
            return now + dur.sec * 1000L;
        }
        if (clock == null && date == null) return 0;

        int kind = date == null ? 0 : date.kind;
        boolean tonight = date != null && date.tonight;
        if (tonight && clock != null && clock.period == null && !clock.periodOnly) clock.period = "pnight";

        if (kind == 3) {
            int[] jn = Jalali.fromGregorian(nowC.get(Calendar.YEAR), nowC.get(Calendar.MONTH) + 1,
                    nowC.get(Calendar.DAY_OF_MONTH));
            int jy = date.y > 0 ? date.y : jn[0];
            for (int attempt = 0; attempt < 2; attempt++) {
                Calendar d = jalaliMidnight(tz, jy + attempt, date.m, date.d);
                if (d == null) return 0;
                long[] r = candidates(d, clock, true, false, now);
                if (r[0] != 0) return r[0];
                if (date.y > 0) return r[1];
            }
            return 0;
        }
        if (kind == 4) {
            Calendar d = Calendar.getInstance(tz);
            d.clear();
            d.set(date.y, date.m - 1, date.d, 0, 0, 0);
            long[] r = candidates(d, clock, true, false, now);
            return r[0] != 0 ? r[0] : r[1];
        }

        Calendar day = midnight(nowC, 0);
        boolean explicit = false;
        if (kind == 1) {
            day.add(Calendar.DAY_OF_MONTH, date.off);
            explicit = date.off >= 1;
        } else if (kind == 2) {
            day.add(Calendar.DAY_OF_MONTH, (date.wd - curWd(nowC) + 7) % 7);
            explicit = true;
        }
        long[] r = candidates(day, clock, explicit, tonight, now);
        if (r[0] != 0) return r[0];
        if (tonight && clock == null) return now + 30 * 60 * 1000L;

        Calendar x = Calendar.getInstance(tz);
        x.setTimeInMillis(r[1]);
        x.add(Calendar.DAY_OF_MONTH, kind == 2 ? 7 : 1);
        return x.getTimeInMillis();
    }
}
