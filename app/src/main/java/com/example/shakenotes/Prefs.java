package com.example.shakenotes;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** تنظیمات برنامه. */
public final class Prefs {

    public static final int MODE_GOOGLE_DIALOG = 0;
    public static final int MODE_IN_APP = 1;
    /** مقدار ویژه‌ی «فردا ساعت ۸ صبح» برای زمان پیش‌فرض هشدار */
    public static final int DEFAULT_TOMORROW_8 = -1;

    private final SharedPreferences sp;

    private Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("shakenotes_prefs", Context.MODE_PRIVATE);
    }

    public static Prefs of(Context c) {
        return new Prefs(c);
    }

    public int getInt(String key, int def) {
        return sp.getInt(key, def);
    }

    public void putInt(String key, int v) {
        sp.edit().putInt(key, v).apply();
    }

    public boolean serviceEnabled() {
        return sp.getBoolean("service_enabled", false);
    }

    public void setServiceEnabled(boolean v) {
        sp.edit().putBoolean("service_enabled", v).apply();
    }

    public int sensitivity() {
        return Math.max(1, Math.min(5, sp.getInt("sensitivity", 3)));
    }

    public void setSensitivity(int v) {
        sp.edit().putInt("sensitivity", v).apply();
    }

    public boolean screenOffListening() {
        return sp.getBoolean("screen_off", true);
    }

    public void setScreenOffListening(boolean v) {
        sp.edit().putBoolean("screen_off", v).apply();
    }

    public boolean vibrate() {
        return sp.getBoolean("vibrate", true);
    }

    public void setVibrate(boolean v) {
        sp.edit().putBoolean("vibrate", v).apply();
    }

    public boolean startOnBoot() {
        return sp.getBoolean("boot", true);
    }

    public void setStartOnBoot(boolean v) {
        sp.edit().putBoolean("boot", v).apply();
    }

    public int mode() {
        return sp.getInt("mode", MODE_GOOGLE_DIALOG);
    }

    public void setMode(int v) {
        sp.edit().putInt("mode", v).apply();
    }

    public String lang() {
        return sp.getString("lang", "fa-IR");
    }

    public void setLang(String v) {
        sp.edit().putString("lang", v).apply();
    }

    public String alertWordsRaw() {
        return sp.getString("alert_words", TimeParser.DEFAULT_ALERT_WORDS.replace(",", "، "));
    }

    public void setAlertWordsRaw(String v) {
        sp.edit().putString("alert_words", v).apply();
    }

    public List<String> alertWords() {
        List<String> out = new ArrayList<>();
        for (String w : alertWordsRaw().split("[,\u060C\n;]")) {
            String t = w.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    public int defaultAlarmMinutes() {
        return sp.getInt("default_alarm_min", 60);
    }

    public void setDefaultAlarmMinutes(int v) {
        sp.edit().putInt("default_alarm_min", v).apply();
    }

    public int snoozeMinutes() {
        return sp.getInt("snooze_min", 10);
    }

    public void setSnoozeMinutes(int v) {
        sp.edit().putInt("snooze_min", v).apply();
    }

    public boolean alsoClockApp() {
        return sp.getBoolean("also_clock", false);
    }

    public void setAlsoClockApp(boolean v) {
        sp.edit().putBoolean("also_clock", v).apply();
    }

    public boolean setupHintShown() {
        return sp.getBoolean("setup_hint", false);
    }

    public void setSetupHintShown() {
        sp.edit().putBoolean("setup_hint", true).apply();
    }

    public long lastDictateStart() {
        return sp.getLong("last_dictate", 0L);
    }

    public void markDictateStart() {
        sp.edit().putLong("last_dictate", System.currentTimeMillis()).apply();
    }
}
