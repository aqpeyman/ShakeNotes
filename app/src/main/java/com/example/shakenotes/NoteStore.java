package com.example.shakenotes;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * دیتابیس SQLite داخل برنامه.
 * جدول notes: همه‌ی یادداشت‌ها، کارها، قرارها و رویدادها.
 * جدول alarm_log: همه‌ی زمان‌های هشدار (در انتظار، زنگ‌خورده، از دست رفته، لغوشده، انجام‌شده).
 */
public final class NoteStore extends SQLiteOpenHelper {

    // وضعیت ردیف‌های alarm_log
    public static final int LOG_PENDING = 0;
    public static final int LOG_FIRED = 1;
    public static final int LOG_MISSED = 2;
    public static final int LOG_CANCELLED = 3;
    public static final int LOG_COMPLETED = 5;

    // فیلتر وضعیت فهرست اصلی
    public static final int ST_ALL = 0;
    public static final int ST_OPEN = 1;
    public static final int ST_DONE = 2;
    public static final int ST_WITH_ALARM = 3;
    public static final int ST_NO_TIME = 4;
    public static final int ST_REPEATING = 5;
    public static final int ST_TODAY = 6;
    public static final int ST_OVERDUE = 7;

    // ترتیب فهرست اصلی
    public static final int SORT_NEWEST = 0;
    public static final int SORT_OLDEST = 1;
    public static final int SORT_DUE_ASC = 2;
    public static final int SORT_DUE_DESC = 3;
    public static final int SORT_ALPHA = 4;
    public static final int SORT_KIND = 5;
    public static final int SORT_EDITED = 6;

    public static final class LogRow {
        public long id;
        public long noteId;
        public String title;
        public int kind;
        public long at;
        public int state;
        public long firedAt;
    }

    private static NoteStore instance;

    public static synchronized NoteStore get(Context c) {
        if (instance == null) instance = new NoteStore(c.getApplicationContext());
        return instance;
    }

    private NoteStore(Context c) {
        super(c, "notes.db", null, 2);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE notes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "body TEXT NOT NULL,"
                + "created INTEGER NOT NULL,"
                + "updated INTEGER NOT NULL,"
                + "alarm_at INTEGER NOT NULL DEFAULT 0,"
                + "alarm_done INTEGER NOT NULL DEFAULT 0,"
                + "kind INTEGER NOT NULL DEFAULT 0,"
                + "done INTEGER NOT NULL DEFAULT 0,"
                + "done_at INTEGER NOT NULL DEFAULT 0,"
                + "alarm_on INTEGER NOT NULL DEFAULT 0,"
                + "rep_type INTEGER NOT NULL DEFAULT 0,"
                + "rep_interval INTEGER NOT NULL DEFAULT 1,"
                + "rep_days INTEGER NOT NULL DEFAULT 0)");
        createLog(db);
    }

    private static void createLog(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE alarm_log ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "note_id INTEGER NOT NULL,"
                + "title TEXT NOT NULL,"
                + "kind INTEGER NOT NULL DEFAULT 0,"
                + "at INTEGER NOT NULL,"
                + "state INTEGER NOT NULL DEFAULT 0,"
                + "fired_at INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_log_note ON alarm_log(note_id)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE notes ADD COLUMN kind INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE notes ADD COLUMN done INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE notes ADD COLUMN done_at INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE notes ADD COLUMN alarm_on INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE notes ADD COLUMN rep_type INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE notes ADD COLUMN rep_interval INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE notes ADD COLUMN rep_days INTEGER NOT NULL DEFAULT 0");
            db.execSQL("UPDATE notes SET alarm_on = 1 WHERE alarm_at > 0");
            createLog(db);
            db.execSQL("INSERT INTO alarm_log (note_id, title, kind, at, state, fired_at) "
                    + "SELECT id, substr(body, 1, 80), 0, alarm_at, CASE WHEN alarm_done = 1 THEN 1 ELSE 0 END, 0 "
                    + "FROM notes WHERE alarm_at > 0");
        }
    }

    // ───────────────────────── یادداشت‌ها ─────────────────────────

    private static final String COLS = "id, body, created, updated, alarm_at, alarm_done, kind, done, done_at, "
            + "alarm_on, rep_type, rep_interval, rep_days";

    private static Note read(Cursor c) {
        Note n = new Note();
        n.id = c.getLong(0);
        n.body = c.getString(1);
        n.created = c.getLong(2);
        n.updated = c.getLong(3);
        n.alarmAt = c.getLong(4);
        n.alarmDone = c.getInt(5) != 0;
        n.kind = c.getInt(6);
        n.done = c.getInt(7) != 0;
        n.doneAt = c.getLong(8);
        n.alarmOn = c.getInt(9) != 0;
        n.repType = c.getInt(10);
        n.repInterval = Math.max(1, c.getInt(11));
        n.repDays = c.getInt(12);
        return n;
    }

    public synchronized long insert(Note n) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("body", n.body);
        v.put("created", now);
        v.put("updated", now);
        v.put("alarm_at", n.alarmAt);
        v.put("alarm_done", 0);
        v.put("kind", n.kind);
        v.put("done", 0);
        v.put("done_at", 0);
        v.put("alarm_on", n.alarmOn ? 1 : 0);
        v.put("rep_type", n.repType);
        v.put("rep_interval", Math.max(1, n.repInterval));
        v.put("rep_days", n.repDays);
        return getWritableDatabase().insert("notes", null, v);
    }

    /** ساخت سریع: یادداشت ساده با هشدار اختیاری. */
    public synchronized long insert(String body, long alarmAt) {
        Note n = new Note();
        n.body = body;
        n.alarmAt = alarmAt;
        n.alarmOn = alarmAt > 0;
        return insert(n);
    }

    public synchronized Note get(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM notes WHERE id=?", new String[]{String.valueOf(id)});
        try {
            return c.moveToFirst() ? read(c) : null;
        } finally {
            c.close();
        }
    }

    private static long startOfToday() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /**
     * فهرست اصلی با جستجو، فیلتر و ترتیب.
     *
     * @param kind  -1 همه، یا ۰..۳
     * @param status یکی از ST_*
     * @param sort  یکی از SORT_*
     */
    public synchronized List<Note> query(String q, int kind, int status, int sort) {
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (q != null && !q.trim().isEmpty()) {
            where.append(" AND body LIKE ?");
            args.add("%" + q.trim() + "%");
        }
        if (kind >= 0) {
            where.append(" AND kind = ").append(kind);
        }
        long now = System.currentTimeMillis();
        long day0 = startOfToday();
        long day1 = day0 + 24L * 3600L * 1000L;
        switch (status) {
            case ST_OPEN:
                where.append(" AND done = 0");
                break;
            case ST_DONE:
                where.append(" AND done = 1");
                break;
            case ST_WITH_ALARM:
                where.append(" AND alarm_on = 1 AND alarm_at > 0");
                break;
            case ST_NO_TIME:
                where.append(" AND alarm_at = 0");
                break;
            case ST_REPEATING:
                where.append(" AND rep_type > 0");
                break;
            case ST_TODAY:
                where.append(" AND alarm_at >= ").append(day0).append(" AND alarm_at < ").append(day1);
                break;
            case ST_OVERDUE:
                where.append(" AND done = 0 AND kind > 0 AND alarm_at > 0 AND alarm_at < ").append(now);
                break;
            default:
                break;
        }
        String order;
        switch (sort) {
            case SORT_OLDEST:
                order = "created ASC";
                break;
            case SORT_DUE_ASC:
                order = "CASE WHEN alarm_at = 0 THEN 1 ELSE 0 END, alarm_at ASC, created DESC";
                break;
            case SORT_DUE_DESC:
                order = "CASE WHEN alarm_at = 0 THEN 1 ELSE 0 END, alarm_at DESC, created DESC";
                break;
            case SORT_ALPHA:
                order = "body COLLATE NOCASE ASC";
                break;
            case SORT_KIND:
                order = "kind ASC, created DESC";
                break;
            case SORT_EDITED:
                order = "updated DESC";
                break;
            default:
                order = "created DESC";
                break;
        }
        // کارهای انجام‌شده همیشه پایین فهرست می‌روند (مگر در فیلتر «انجام‌شده»)
        String prefix = status == ST_DONE ? "" : "done ASC, ";
        List<Note> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM notes WHERE " + where
                + " ORDER BY " + prefix + order, args.toArray(new String[0]));
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public synchronized List<Note> all() {
        return query(null, -1, ST_ALL, SORT_OLDEST);
    }

    /** هشدارهای فعالی که باید در AlarmManager باشند. */
    public synchronized List<Note> alarmsPending() {
        List<Note> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS
                + " FROM notes WHERE alarm_on = 1 AND alarm_at > 0 AND alarm_done = 0 AND done = 0", null);
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    private void upd(long id, ContentValues v) {
        getWritableDatabase().update("notes", v, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void updateBody(long id, String body) {
        ContentValues v = new ContentValues();
        v.put("body", body);
        v.put("updated", System.currentTimeMillis());
        upd(id, v);
    }

    public synchronized void setKind(long id, int kind) {
        ContentValues v = new ContentValues();
        v.put("kind", kind);
        v.put("updated", System.currentTimeMillis());
        upd(id, v);
    }

    public synchronized void setDone(long id, boolean done, long at) {
        ContentValues v = new ContentValues();
        v.put("done", done ? 1 : 0);
        v.put("done_at", done ? at : 0);
        v.put("updated", System.currentTimeMillis());
        upd(id, v);
    }

    /** زمان موعد/هشدار را عوض می‌کند و «زنگ‌خورده» را پاک می‌کند. */
    public synchronized void setTime(long id, long at) {
        ContentValues v = new ContentValues();
        v.put("alarm_at", at);
        v.put("alarm_done", 0);
        v.put("updated", System.currentTimeMillis());
        upd(id, v);
    }

    /** زمان + روشن کردن زنگ (برای «چند دقیقه بعد» و انتخاب‌های سریع). */
    public synchronized void setAlarm(long id, long at) {
        ContentValues v = new ContentValues();
        v.put("alarm_at", at);
        v.put("alarm_done", 0);
        v.put("alarm_on", 1);
        v.put("updated", System.currentTimeMillis());
        upd(id, v);
    }

    public synchronized void setAlarmOn(long id, boolean on) {
        ContentValues v = new ContentValues();
        v.put("alarm_on", on ? 1 : 0);
        v.put("alarm_done", 0);
        upd(id, v);
    }

    public synchronized void setRepeat(long id, int type, int interval, int days) {
        ContentValues v = new ContentValues();
        v.put("rep_type", type);
        v.put("rep_interval", Math.max(1, interval));
        v.put("rep_days", days);
        v.put("updated", System.currentTimeMillis());
        upd(id, v);
    }

    public synchronized void clearTime(long id) {
        ContentValues v = new ContentValues();
        v.put("alarm_at", 0);
        v.put("alarm_done", 0);
        v.put("alarm_on", 0);
        v.put("rep_type", 0);
        v.put("rep_interval", 1);
        v.put("rep_days", 0);
        v.put("updated", System.currentTimeMillis());
        upd(id, v);
    }

    public synchronized void markAlarmDone(long id) {
        ContentValues v = new ContentValues();
        v.put("alarm_done", 1);
        upd(id, v);
    }

    public synchronized void delete(long id) {
        logCancelPending(id);
        getWritableDatabase().delete("notes", "id=?", new String[]{String.valueOf(id)});
    }

    // ───────────────────────── تاریخچه‌ی هشدارها ─────────────────────────

    private String titleOf(long noteId, int[] kindOut) {
        Note n = get(noteId);
        if (n == null) {
            kindOut[0] = 0;
            return "(حذف‌شده)";
        }
        kindOut[0] = n.kind;
        return Fa.snippet(n.body, 80);
    }

    /** یک زمان هشدارِ در انتظار ثبت می‌کند؛ اگر همان زمان از قبل ثبت باشد تکرار نمی‌شود. */
    public synchronized void logPending(long noteId, long at) {
        SQLiteDatabase db = getWritableDatabase();
        boolean same = false;
        Cursor c = db.rawQuery("SELECT id, at FROM alarm_log WHERE note_id=? AND state=0", new String[]{String.valueOf(noteId)});
        List<Long> stale = new ArrayList<>();
        try {
            while (c.moveToNext()) {
                if (c.getLong(1) == at && !same) same = true;
                else stale.add(c.getLong(0));
            }
        } finally {
            c.close();
        }
        for (Long id : stale) {
            db.execSQL("UPDATE alarm_log SET state=3 WHERE id=?", new Object[]{id});
        }
        if (same) return;
        int[] k = new int[1];
        ContentValues v = new ContentValues();
        v.put("note_id", noteId);
        v.put("title", titleOf(noteId, k));
        v.put("kind", k[0]);
        v.put("at", at);
        v.put("state", LOG_PENDING);
        db.insert("alarm_log", null, v);
    }

    public synchronized void logCancelPending(long noteId) {
        getWritableDatabase().execSQL("UPDATE alarm_log SET state=3 WHERE note_id=? AND state=0", new Object[]{noteId});
    }

    /** نوبتِ در انتظار را «زنگ زد» می‌کند؛ اگر نبود (مثلاً بعد از «چند دقیقه بعد») ردیف تازه می‌سازد. */
    public synchronized void logFired(long noteId) {
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        Cursor c = db.rawQuery("SELECT id FROM alarm_log WHERE note_id=? AND state=0 AND at<=? ORDER BY at ASC LIMIT 1",
                new String[]{String.valueOf(noteId), String.valueOf(now + 60_000L)});
        long id = -1;
        try {
            if (c.moveToFirst()) id = c.getLong(0);
        } finally {
            c.close();
        }
        if (id >= 0) {
            db.execSQL("UPDATE alarm_log SET state=1, fired_at=? WHERE id=?", new Object[]{now, id});
        } else {
            int[] k = new int[1];
            ContentValues v = new ContentValues();
            v.put("note_id", noteId);
            v.put("title", titleOf(noteId, k));
            v.put("kind", k[0]);
            v.put("at", now);
            v.put("state", LOG_FIRED);
            v.put("fired_at", now);
            db.insert("alarm_log", null, v);
        }
    }

    public synchronized void logMissed(long noteId, long at) {
        SQLiteDatabase db = getWritableDatabase();
        int n = db.compileStatement("SELECT COUNT(*) FROM alarm_log WHERE note_id=" + noteId + " AND state=0 AND at=" + at)
                .simpleQueryForLong() > 0 ? 1 : 0;
        if (n > 0) {
            db.execSQL("UPDATE alarm_log SET state=2 WHERE note_id=? AND state=0 AND at=?", new Object[]{noteId, at});
        } else {
            int[] k = new int[1];
            ContentValues v = new ContentValues();
            v.put("note_id", noteId);
            v.put("title", titleOf(noteId, k));
            v.put("kind", k[0]);
            v.put("at", at);
            v.put("state", LOG_MISSED);
            db.insert("alarm_log", null, v);
        }
    }

    /** نوبت انجام شد (تیک خورد) پیش از آن‌که زنگ بخورد. */
    public synchronized void logComplete(long noteId, long at) {
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        long hit = db.compileStatement("SELECT COUNT(*) FROM alarm_log WHERE note_id=" + noteId + " AND state=0")
                .simpleQueryForLong();
        if (hit > 0) {
            db.execSQL("UPDATE alarm_log SET state=5, fired_at=? WHERE note_id=? AND state=0", new Object[]{now, noteId});
        } else if (at > 0) {
            int[] k = new int[1];
            ContentValues v = new ContentValues();
            v.put("note_id", noteId);
            v.put("title", titleOf(noteId, k));
            v.put("kind", k[0]);
            v.put("at", at);
            v.put("state", LOG_COMPLETED);
            v.put("fired_at", now);
            db.insert("alarm_log", null, v);
        }
    }

    /**
     * @param state -1 همه، یا یکی از LOG_*
     * @param kind  -1 همه، یا ۰..۳
     * @param ascending زمان از قدیم به جدید؟
     */
    public synchronized List<LogRow> queryLog(String q, int state, int kind, boolean ascending) {
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (q != null && !q.trim().isEmpty()) {
            where.append(" AND title LIKE ?");
            args.add("%" + q.trim() + "%");
        }
        if (state >= 0) where.append(" AND state = ").append(state);
        if (kind >= 0) where.append(" AND kind = ").append(kind);
        List<LogRow> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery("SELECT id, note_id, title, kind, at, state, fired_at FROM alarm_log WHERE "
                + where + " ORDER BY at " + (ascending ? "ASC" : "DESC") + ", id DESC", args.toArray(new String[0]));
        try {
            while (c.moveToNext()) {
                LogRow r = new LogRow();
                r.id = c.getLong(0);
                r.noteId = c.getLong(1);
                r.title = c.getString(2);
                r.kind = c.getInt(3);
                r.at = c.getLong(4);
                r.state = c.getInt(5);
                r.firedAt = c.getLong(6);
                out.add(r);
            }
        } finally {
            c.close();
        }
        return out;
    }
}
