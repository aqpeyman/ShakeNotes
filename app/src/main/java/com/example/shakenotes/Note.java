package com.example.shakenotes;

/** یک یادداشت. */
public final class Note {
    public long id;
    public String body = "";
    public long created;
    public long updated;
    /** زمان هشدار؛ صفر یعنی هشداری ندارد. */
    public long alarmAt;
    /** هشدار زنگ زده است؟ */
    public boolean alarmDone;
}
