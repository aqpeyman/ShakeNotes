package com.example.shakenotes;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * صفحه‌ی ضبط صدا (پنجره‌ی پایین صفحه).
 * حالت پیش‌فرض: پنجره‌ی تشخیص گفتار خود گوگل. حالت دوم: تشخیص گفتار داخل خود برنامه (پیوسته).
 */
public final class DictateActivity extends Activity {

    public static final String EXTRA_SOURCE = "source";

    private static final int RC_GOOGLE = 41;
    private static final int RC_PERM = 42;

    private static final int ST_STARTING = 0;
    private static final int ST_LISTENING = 1;
    private static final int ST_SAVED = 3;
    private static final int ST_ERROR = 4;

    private static final long SESSION_CAP_MS = 5 * 60 * 1000L;
    private static final String[] STOP_PHRASES = {"ذخیره کن", "پایان یادداشت", "ذخیره یادداشت"};

    private static volatile boolean active;

    public static boolean isActive() {
        return active;
    }

    private final Handler h = new Handler(Looper.getMainLooper());
    private Prefs prefs;
    private int state = ST_STARTING;
    private boolean inApp;

    private TextView tvTitle;
    private TextView tvLive;
    private TextView tvAlarm;
    private TextView tvMic;
    private LinearLayout btnRow;
    private ObjectAnimator pulse;

    // حالت داخل برنامه
    private SpeechRecognizer recognizer;
    private final StringBuilder committed = new StringBuilder();
    private String partial = "";
    private boolean stopRequested;
    private boolean heardSomething;
    private int busyRetries;
    private long sessionStart;

    private Saver.Saved saved;
    private final Runnable autoClose = new Runnable() {
        @Override
        public void run() {
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        active = true;
        prefs = Prefs.of(this);
        prefs.markDictateStart();
        buildUi();
        startSession();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        // اگر قبلاً تمام شده بود و دوباره صدا زده شد، از نو شروع می‌کنیم.
        if (state == ST_SAVED || state == ST_ERROR) {
            resetSession();
            startSession();
        }
    }

    // ───────────────────────── رابط ─────────────────────────

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        Ui.rtl(root);

        View scrim = new View(this);
        scrim.setBackgroundColor(getColor(R.color.scrim));
        scrim.setOnClickListener(v -> onScrim());
        root.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout sheet = Ui.vbox(this);
        sheet.setBackground(Ui.rectTop(this, R.color.card, 28));
        int p = Ui.dp(this, 20);
        sheet.setPadding(p, p, p, p + Ui.dp(this, 8));
        sheet.setClickable(true);

        tvMic = Ui.text(this, "🎙", 34, R.color.accent, false);
        tvMic.setGravity(Gravity.CENTER);
        tvMic.setBackground(Ui.oval(this, R.color.accent_soft));
        int ms = Ui.dp(this, 72);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ms, ms);
        mlp.gravity = Gravity.CENTER_HORIZONTAL;
        sheet.addView(tvMic, mlp);

        tvTitle = Ui.text(this, "در حال آماده‌سازی…", 18, R.color.text, true);
        tvTitle.setGravity(Gravity.CENTER);
        sheet.addView(tvTitle, Ui.match(this, 0, 12, 0, 0));

        tvLive = Ui.text(this, "", 16, R.color.text, false);
        tvLive.setGravity(Gravity.CENTER);
        tvLive.setMaxLines(8);
        sheet.addView(tvLive, Ui.match(this, 4, 10, 4, 0));

        tvAlarm = Ui.text(this, "", 14, R.color.accent, true);
        tvAlarm.setGravity(Gravity.CENTER);
        tvAlarm.setVisibility(View.GONE);
        sheet.addView(tvAlarm, Ui.match(this, 0, 8, 0, 0));

        btnRow = Ui.hbox(this);
        sheet.addView(btnRow, Ui.match(this, 0, 16, 0, 0));

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(sheet, slp);
        setContentView(root);
    }

    private void setButtons(View... views) {
        btnRow.removeAllViews();
        for (int i = 0; i < views.length; i++) {
            btnRow.addView(views[i], Ui.weight(this, i == 0 ? 0 : 6, 0, i == views.length - 1 ? 0 : 6, 0));
        }
    }

    private void startPulse() {
        stopPulse();
        pulse = ObjectAnimator.ofPropertyValuesHolder(tvMic,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.18f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.18f));
        pulse.setDuration(650);
        pulse.setRepeatCount(ObjectAnimator.INFINITE);
        pulse.setRepeatMode(ObjectAnimator.REVERSE);
        pulse.start();
    }

    private void stopPulse() {
        if (pulse != null) {
            pulse.cancel();
            pulse = null;
        }
        tvMic.setScaleX(1f);
        tvMic.setScaleY(1f);
    }

    private void onScrim() {
        if (state == ST_LISTENING && inApp) {
            stopAndSave();
        } else if (state == ST_SAVED || state == ST_ERROR) {
            finish();
        }
        // در حالت پنجره‌ی گوگل، خودِ گوگل روی صفحه است.
    }

    // ───────────────────────── شروع ضبط ─────────────────────────

    private void resetSession() {
        committed.setLength(0);
        partial = "";
        stopRequested = false;
        heardSomething = false;
        busyRetries = 0;
        saved = null;
        h.removeCallbacks(autoClose);
        tvLive.setText("");
        tvAlarm.setVisibility(View.GONE);
        tvMic.setText("🎙");
    }

    private void startSession() {
        state = ST_STARTING;
        tvTitle.setText("در حال آماده‌سازی…");
        sessionStart = System.currentTimeMillis();

        boolean locked = false;
        try {
            KeyguardManager km = getSystemService(KeyguardManager.class);
            locked = km != null && km.isKeyguardLocked();
        } catch (Exception ignored) {
            // مهم نیست
        }
        // پنجره‌ی گوگل روی قفل صفحه معمولاً نمایش داده نمی‌شود؛ در آن حالت از تشخیص داخل برنامه استفاده می‌کنیم.
        boolean wantInApp = prefs.mode() == Prefs.MODE_IN_APP
                || (locked && Perms.hasAudio(this));
        if (wantInApp) {
            startInApp();
        } else {
            startGoogle();
        }
    }

    private Intent recognizerIntent() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, prefs.lang());
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, prefs.lang());
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        return i;
    }

    // ───────── حالت ۱: پنجره‌ی گوگل ─────────

    private void startGoogle() {
        inApp = false;
        Intent i = recognizerIntent();
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "بگویید…");
        try {
            state = ST_LISTENING;
            tvTitle.setText("در حال گوش دادن…");
            startPulse();
            setButtons(Ui.button(this, "بستن", Ui.SOFT));
            btnRow.getChildAt(0).setOnClickListener(v -> finish());
            startActivityForResult(i, RC_GOOGLE);
        } catch (ActivityNotFoundException e) {
            // پنجره‌ی گوگل پیدا نشد؛ به تشخیص داخل برنامه برمی‌گردیم.
            startInApp();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != RC_GOOGLE) return;
        stopPulse();
        if (res == RESULT_OK && data != null) {
            ArrayList<String> list = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            String text = list == null || list.isEmpty() ? "" : list.get(0);
            if (text == null || text.trim().isEmpty()) {
                showError("چیزی شنیده نشد.");
            } else {
                saveText(text);
            }
        } else if (res == RESULT_CANCELED) {
            finish();
        } else {
            showError(errorForResult(res));
        }
    }

    private static String errorForResult(int res) {
        switch (res) {
            case RecognizerIntent.RESULT_NO_MATCH:
                return "چیزی شنیده نشد.";
            case RecognizerIntent.RESULT_NETWORK_ERROR:
            case RecognizerIntent.RESULT_SERVER_ERROR:
                return "اینترنت لازم است یا قطع شد.\nبسته‌ی زبان فارسی آفلاین را در تنظیمات گوگل دانلود کنید.";
            case RecognizerIntent.RESULT_AUDIO_ERROR:
                return "مشکل در میکروفون.";
            default:
                return "تشخیص گفتار انجام نشد.";
        }
    }

    // ───────── حالت ۲: تشخیص داخل برنامه ─────────

    private void startInApp() {
        inApp = true;
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showError("سرویس تشخیص گفتار روی این گوشی در دسترس نیست.");
            return;
        }
        if (!Perms.hasAudio(this)) {
            state = ST_STARTING;
            tvTitle.setText("اجازه‌ی میکروفون لازم است");
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, RC_PERM);
            return;
        }
        beginListening();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] results) {
        super.onRequestPermissionsResult(req, perms, results);
        if (req != RC_PERM) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            beginListening();
        } else {
            showError("بدون اجازه‌ی میکروفون، تشخیص داخل برنامه کار نمی‌کند.", true);
        }
    }

    private void beginListening() {
        state = ST_LISTENING;
        stopRequested = false;
        tvTitle.setText("در حال گوش دادن…");
        startPulse();
        TextView save = Ui.button(this, "ذخیره", Ui.FILLED);
        save.setOnClickListener(v -> stopAndSave());
        TextView cancel = Ui.button(this, "لغو", Ui.SOFT);
        cancel.setOnClickListener(v -> {
            stopRequested = true;
            finish();
        });
        setButtons(save, cancel);
        listenOnce();
    }

    private void destroyRecognizer() {
        if (recognizer != null) {
            try {
                recognizer.cancel();
            } catch (Exception ignored) {
                // مهم نیست
            }
            try {
                recognizer.destroy();
            } catch (Exception ignored) {
                // مهم نیست
            }
            recognizer = null;
        }
    }

    private void listenOnce() {
        if (stopRequested || state != ST_LISTENING) return;
        if (System.currentTimeMillis() - sessionStart > SESSION_CAP_MS) {
            stopAndSave();
            return;
        }
        destroyRecognizer();
        partial = "";
        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(listener);
            Intent i = recognizerIntent();
            i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
            recognizer.startListening(i);
        } catch (Exception e) {
            showError("شروع تشخیص گفتار ممکن نشد.");
        }
    }

    private void refreshLive() {
        String shown = committed.toString();
        if (!partial.isEmpty()) shown = (shown.isEmpty() ? "" : shown + " ") + partial;
        tvLive.setText(shown);
    }

    private static String stripStopPhrase(String chunk, boolean[] stopped) {
        String n = TimeParser.norm(chunk);
        String trimmed = n.replaceAll("[\\s.,!؟?،]+$", "");
        for (String ph : STOP_PHRASES) {
            if (trimmed.endsWith(ph)) {
                stopped[0] = true;
                int cut = trimmed.length() - ph.length();
                return chunk.substring(0, cut).trim();
            }
        }
        return chunk;
    }

    private final RecognitionListener listener = new RecognitionListener() {
        @Override
        public void onReadyForSpeech(Bundle params) { }

        @Override
        public void onBeginningOfSpeech() {
            heardSomething = true;
        }

        @Override
        public void onRmsChanged(float rmsdB) { }

        @Override
        public void onBufferReceived(byte[] buffer) { }

        @Override
        public void onEndOfSpeech() { }

        @Override
        public void onPartialResults(Bundle b) {
            ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (l != null && !l.isEmpty() && l.get(0) != null) {
                partial = l.get(0);
                refreshLive();
            }
        }

        @Override
        public void onResults(Bundle b) {
            ArrayList<String> l = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            partial = "";
            if (l != null && !l.isEmpty() && l.get(0) != null && !l.get(0).trim().isEmpty()) {
                boolean[] stopped = {false};
                String chunk = stripStopPhrase(l.get(0).trim(), stopped);
                if (!chunk.isEmpty()) {
                    if (committed.length() > 0) committed.append(' ');
                    committed.append(chunk);
                }
                refreshLive();
                if (stopped[0]) {
                    finishInApp();
                    return;
                }
            }
            heardSomething = false;
            // ادامه‌ی دیکته: دوباره گوش بده؛ سکوتِ کامل بعدی یعنی پایان.
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    listenOnce();
                }
            }, 150);
        }

        @Override
        public void onError(int error) {
            if (stopRequested || state != ST_LISTENING) return;
            boolean have = committed.length() > 0 || !partial.isEmpty();
            switch (error) {
                case SpeechRecognizer.ERROR_NO_MATCH:
                case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:
                    if (have) {
                        finishInApp();
                    } else {
                        showError("چیزی شنیده نشد.");
                    }
                    break;
                case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:
                    if (busyRetries++ < 3) {
                        destroyRecognizer();
                        h.postDelayed(new Runnable() {
                            @Override
                            public void run() {
                                listenOnce();
                            }
                        }, 600);
                    } else if (have) {
                        finishInApp();
                    } else {
                        showError("سرویس تشخیص گفتار مشغول است؛ چند ثانیه بعد دوباره امتحان کنید.");
                    }
                    break;
                case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:
                    showError("اجازه‌ی میکروفون داده نشده است.", true);
                    break;
                case SpeechRecognizer.ERROR_NETWORK:
                case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:
                case SpeechRecognizer.ERROR_SERVER:
                    if (have) {
                        finishInApp();
                    } else {
                        showError("اینترنت لازم است یا قطع شد.\nبسته‌ی زبان فارسی آفلاین را در تنظیمات گوگل دانلود کنید.");
                    }
                    break;
                case 12: // ERROR_LANGUAGE_NOT_SUPPORTED
                case 13: // ERROR_LANGUAGE_UNAVAILABLE
                    showError("زبان انتخاب‌شده در این گوشی پشتیبانی نمی‌شود یا بسته‌ی آن دانلود نشده است.");
                    break;
                default:
                    if (have) {
                        finishInApp();
                    } else {
                        showError("خطا در تشخیص گفتار (کد " + error + ").");
                    }
                    break;
            }
        }

        @Override
        public void onEvent(int eventType, Bundle params) { }
    };

    private void stopAndSave() {
        if (state != ST_LISTENING) return;
        stopRequested = true;
        // آخرین بخشِ نیمه‌تمام هم ذخیره شود.
        if (!partial.isEmpty()) {
            if (committed.length() > 0) committed.append(' ');
            committed.append(partial);
            partial = "";
        }
        finishInApp();
    }

    private void finishInApp() {
        stopRequested = true;
        destroyRecognizer();
        String text = committed.toString().trim();
        if (text.isEmpty()) {
            showError("چیزی شنیده نشد.");
        } else {
            saveText(text);
        }
    }

    // ───────────────────────── ذخیره و نمایش نتیجه ─────────────────────────

    private void saveText(String raw) {
        stopPulse();
        saved = Saver.save(this, raw, true);
        state = ST_SAVED;
        tvMic.setText("✓");
        tvTitle.setText(saved.kind > 0 ? TaskParser.kindName(saved.kind) + " اضافه شد" : "ذخیره شد");
        tvLive.setText(saved.text);
        refreshSavedInfo(saved.defaultTime);
        buzz();
        rebuildSavedButtons();
        h.removeCallbacks(autoClose);
        h.postDelayed(autoClose, 7000);
    }

    /** خط زمان/تکرار را از دیتابیس می‌خواند. */
    private void refreshSavedInfo(boolean defaultTime) {
        Note n = NoteStore.get(this).get(saved.id);
        if (n == null) {
            tvAlarm.setVisibility(View.GONE);
            return;
        }
        StringBuilder sb = new StringBuilder();
        if (n.alarmAt > 0) {
            sb.append(n.alarmOn ? "⏰ هشدار: " : "📅 موعد: ").append(Fa.when(n.alarmAt, System.currentTimeMillis()));
        }
        if (n.isRepeating()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append("🔁 ").append(Repeat.describe(n.repType, n.repInterval, n.repDays));
        }
        if (defaultTime && n.alarmAt > 0) sb.append("\n(زمان گفته نشد؛ زمان پیش‌فرض گذاشته شد)");
        if (sb.length() == 0) {
            tvAlarm.setVisibility(View.GONE);
        } else {
            tvAlarm.setText(sb);
            tvAlarm.setVisibility(View.VISIBLE);
        }
    }

    private void rebuildSavedButtons() {
        TextView edit = Ui.button(this, "ویرایش", Ui.SOFT);
        edit.setOnClickListener(v -> {
            h.removeCallbacks(autoClose);
            Intent i = new Intent(this, NoteEditorActivity.class)
                    .putExtra(NoteEditorActivity.EXTRA_ID, saved.id)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            finish();
        });
        Note cur = NoteStore.get(this).get(saved.id);
        TextView alarm = Ui.button(this, cur != null && cur.alarmAt > 0 ? "تغییر زمان" : "زمان / هشدار", Ui.SOFT);
        alarm.setOnClickListener(v -> {
            h.removeCallbacks(autoClose);
            AlarmPicker.show(this, saved.id, () -> {
                refreshSavedInfo(false);
                rebuildSavedButtons();
            });
        });
        TextView del = Ui.button(this, "حذف", Ui.DANGER);
        del.setOnClickListener(v -> {
            Items.delete(this, saved.id);
            Ui.toast(this, "حذف شد");
            finish();
        });
        setButtons(edit, alarm, del);
    }

    private void showError(String msg) {
        showError(msg, false);
    }

    private void showError(String msg, boolean permission) {
        stopPulse();
        destroyRecognizer();
        state = ST_ERROR;
        tvMic.setText("🎙");
        tvTitle.setText("مشکلی پیش آمد");
        tvLive.setText(msg);
        tvAlarm.setVisibility(View.GONE);
        TextView retry = Ui.button(this, "دوباره", Ui.FILLED);
        retry.setOnClickListener(v -> {
            resetSession();
            startSession();
        });
        TextView close = Ui.button(this, "بستن", Ui.SOFT);
        close.setOnClickListener(v -> finish());
        if (permission) {
            TextView set = Ui.button(this, "تنظیمات", Ui.SOFT);
            set.setOnClickListener(v -> {
                Perms.openAppDetails(this);
                finish();
            });
            setButtons(set, close);
        } else {
            setButtons(retry, close);
        }
    }

    private void buzz() {
        if (!prefs.vibrate()) return;
        try {
            Vibrator v = getSystemService(Vibrator.class);
            if (v != null) v.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {
            // مهم نیست
        }
    }

    // ───────────────────────── چرخه‌ی عمر ─────────────────────────

    @Override
    protected void onStop() {
        super.onStop();
        // اگر کاربر در حالت داخل برنامه از صفحه خارج شد، آنچه گفته شده ذخیره می‌شود.
        if (inApp && state == ST_LISTENING && !isFinishing()) {
            stopAndSave();
        }
    }

    @Override
    protected void onDestroy() {
        active = false;
        h.removeCallbacksAndMessages(null);
        stopPulse();
        destroyRecognizer();
        super.onDestroy();
    }
}
