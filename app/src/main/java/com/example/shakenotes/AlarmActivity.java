package com.example.shakenotes;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** صفحه‌ی تمام‌صفحه‌ی هشدار (حتی روی قفل صفحه). */
public final class AlarmActivity extends Activity {

    private final Handler h = new Handler(Looper.getMainLooper());
    private TextView tvBody;
    private TextView tvInfo;
    private long noteId = -1;
    private boolean seenRinging;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            if (AlarmService.isRinging()) {
                seenRinging = true;
            } else if (seenRinging) {
                finish();
                return;
            }
            h.postDelayed(this, 700);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        buildUi();
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handle(i);
    }

    private void handle(Intent i) {
        noteId = i.getLongExtra(AlarmScheduler.EXTRA_NOTE_ID, AlarmService.currentNote());
        Note n = noteId >= 0 ? NoteStore.get(this).get(noteId) : null;
        tvBody.setText(n == null ? "هشدار" : n.body);
        tvInfo.setText(Fa.time(System.currentTimeMillis()));
        seenRinging = AlarmService.isRinging();
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        Ui.rtl(root);
        root.setBackgroundColor(getColor(R.color.bg));

        LinearLayout col = Ui.vbox(this);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = Ui.dp(this, 28);
        col.setPadding(p, p, p, p);

        TextView icon = Ui.text(this, "⏰", 56, R.color.accent, false);
        icon.setGravity(Gravity.CENTER);
        col.addView(icon, Ui.match(this, 0, 40, 0, 0));

        tvInfo = Ui.text(this, "", 44, R.color.text, true);
        tvInfo.setGravity(Gravity.CENTER);
        col.addView(tvInfo, Ui.match(this, 0, 4, 0, 16));

        tvBody = Ui.text(this, "", 22, R.color.text, false);
        tvBody.setGravity(Gravity.CENTER);
        tvBody.setMaxLines(9);
        col.addView(tvBody, Ui.match(this, 0, 8, 0, 8));

        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        root.addView(col, clp);

        LinearLayout btns = Ui.vbox(this);
        btns.setPadding(p, p, p, p + Ui.dp(this, 12));
        TextView stop = Ui.button(this, "توقف", Ui.FILLED);
        stop.setTextSize(18);
        stop.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 18));
        stop.setOnClickListener(v -> {
            AlarmService.sendAction(this, AlarmService.ACTION_STOP, noteId);
            finish();
        });
        btns.addView(stop, Ui.match(this, 0, 0, 0, 10));
        TextView snooze = Ui.button(this, Fa.digits(Prefs.of(this).snoozeMinutes()) + " دقیقه بعد یادآوری کن", Ui.SOFT);
        snooze.setOnClickListener(v -> {
            AlarmService.sendAction(this, AlarmService.ACTION_SNOOZE, noteId);
            finish();
        });
        btns.addView(snooze, Ui.match(this, 0, 0, 0, 0));
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(btns, blp);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        h.post(poll);
    }

    @Override
    protected void onPause() {
        h.removeCallbacks(poll);
        super.onPause();
    }
}
