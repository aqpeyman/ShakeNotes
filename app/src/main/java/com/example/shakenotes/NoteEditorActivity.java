package com.example.shakenotes;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** ویرایش یادداشت (یا ساخت یادداشت متنی تازه). ذخیره‌ی خودکار هنگام خروج. */
public final class NoteEditorActivity extends Activity {

    public static final String EXTRA_ID = "note_id";

    private long id = -1;
    private EditText body;
    private TextView alarmText;
    private TextView alarmBtn;
    private String original = "";
    private long alarmAt;
    private boolean deleted;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        id = getIntent().getLongExtra(EXTRA_ID, -1);
        buildUi();
        if (id >= 0) {
            Note n = NoteStore.get(this).get(id);
            if (n == null) {
                finish();
                return;
            }
            body.setText(n.body);
            original = n.body;
            alarmAt = n.alarmDone ? 0 : n.alarmAt;
            if (n.alarmAt > 0 && n.alarmDone) {
                alarmText.setText("⏰ زنگ زد · " + Fa.when(n.alarmAt, System.currentTimeMillis()));
            }
        } else {
            body.requestFocus();
        }
        refreshAlarm(n0());
    }

    private Note n0() {
        return id >= 0 ? NoteStore.get(this).get(id) : null;
    }

    private void buildUi() {
        LinearLayout root = Ui.vbox(this);
        Ui.rtl(root);
        root.setBackgroundColor(getColor(R.color.bg));

        root.addView(Ui.header(this, id >= 0 ? "یادداشت" : "یادداشت تازه", v -> finish()));

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 16));

        LinearLayout alarmCard = Ui.card(this);
        alarmText = Ui.text(this, "", 14.5f, R.color.text, true);
        alarmCard.addView(alarmText);
        alarmBtn = Ui.button(this, "تنظیم هشدار", Ui.SOFT);
        alarmBtn.setOnClickListener(v -> openPicker());
        alarmCard.addView(alarmBtn, Ui.wrap(this, 0, 10, 0, 0));
        col.addView(alarmCard, Ui.match(this, 0, 0, 0, 12));

        body = Ui.edit(this, "متن یادداشت…");
        body.setBackground(Ui.rect(this, R.color.card, 18));
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setMinLines(8);
        int p = Ui.dp(this, 16);
        body.setPadding(p, p, p, p);
        body.setTextSize(17);
        body.setLineSpacing(0, 1.25f);
        col.addView(body, Ui.match(this, 0, 0, 0, 12));

        LinearLayout row = Ui.hbox(this);
        TextView copy = Ui.button(this, "کپی", Ui.SOFT);
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("note", body.getText().toString()));
            Ui.toast(this, "کپی شد");
        });
        TextView share = Ui.button(this, "اشتراک", Ui.SOFT);
        share.setOnClickListener(v -> {
            Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, body.getText().toString());
            startActivity(Intent.createChooser(s, "اشتراک‌گذاری"));
        });
        TextView del = Ui.button(this, "حذف", Ui.DANGER);
        del.setOnClickListener(v -> confirmDelete());
        row.addView(copy, Ui.weight(this, 0, 0, 6, 0));
        row.addView(share, Ui.weight(this, 0, 0, 6, 0));
        row.addView(del, Ui.weight(this, 0, 0, 0, 0));
        col.addView(row, Ui.match(this, 0, 0, 0, 0));

        sv.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private void refreshAlarm(Note n) {
        long now = System.currentTimeMillis();
        if (n == null || n.alarmAt == 0) {
            alarmText.setText("بدون هشدار");
            alarmBtn.setText("تنظیم هشدار");
        } else if (n.alarmDone || n.alarmAt < now) {
            alarmText.setText("⏰ زنگ زد · " + Fa.when(n.alarmAt, now));
            alarmBtn.setText("هشدار تازه");
        } else {
            alarmText.setText("⏰ " + Fa.when(n.alarmAt, now));
            alarmBtn.setText("تغییر یا حذف هشدار");
        }
    }

    /** اگر یادداشت هنوز ساخته نشده باشد، برای تنظیم هشدار اول ساخته می‌شود. */
    private boolean ensureSaved() {
        String t = body.getText().toString().trim();
        if (id < 0) {
            if (t.isEmpty()) {
                Ui.toast(this, "اول متن یادداشت را بنویسید");
                return false;
            }
            id = NoteStore.get(this).insert(t, 0);
            original = t;
        } else if (!t.equals(original.trim())) {
            NoteStore.get(this).updateBody(id, t);
            original = t;
        }
        return true;
    }

    private void openPicker() {
        if (!ensureSaved()) return;
        Note n = NoteStore.get(this).get(id);
        long cur = n == null || n.alarmDone ? 0 : n.alarmAt;
        AlarmPicker.show(this, id, cur, at -> refreshAlarm(NoteStore.get(this).get(id)));
    }

    private void confirmDelete() {
        if (id < 0) {
            deleted = true;
            finish();
            return;
        }
        Ui.show(Ui.dialog(this).setMessage("این یادداشت حذف شود؟")
                .setPositiveButton("حذف", (d, w) -> {
                    NoteStore.get(this).delete(id);
                    AlarmScheduler.cancel(this, id);
                    deleted = true;
                    finish();
                })
                .setNegativeButton("انصراف", null));
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (deleted) return;
        String t = body.getText().toString().trim();
        if (id < 0) {
            if (!t.isEmpty()) {
                id = NoteStore.get(this).insert(t, 0);
                original = t;
            }
        } else if (t.isEmpty()) {
            // یادداشتِ خالی نگه داشته نمی‌شود.
            NoteStore.get(this).delete(id);
            AlarmScheduler.cancel(this, id);
            id = -1;
            original = "";
        } else if (!t.equals(original.trim())) {
            NoteStore.get(this).updateBody(id, t);
            original = t;
        }
    }
}
