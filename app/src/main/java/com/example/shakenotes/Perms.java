package com.example.shakenotes;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

/** بررسی دسترسی‌ها و باز کردن صفحه‌های تنظیمات سیستم. */
final class Perms {

    private Perms() { }

    static boolean hasAudio(Context c) {
        return c.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean hasNotif(Context c) {
        if (Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        return nm == null || nm.areNotificationsEnabled();
    }

    static boolean canExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return am != null && am.canScheduleExactAlarms();
    }

    static boolean ignoringBattery(Context c) {
        PowerManager pm = c.getSystemService(PowerManager.class);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    static boolean canFullScreen(Context c) {
        if (Build.VERSION.SDK_INT < 34) return true;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        return nm != null && nm.canUseFullScreenIntent();
    }

    static boolean canOverlay(Context c) {
        return Settings.canDrawOverlays(c);
    }

    static boolean isXiaomi() {
        String s = (Build.MANUFACTURER + " " + Build.BRAND).toLowerCase();
        return s.contains("xiaomi") || s.contains("redmi") || s.contains("poco");
    }

    /** فهرست کوتاه مواردی که هنوز درست تنظیم نشده‌اند. */
    static List<String> problems(Context c) {
        List<String> p = new ArrayList<>();
        if (!hasNotif(c)) p.add("اعلان‌ها");
        if (!canExact(c)) p.add("هشدار دقیق");
        if (!ignoringBattery(c)) p.add("بهینه‌سازی باتری");
        if (!canFullScreen(c)) p.add("اعلان تمام‌صفحه");
        if (Prefs.of(c).mode() == Prefs.MODE_IN_APP && !hasAudio(c)) p.add("میکروفون");
        return p;
    }

    // ───────── باز کردن تنظیمات ─────────

    private static void start(Context c, Intent primary, Intent fallback) {
        try {
            c.startActivity(primary);
        } catch (Exception e) {
            try {
                c.startActivity(fallback != null ? fallback : appDetails(c));
            } catch (Exception ignored) {
                Ui.toast(c, "این صفحه در گوشی شما پیدا نشد؛ از تنظیمات خود گوشی اقدام کنید.");
            }
        }
    }

    private static Uri pkgUri(Context c) {
        return Uri.parse("package:" + c.getPackageName());
    }

    static Intent appDetails(Context c) {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri(c));
    }

    static void openAppDetails(Context c) {
        start(c, appDetails(c), null);
    }

    static void openNotifSettings(Context c) {
        Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName());
        start(c, i, null);
    }

    static void openExactAlarm(Context c) {
        if (Build.VERSION.SDK_INT >= 31) {
            start(c, new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkgUri(c)), null);
        } else {
            openAppDetails(c);
        }
    }

    static void askIgnoreBattery(Context c) {
        start(c, new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri(c)),
                new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
    }

    static void openFullScreen(Context c) {
        if (Build.VERSION.SDK_INT >= 34) {
            start(c, new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkgUri(c)), null);
        } else {
            openAppDetails(c);
        }
    }

    static void openOverlay(Context c) {
        start(c, new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri(c)), null);
    }

    // ───────── مخصوص شیائومی (MIUI / HyperOS) ─────────

    static void xiaomiAutostart(Context c) {
        Intent i = new Intent();
        i.setComponent(new ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        start(c, i, null);
    }

    static void xiaomiPermissions(Context c) {
        Intent i = new Intent("miui.intent.action.APP_PERM_EDITOR");
        i.setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity");
        i.putExtra("extra_pkgname", c.getPackageName());
        Intent alt = new Intent("miui.intent.action.APP_PERM_EDITOR");
        alt.setPackage("com.miui.securitycenter");
        alt.putExtra("extra_pkgname", c.getPackageName());
        try {
            c.startActivity(i);
        } catch (Exception e) {
            start(c, alt, null);
        }
    }

    static void xiaomiBattery(Context c) {
        Intent i = new Intent();
        i.setComponent(new ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"));
        i.putExtra("package_name", c.getPackageName());
        i.putExtra("package_label", c.getString(R.string.app_name));
        start(c, i, null);
    }
}
