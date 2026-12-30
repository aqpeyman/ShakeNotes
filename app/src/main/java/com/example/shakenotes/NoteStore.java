package com.example.shakenotes;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** ذخیره‌ی یادداشت‌ها در پایگاه‌داده‌ی SQLite داخل خود برنامه. */
public final class NoteStore extends SQLiteOpenHelper {

    private static NoteStore instance;

    public static synchronized NoteStore get(Context c) {
        if (instance == null) instance = new NoteStore(c.getApplicationContext());
        return instance;
    }

    private NoteStore(Context c) {
        super(c, "notes.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE notes ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "body TEXT NOT NULL,"
                + "created INTEGER NOT NULL,"
                + "updated INTEGER NOT NULL,"
                + "alarm_at INTEGER NOT NULL DEFAULT 0,"
                + "alarm_done INTEGER NOT NULL DEFAULT 0)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // نسخه‌ی اول؛ فعلاً چیزی لازم نیست.
    }

    private static Note read(Cursor c) {
        Note n = new Note();
        n.id = c.getLong(0);
        n.body = c.getString(1);
        n.created = c.getLong(2);
        n.updated = c.getLong(3);
        n.alarmAt = c.getLong(4);
        n.alarmDone = c.getInt(5) != 0;
        return n;
    }

    private static final String COLS = "id, body, created, updated, alarm_at, alarm_done";

    public synchronized long insert(String body, long alarmAt) {
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("body", body);
        v.put("created", now);
        v.put("updated", now);
        v.put("alarm_at", alarmAt);
        v.put("alarm_done", 0);
        return getWritableDatabase().insert("notes", null, v);
    }

    public synchronized Note get(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM notes WHERE id=?", new String[]{String.valueOf(id)});
        try {
            return c.moveToFirst() ? read(c) : null;
        } finally {
            c.close();
        }
    }

    public synchronized List<Note> list(String query) {
        List<Note> out = new ArrayList<>();
        Cursor c;
        if (query == null || query.trim().isEmpty()) {
            c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM notes ORDER BY created DESC", null);
        } else {
            c = getReadableDatabase().rawQuery("SELECT " + COLS + " FROM notes WHERE body LIKE ? ORDER BY created DESC",
                    new String[]{"%" + query.trim() + "%"});
        }
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public synchronized List<Note> alarmsPending() {
        List<Note> out = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT " + COLS + " FROM notes WHERE alarm_at > 0 AND alarm_done = 0", null);
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public synchronized void updateBody(long id, String body) {
        ContentValues v = new ContentValues();
        v.put("body", body);
        v.put("updated", System.currentTimeMillis());
        getWritableDatabase().update("notes", v, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void setAlarm(long id, long at) {
        ContentValues v = new ContentValues();
        v.put("alarm_at", at);
        v.put("alarm_done", 0);
        getWritableDatabase().update("notes", v, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void clearAlarm(long id) {
        ContentValues v = new ContentValues();
        v.put("alarm_at", 0);
        v.put("alarm_done", 0);
        getWritableDatabase().update("notes", v, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void markAlarmDone(long id) {
        ContentValues v = new ContentValues();
        v.put("alarm_done", 1);
        getWritableDatabase().update("notes", v, "id=?", new String[]{String.valueOf(id)});
    }

    public synchronized void delete(long id) {
        getWritableDatabase().delete("notes", "id=?", new String[]{String.valueOf(id)});
    }
}
