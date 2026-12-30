package com.example.shakenotes;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * تشخیص دستور «اضافه کردن کار / قرار / رویداد» در گفتار.
 * مثال‌ها: «کار جدید اضافه کن خرید نان»، «یه قرار اضافه کن فردا ساعت ۹»، «اضافه کردن رویداد تولد علی».
 */
public final class TaskParser {

    public static final int NOTE = 0;
    public static final int TASK = 1;
    public static final int APPOINTMENT = 2;
    public static final int EVENT = 3;

    public static final class Result {
        /** ۰ یعنی دستوری پیدا نشد */
        public int kind;
        public String text = "";
    }

    private static final String L = "(?<![\\p{L}\\p{N}])";
    private static final String R = "(?![\\p{L}\\p{N}])";

    private static final String KIND = "(کار|تسک|وظیفه|قرار|ملاقات|رویداد|ایونت|task|event|appointment)";
    private static final String VERB = "(?:اضافه\\s*(?:کن|کردن|بکن|کنید|بکنید|کنم)|ثبت\\s*(?:کن|کردن|کنید)|ایجاد\\s*(?:کن|کردن|کنید)|درج\\s*کن|بساز|بسازید|بذار|بگذار|بزار|add|create)";
    private static final String FILL = "(?:(?:هم|لطفا|برام|برایم|برای\\s+من|رو|را)\\s+)*";

    // «کار جدید اضافه کن»، «یه قرار رو اضافه کن»
    private static final Pattern P1 = Pattern.compile(
            L + "(?:(?:یه|یک|یکی)\\s+)?" + KIND + "\\s+(?:جدید\\s+)?" + FILL + VERB + R,
            Pattern.CASE_INSENSITIVE);
    // «اضافه کن کار»، «اضافه کردن یه قرار جدید»
    private static final Pattern P2 = Pattern.compile(
            L + VERB + "\\s+" + FILL + "(?:(?:یه|یک|یکی)\\s+)?" + KIND + "(?:\\s+جدید)?" + R,
            Pattern.CASE_INSENSITIVE);
    // «کار جدید: …» یا «قرار: …» در ابتدای جمله
    private static final Pattern P3 = Pattern.compile(
            "^\\s*" + KIND + "(?:\\s+جدید)?\\s*[:：،,\\-]\\s*",
            Pattern.CASE_INSENSITIVE);

    private TaskParser() { }

    private static int kindOf(String w) {
        switch (w.toLowerCase()) {
            case "قرار":
            case "ملاقات":
            case "appointment":
                return APPOINTMENT;
            case "رویداد":
            case "ایونت":
            case "event":
                return EVENT;
            default:
                return TASK;
        }
    }

    public static String kindName(int kind) {
        switch (kind) {
            case TASK:
                return "کار";
            case APPOINTMENT:
                return "قرار";
            case EVENT:
                return "رویداد";
            default:
                return "یادداشت";
        }
    }

    public static Result strip(String raw) {
        Result r = new Result();
        r.text = raw == null ? "" : raw.trim();
        if (raw == null) return r;
        String n = TimeParser.norm(raw);
        int bestStart = -1;
        int bestEnd = -1;
        int kind = 0;
        Pattern[] ps = {P1, P2, P3};
        for (Pattern p : ps) {
            Matcher m = p.matcher(n);
            if (m.find() && (bestStart < 0 || m.start() < bestStart)) {
                bestStart = m.start();
                bestEnd = m.end();
                kind = kindOf(m.group(1));
            }
        }
        if (bestStart < 0) return r;
        String cut = (raw.substring(0, bestStart) + " " + raw.substring(bestEnd)).replaceAll("\\s+", " ").trim();
        cut = cut.replaceAll("^[\\s,.:;\u060C\u061B\\-\u2013\u2014]+", "").replaceAll("[\\s,.:;\u060C\u061B\\-\u2013\u2014]+$", "");
        r.kind = kind;
        r.text = cut.isEmpty() ? raw.trim() : cut;
        return r;
    }
}
