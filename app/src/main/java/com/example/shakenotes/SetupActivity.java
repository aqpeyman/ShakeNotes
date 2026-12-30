package com.example.shakenotes;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** راهنمای تنظیمات: دسترسی‌های اندروید و موارد مخصوص شیائومی (MIUI/HyperOS). */
public final class SetupActivity extends Activity {

    private static final int RC_PERM = 9;

    private LinearLayout list;
    private SharedPreferences ticks;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ticks = getSharedPreferences("setup_ticks", Context.MODE_PRIVATE);
        LinearLayout root = Ui.vbox(this);
        Ui.rtl(root);
        root.setBackgroundColor(getColor(R.color.bg));
        root.addView(Ui.header(this, "راهنمای تنظیمات", v -> finish()));
        ScrollView sv = new ScrollView(this);
        list = Ui.vbox(this);
        list.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 32));
        sv.addView(list, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void section(String title, String sub) {
        list.addView(Ui.text(this, title, 15, R.color.accent, true), Ui.wrap(this, 6, 18, 0, 2));
        if (sub != null) {
            list.addView(Ui.text(this, sub, 12.5f, R.color.text2, false), Ui.match(this, 6, 0, 6, 6));
        }
    }

    /** status: 1 = انجام شده، 0 = لازم، 2 = دستی (تأیید با کاربر) */
    private void item(String title, String desc, int status, String key, String btn, Runnable action) {
        LinearLayout card = Ui.card(this);
        LinearLayout top = Ui.hbox(this);
        String mark = status == 1 ? "✓ " : status == 0 ? "! " : "";
        int color = status == 1 ? R.color.success : status == 0 ? R.color.warn : R.color.text;
        top.addView(Ui.text(this, mark + title, 15.5f, color, true), Ui.weight(this, 0, 0, 0, 0));
        card.addView(top);
        card.addView(Ui.text(this, desc, 13, R.color.text2, false), Ui.match(this, 0, 4, 0, 0));
        LinearLayout row = Ui.hbox(this);
        if (btn != null && action != null) {
            TextView b = Ui.button(this, btn, status == 0 ? Ui.FILLED : Ui.SOFT);
            b.setOnClickListener(v -> action.run());
            row.addView(b, Ui.wrap(this, 0, 0, 8, 0));
        }
        if (status == 2 && key != null) {
            final boolean done = ticks.getBoolean(key, false);
            TextView t = Ui.button(this, done ? "✓ انجام شد" : "انجام دادم", done ? Ui.SOFT : Ui.TEXT);
            t.setOnClickListener(v -> {
                ticks.edit().putBoolean(key, !done).apply();
                render();
            });
            row.addView(t, Ui.wrap(this, 0, 0, 0, 0));
        }
        if (row.getChildCount() > 0) card.addView(row, Ui.match(this, 0, 10, 0, 0));
        list.addView(card, Ui.match(this, 0, 6, 0, 0));
    }

    private void render() {
        list.removeAllViews();
        list.addView(Ui.text(this,
                "برای این‌که تکان دادن و هشدار روی همه‌ی گوشی‌ها (به‌ویژه شیائومی) مطمئن کار کند، موارد زیر را یک بار تنظیم کنید.",
                13.5f, R.color.text, false), Ui.match(this, 4, 4, 4, 0));

        section("دسترسی‌های اندروید", null);
        boolean needNotifAsk = Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
        item("اعلان‌ها", "برای نمایش «تکان فعال است» و زنگ هشدار.", Perms.hasNotif(this) ? 1 : 0, null, "اجازه دادن", () -> {
            if (needNotifAsk) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, RC_PERM);
            } else {
                Perms.openNotifSettings(this);
            }
        });
        item("میکروفون", "فقط برای حالت «تشخیص گفتار داخل برنامه» و ضبط روی قفل صفحه لازم است.",
                Perms.hasAudio(this) ? 1 : 2, "mic", "اجازه دادن", () -> {
                    if (!Perms.hasAudio(this)) requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, RC_PERM);
                });
        item("هشدار دقیق", "تا هشدار دقیقاً سر ساعت زنگ بخورد.", Perms.canExact(this) ? 1 : 0, null, "باز کردن", () -> Perms.openExactAlarm(this));
        item("بدون محدودیت باتری", "تا سرویس تکان و زنگ هشدار توسط سیستم بسته نشوند.", Perms.ignoringBattery(this) ? 1 : 0, null, "اجازه دادن",
                () -> Perms.askIgnoreBattery(this));
        if (Build.VERSION.SDK_INT >= 34) {
            item("اعلان تمام‌صفحه", "تا هشدار روی صفحه‌ی قفل به‌صورت تمام‌صفحه نمایش داده شود.", Perms.canFullScreen(this) ? 1 : 0, null, "باز کردن",
                    () -> Perms.openFullScreen(this));
        }
        item("نمایش روی برنامه‌های دیگر (اختیاری)", "کمک می‌کند صفحه‌ی ضبط هنگام تکان از پس‌زمینه باز شود.",
                Perms.canOverlay(this) ? 1 : 2, "overlay", "باز کردن", () -> Perms.openOverlay(this));

        section(Perms.isXiaomi() ? "مخصوص گوشی شما (شیائومی / ردمی)" : "اگر گوشی شیائومی، ردمی یا پوکو دارید",
                "MIUI و HyperOS برنامه‌های پس‌زمینه را سخت‌گیرانه می‌بندند. بدون این تنظیمات تکان یا هشدار ممکن است کار نکند. اگر دکمه صفحه را باز نکرد، همین مسیر را دستی در تنظیمات گوشی بروید.");
        item("شروع خودکار (Autostart)", "برنامه را در فهرست باز کنید و کلیدش را روشن کنید.", 2, "autostart", "باز کردن", () -> Perms.xiaomiAutostart(this));
        item("نمایش پنجره‌های بازشو در پس‌زمینه",
                "در صفحه‌ی دسترسی‌های برنامه: «Display pop-up windows while running in the background» (نمایش پنجره‌های بازشو هنگام اجرا در پس‌زمینه) را «مجاز» کنید. بدون آن، تکان دادن صفحه‌ی ضبط را باز نمی‌کند (فقط اعلان می‌آید).",
                2, "popup", "باز کردن", () -> Perms.xiaomiPermissions(this));
        item("نمایش روی صفحه‌ی قفل", "در همان صفحه‌ی دسترسی‌ها: «Show on Lock screen» (نمایش در صفحه‌ی قفل) را مجاز کنید.",
                2, "lockscreen", "باز کردن", () -> Perms.xiaomiPermissions(this));
        item("صرفه‌جویی باتری: بدون محدودیت", "گزینه‌ی «No restrictions» (بدون محدودیت) را انتخاب کنید.", 2, "battery", "باز کردن", () -> Perms.xiaomiBattery(this));
        item("قفل کردن برنامه در برنامه‌های اخیر",
                "صفحه‌ی برنامه‌های اخیر را باز کنید، روی کارت این برنامه نگه دارید (یا منوی ⋮ را بزنید) و «قفل» را انتخاب کنید تا با «پاک کردن همه» بسته نشود.",
                2, "lockrecents", null, null);

        section("آزمایش", null);
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "۱) هشدار آزمایشی را بزنید، صفحه را قفل کنید و ۱۰ ثانیه صبر کنید.\n"
                + "۲) کلید تکان را در صفحه‌ی اصلی روشن کنید، صفحه را خاموش کنید و گوشی را چند بار تند تکان دهید.", 13.5f, R.color.text, false));
        LinearLayout row = Ui.hbox(this);
        TextView t1 = Ui.button(this, "هشدار آزمایشی", Ui.SOFT);
        t1.setOnClickListener(v -> {
            long at = System.currentTimeMillis() + 10_000L;
            long id = NoteStore.get(this).insert("هشدار آزمایشی — می‌توانید این یادداشت را حذف کنید", at);
            AlarmScheduler.schedule(this, id, at);
            Ui.toast(this, "هشدار تا ۱۰ ثانیه دیگر");
        });
        TextView t2 = Ui.button(this, "آزمایش ضبط صدا", Ui.SOFT);
        t2.setOnClickListener(v -> startActivity(Notifs.dictateIntent(this, "setup")));
        row.addView(t1, Ui.weight(this, 0, 0, 6, 0));
        row.addView(t2, Ui.weight(this, 0, 0, 0, 0));
        card.addView(row, Ui.match(this, 0, 12, 0, 0));
        list.addView(card, Ui.match(this, 0, 6, 0, 0));
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req == RC_PERM && res.length > 0 && res[0] != PackageManager.PERMISSION_GRANTED
                && perms.length > 0 && !shouldShowRequestPermissionRationale(perms[0])) {
            // کاربر «دیگر نپرس» زده؛ باید از تنظیمات برنامه روشن شود.
            Perms.openAppDetails(this);
        }
        render();
    }
}
