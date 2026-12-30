package com.example.shakenotes;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/** تنظیمات برنامه. */
public final class SettingsActivity extends Activity {

    private static final String[] LEVEL_NAMES = {"خیلی سخت‌گیر", "سخت‌گیر", "متوسط", "حساس", "خیلی حساس"};

    private static final String[] MODE_NAMES = {"پنجره‌ی تشخیص گفتار گوگل (ساده، یک جمله)",
            "تشخیص گفتار داخل برنامه (پیوسته، چند جمله)"};
    private static final String[] LANG_NAMES = {"فارسی", "English", "العربية"};
    private static final String[] LANG_CODES = {"fa-IR", "en-US", "ar-SA"};
    private static final String[] DEF_NAMES = {"۱۰ دقیقه بعد", "۳۰ دقیقه بعد", "۱ ساعت بعد", "۲ ساعت بعد", "۶ ساعت بعد", "فردا ساعت ۸ صبح"};
    private static final int[] DEF_VALUES = {10, 30, 60, 120, 360, Prefs.DEFAULT_TOMORROW_8};
    private static final String[] SNOOZE_NAMES = {"۵ دقیقه", "۱۰ دقیقه", "۱۵ دقیقه", "۳۰ دقیقه"};
    private static final int[] SNOOZE_VALUES = {5, 10, 15, 30};

    private Prefs prefs;
    private SensorManager sm;
    private Sensor acc;
    private ShakeDetector testDetector;
    private boolean testRegistered;
    private ProgressBar meter;
    private TextView tvTest;
    private TextView tvLevel;
    private int testCount;

    private TextView valMode;
    private TextView valLang;
    private TextView valDefault;
    private TextView valSnooze;
    private TextView valWords;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = Prefs.of(this);
        sm = getSystemService(SensorManager.class);
        acc = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        buildUi();
    }

    private LinearLayout section(LinearLayout col, String title) {
        TextView t = Ui.text(this, title, 13.5f, R.color.accent, true);
        col.addView(t, Ui.wrap(this, 6, 16, 0, 6));
        LinearLayout card = Ui.card(this);
        col.addView(card, Ui.match(this, 0, 0, 0, 0));
        return card;
    }

    /** ردیفی که با لمس، گزینه‌ها را نشان می‌دهد؛ TextView مقدار فعلی برگردانده می‌شود. */
    private TextView choiceRow(LinearLayout card, String title, View.OnClickListener l) {
        LinearLayout row = Ui.vbox(this);
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        row.addView(Ui.text(this, title, 15.5f, R.color.text, true));
        TextView val = Ui.text(this, "", 13, R.color.accent, false);
        row.addView(val, Ui.wrap(this, 0, 2, 0, 0));
        row.setOnClickListener(l);
        row.setBackground(Ui.ripple(new android.graphics.drawable.ColorDrawable(0)));
        card.addView(row, Ui.match(this, 0, 0, 0, 0));
        return val;
    }

    private void buildUi() {
        LinearLayout root = Ui.vbox(this);
        Ui.rtl(root);
        root.setBackgroundColor(getColor(R.color.bg));
        root.addView(Ui.header(this, "تنظیمات", v -> finish()));

        ScrollView sv = new ScrollView(this);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 32));

        // ───── حساسیت و آزمایش تکان ─────
        LinearLayout c1 = section(col, "حساسیت تکان");
        tvLevel = Ui.text(this, "", 15.5f, R.color.text, true);
        c1.addView(tvLevel);
        SeekBar sb = new SeekBar(this);
        sb.setMax(4);
        sb.setProgress(prefs.sensitivity() - 1);
        c1.addView(sb, Ui.match(this, 0, 6, 0, 0));
        c1.addView(Ui.text(this, "اگر ضبط ناخواسته شروع می‌شود حساسیت را کمتر کنید؛ اگر تکان تشخیص داده نمی‌شود بیشتر.", 12.5f, R.color.text2, false),
                Ui.match(this, 0, 4, 0, 0));
        c1.addView(Ui.divider(this));
        c1.addView(Ui.text(this, "آزمایش: گوشی را تکان دهید", 14.5f, R.color.text, true));
        meter = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        meter.setMax(40);
        meter.setProgressTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.accent)));
        c1.addView(meter, Ui.match(this, 0, 8, 0, 0));
        tvTest = Ui.text(this, "منتظر تکان…", 13.5f, R.color.text2, false);
        c1.addView(tvTest, Ui.match(this, 0, 4, 0, 0));
        updateLevelText();

        testDetector = new ShakeDetector(() -> {
            testCount++;
            tvTest.setText("✓ تکان تشخیص داده شد (" + Fa.digits(testCount) + ")");
            tvTest.setTextColor(getColor(R.color.success));
        });
        testDetector.setSensitivity(prefs.sensitivity());
        testDetector.setLevelListener((level, peak) -> meter.setProgress(Math.min(40, Math.round(level))));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                prefs.setSensitivity(p + 1);
                testDetector.setSensitivity(p + 1);
                updateLevelText();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) { }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                ShakeService.refresh(SettingsActivity.this);
            }
        });

        // ───── رفتار ─────
        LinearLayout c2 = section(col, "رفتار");
        c2.addView(Ui.switchRow(this, "گوش دادن با صفحه‌ی خاموش",
                "تکان وقتی صفحه خاموش است هم کار کند (کمی باتری بیشتر مصرف می‌شود)", prefs.screenOffListening(), (v, on) -> {
                    prefs.setScreenOffListening(on);
                    ShakeService.refresh(this);
                }));
        c2.addView(Ui.divider(this));
        c2.addView(Ui.switchRow(this, "لرزش هنگام تشخیص تکان", "یک لرزش کوتاه یعنی تکان شناخته شد", prefs.vibrate(),
                (v, on) -> prefs.setVibrate(on)));
        c2.addView(Ui.divider(this));
        c2.addView(Ui.switchRow(this, "شروع خودکار بعد از روشن شدن گوشی", null, prefs.startOnBoot(),
                (v, on) -> prefs.setStartOnBoot(on)));
        c2.addView(Ui.divider(this));
        c2.addView(Ui.switchRow(this, "هشدار را در برنامه‌ی «ساعت» گوشی هم بگذار",
                "فقط برای هشدارهای کمتر از ۲۴ ساعت دیگر؛ ممکن است برنامه‌ی ساعت یک لحظه باز شود", prefs.alsoClockApp(),
                (v, on) -> prefs.setAlsoClockApp(on)));

        // ───── گفتار ─────
        LinearLayout c3 = section(col, "تشخیص گفتار");
        valMode = choiceRow(c3, "روش تشخیص گفتار", v -> pickMode());
        c3.addView(Ui.divider(this));
        valLang = choiceRow(c3, "زبان گفتار", v -> pickLang());

        // ───── هشدار ─────
        LinearLayout c4 = section(col, "هشدار");
        valWords = choiceRow(c4, "کلمه‌های فرمان هشدار", v -> editWords());
        c4.addView(Ui.divider(this));
        valDefault = choiceRow(c4, "اگر زمان گفته نشد، هشدار برای…", v -> pickDefault());
        c4.addView(Ui.divider(this));
        valSnooze = choiceRow(c4, "مدت «چند دقیقه بعد»", v -> pickSnooze());
        c4.addView(Ui.divider(this));
        TextView test = Ui.button(this, "آزمایش هشدار (۱۰ ثانیه دیگر)", Ui.SOFT);
        test.setOnClickListener(v -> testAlarm());
        c4.addView(test, Ui.match(this, 0, 8, 0, 0));

        TextView setup = Ui.button(this, "راهنمای تنظیمات گوشی (شیائومی و …)", Ui.FILLED);
        setup.setOnClickListener(v -> startActivity(new Intent(this, SetupActivity.class)));
        col.addView(setup, Ui.match(this, 0, 20, 0, 0));

        TextView about = Ui.text(this, "همه‌ی یادداشت‌ها فقط روی همین گوشی و داخل خود برنامه ذخیره می‌شوند و جایی فرستاده نمی‌شوند. "
                + "تشخیص گفتار توسط سرویس گوگل انجام می‌شود (با بسته‌ی آفلاین، بدون اینترنت).", 12, R.color.text2, false);
        col.addView(about, Ui.match(this, 4, 16, 4, 0));

        sv.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        refreshValues();
    }

    private void updateLevelText() {
        int l = prefs.sensitivity();
        tvLevel.setText("حساسیت: " + LEVEL_NAMES[l - 1] + " (" + Fa.digits(l) + " از ۵)");
    }

    private static int indexOf(int[] a, int v, int def) {
        for (int i = 0; i < a.length; i++) if (a[i] == v) return i;
        return def;
    }

    private void refreshValues() {
        valMode.setText(MODE_NAMES[prefs.mode() == Prefs.MODE_IN_APP ? 1 : 0]);
        int li = 0;
        for (int i = 0; i < LANG_CODES.length; i++) if (LANG_CODES[i].equals(prefs.lang())) li = i;
        valLang.setText(LANG_NAMES[li]);
        valDefault.setText(DEF_NAMES[indexOf(DEF_VALUES, prefs.defaultAlarmMinutes(), 2)]);
        valSnooze.setText(SNOOZE_NAMES[indexOf(SNOOZE_VALUES, prefs.snoozeMinutes(), 1)]);
        valWords.setText(Fa.snippet(prefs.alertWordsRaw(), 60));
    }

    private void pickMode() {
        Ui.show(Ui.dialog(this).setTitle("روش تشخیص گفتار")
                .setSingleChoiceItems(MODE_NAMES, prefs.mode() == Prefs.MODE_IN_APP ? 1 : 0, (d, w) -> {
                    prefs.setMode(w == 1 ? Prefs.MODE_IN_APP : Prefs.MODE_GOOGLE_DIALOG);
                    d.dismiss();
                    refreshValues();
                    if (w == 1 && !Perms.hasAudio(this)) {
                        Ui.toast(this, "اجازه‌ی میکروفون را هنگام اولین ضبط می‌پرسد");
                    }
                }));
    }

    private void pickLang() {
        int cur = 0;
        for (int i = 0; i < LANG_CODES.length; i++) if (LANG_CODES[i].equals(prefs.lang())) cur = i;
        Ui.show(Ui.dialog(this).setTitle("زبان گفتار")
                .setSingleChoiceItems(LANG_NAMES, cur, (d, w) -> {
                    prefs.setLang(LANG_CODES[w]);
                    d.dismiss();
                    refreshValues();
                }));
    }

    private void pickDefault() {
        Ui.show(Ui.dialog(this).setTitle("زمان پیش‌فرض هشدار")
                .setSingleChoiceItems(DEF_NAMES, indexOf(DEF_VALUES, prefs.defaultAlarmMinutes(), 2), (d, w) -> {
                    prefs.setDefaultAlarmMinutes(DEF_VALUES[w]);
                    d.dismiss();
                    refreshValues();
                }));
    }

    private void pickSnooze() {
        Ui.show(Ui.dialog(this).setTitle("مدت یادآوری مجدد")
                .setSingleChoiceItems(SNOOZE_NAMES, indexOf(SNOOZE_VALUES, prefs.snoozeMinutes(), 1), (d, w) -> {
                    prefs.setSnoozeMinutes(SNOOZE_VALUES[w]);
                    d.dismiss();
                    refreshValues();
                }));
    }

    private void editWords() {
        final EditText e = Ui.edit(this, "هشدار، آلارم، یادآوری");
        e.setText(prefs.alertWordsRaw());
        e.setSelection(e.getText().length());
        e.setMinLines(2);
        LinearLayout box = Ui.vbox(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, p / 2, p, 0);
        box.addView(Ui.text(this, "هر کلمه‌ای که بگویید و اینجا باشد، یعنی «برای این یادداشت هشدار بگذار». کلمه‌ها را با ویرگول جدا کنید.", 13, R.color.text2, false));
        box.addView(e, Ui.match(this, 0, 8, 0, 0));
        Ui.show(Ui.dialog(this).setTitle("کلمه‌های فرمان هشدار").setView(box)
                .setPositiveButton("ذخیره", (d, w) -> {
                    String t = e.getText().toString().trim();
                    prefs.setAlertWordsRaw(t.isEmpty() ? TimeParser.DEFAULT_ALERT_WORDS.replace(",", "، ") : t);
                    refreshValues();
                })
                .setNeutralButton("پیش‌فرض", (d, w) -> {
                    prefs.setAlertWordsRaw(TimeParser.DEFAULT_ALERT_WORDS.replace(",", "، "));
                    refreshValues();
                })
                .setNegativeButton("انصراف", null));
    }

    private void testAlarm() {
        long at = System.currentTimeMillis() + 10_000L;
        long id = NoteStore.get(this).insert("هشدار آزمایشی — می‌توانید این یادداشت را حذف کنید", at);
        AlarmScheduler.schedule(this, id, at);
        Ui.toast(this, "هشدار آزمایشی تا ۱۰ ثانیه دیگر. می‌توانید صفحه را قفل کنید.");
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshValues();
        if (sm != null && acc != null && !testRegistered) {
            testDetector.reset();
            testRegistered = sm.registerListener(testDetector, acc, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    @Override
    protected void onPause() {
        if (testRegistered && sm != null) sm.unregisterListener(testDetector);
        testRegistered = false;
        super.onPause();
    }
}
