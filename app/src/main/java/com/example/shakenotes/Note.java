package com.example.shakenotes;

/** یک ردیف دیتابیس: یادداشت، کار، قرار یا رویداد. */
public final class Note {
    public long id;
    public String body = "";
    public long created;
    public long updated;
    /** زمان موعد/هشدار؛ صفر یعنی زمانی ندارد. */
    public long alarmAt;
    /** این نوبتِ هشدار زنگ زده است؟ (برای تکرارشونده‌ها همیشه صفر می‌ماند) */
    public boolean alarmDone;
    /** ۰ یادداشت، ۱ کار، ۲ قرار، ۳ رویداد */
    public int kind;
    /** تیک «انجام شد» */
    public boolean done;
    public long doneAt;
    /** زنگ بخورد یا فقط موعد باشد */
    public boolean alarmOn;
    public int repType;
    public int repInterval = 1;
    public int repDays;

    public boolean isRepeating() {
        return repType != Repeat.NONE;
    }

    public boolean isTask() {
        return kind != TaskParser.NOTE;
    }
}
