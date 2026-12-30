package com.example.shakenotes;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** ویرایش یادداشت/کار/قرار/رویداد، با زمان، هشدار و تکرار. ذخیره‌ی خودکار هنگام خروج. */
public final class NoteEditorActivity extends Activity {

    public static final String EXTRA_ID = "note_id";
    public static final String EXTRA_KIND = "kind";

    private static final String[] KINDS = {"یادداشت", "کار", "قرار", "رویداد"};

    private long id = -1;
    private int kind;
    private EditText body;
    private String original = "";
    private boolean deleted;
    private boolean updating;

    private TextView title;
    private LinearLayout kindRow;
    private LinearLayout doneRow;
    private LinearLayout timeCard;
    private TextView timeText;
    private TextView repeatText;
    private LinearLayout ringRow;
    private Switch ringSwitch;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        id = getIntent().getLongExtra(EXTRA_ID, -1);
        kind = Math.max(0, Math.min(3, getIntent().getIntExtra(EXTRA_KIND, 0)));
        buildUi();
        if (id >= 0) {
            Note n = NoteStore.get(this).get(id);
            if (n == null) {
                finish();
                return;
            }
            body.setText(n.body);
            original = n.body;
            kind = n.kind;
        } else {
            body.requestFocus();
        }
        refreshAll();
    }

    private void buildUi() {
        LinearLayout root = Ui.vbox(this);
        Ui.rtl(root);
        root.setBackgroundColor(getColor(R.color.bg));

        LinearLayout hdr = Ui.header(this, "", v -> finish());
        title = (TextView) hdr.getChildAt(1);
        root.addView(hdr);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(Ui.dp(this, 14), Ui.dp(this, 2), Ui.dp(this, 14), Ui.dp(this, 16));

        kindRow = Ui.hbox(this);
        col.addView(kindRow, Ui.match(this, 0, 0, 0, 8));

        doneRow = Ui.hbox(this);
        col.addView(doneRow, Ui.match(this, 0, 0, 0, 4));

        timeCard = Ui.vbox(this);
        timeCard.setBackground(Ui.rect(this, R.color.card, 14));
        int tp = Ui.dp(this, 12);
        timeCard.setPadding(tp, tp, tp, tp);
        timeText = Ui.text(this, "", 14.5f, R.color.text, true);
        timeCard.addView(timeText);
        repeatText = Ui.text(this, "", 13, R.color.text2, false);
        timeCard.addView(repeatText, Ui.match(this, 0, 2, 0, 0));
        LinearLayout brow = Ui.hbox(this);
        TextView setTime = Ui.button(this, "زمان و هشدار", Ui.SOFT);
        setTime.setOnClickListener(v -> {
            if (ensureSaved()) AlarmPicker.show(this, id, this::refreshAll);
        });
        TextView setRep = Ui.button(this, "تکرار", Ui.SOFT);
        setRep.setOnClickListener(v -> {
            if (ensureSaved()) RepeatDialog.show(this, id, this::refreshAll);
        });
        brow.addView(setTime, Ui.weight(this, 0, 0, 6, 0));
        brow.addView(setRep, Ui.weight(this, 0, 0, 0, 0));
        timeCard.addView(brow, Ui.match(this, 0, 8, 0, 0));
        ringRow = Ui.switchRow(this, "با زنگ هشدار", "اگر خاموش باشد فقط موعد نشان داده می‌شود", true, (btn, on) -> {
            if (!updating && id >= 0) {
                Items.setRing(this, id, on);
            }
        });
        ringSwitch = (Switch) ringRow.getTag();
        timeCard.addView(ringRow, Ui.match(this, 0, 4, 0, 0));
        col.addView(timeCard, Ui.match(this, 0, 4, 0, 10));

        body = Ui.edit(this, "متن…");
        body.setBackground(Ui.rect(this, R.color.card, 14));
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setMinLines(6);
        int p = Ui.dp(this, 14);
        body.setPadding(p, p, p, p);
        body.setTextSize(16.5f);
        body.setLineSpacing(0, 1.2f);
        col.addView(body, Ui.match(this, 0, 0, 0, 10));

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

    /** همه‌ی بخش‌های بالای صفحه را از دیتابیس تازه می‌کند. */
    private void refreshAll() {
        Note n = id >= 0 ? NoteStore.get(this).get(id) : null;
        if (n != null) kind = n.kind;
        title.setText(id < 0 ? KINDS[kind] + " تازه" : KINDS[kind]);

        // نوع
        kindRow.removeAllViews();
        for (int i = 0; i < KINDS.length; i++) {
            final int k = i;
            TextView c = Ui.chip(this, KINDS[i], i == kind);
            c.setOnClickListener(v -> {
                kind = k;
                if (id >= 0) NoteStore.get(this).setKind(id, k);
                refreshAll();
            });
            kindRow.addView(c, Ui.wrap(this, 0, 0, 6, 0));
        }

        // تیک انجام‌شدن
        doneRow.removeAllViews();
        if (kind > 0) {
            final boolean done = n != null && n.done;
            doneRow.addView(Ui.checkbox(this, done, v -> {
                if (!ensureSaved()) return;
                Note cur = NoteStore.get(this).get(id);
                if (cur != null) {
                    int r = Items.toggleDone(this, cur);
                    if (r == Items.TICK_NEXT) Ui.toast(this, "کار تکرارشونده به نوبت بعد رفت");
                }
                refreshAll();
            }), Ui.wrap(this, 0, 0, 0, 0));
            TextView l = Ui.text(this, done ? "انجام شد" : "انجام نشده", 15, done ? R.color.success : R.color.text, true);
            doneRow.addView(l, Ui.wrap(this, 4, 0, 0, 0));
            doneRow.setVisibility(View.VISIBLE);
        } else {
            doneRow.setVisibility(View.GONE);
        }

        // زمان و تکرار
        long now = System.currentTimeMillis();
        if (n == null || n.alarmAt == 0) {
            timeText.setText("بدون زمان");
            repeatText.setVisibility(View.GONE);
            ringRow.setVisibility(View.GONE);
        } else {
            String t = Fa.when(n.alarmAt, now);
            if (n.alarmDone && !n.isRepeating()) t = "زنگ زد · " + t;
            timeText.setText((n.alarmOn ? "⏰ " : "📅 ") + t);
            if (n.isRepeating()) {
                repeatText.setText("🔁 " + Repeat.describe(n.repType, n.repInterval, n.repDays));
                repeatText.setVisibility(View.VISIBLE);
            } else {
                repeatText.setVisibility(View.GONE);
            }
            ringRow.setVisibility(View.VISIBLE);
            updating = true;
            ringSwitch.setChecked(n.alarmOn);
            updating = false;
        }
    }

    /** اگر یادداشت هنوز ساخته نشده باشد، برای تنظیم زمان/تیک اول ساخته می‌شود. */
    private boolean ensureSaved() {
        String t = body.getText().toString().trim();
        if (id < 0) {
            if (t.isEmpty()) {
                Ui.toast(this, "اول متن را بنویسید");
                return false;
            }
            Note n = new Note();
            n.body = t;
            n.kind = kind;
            id = NoteStore.get(this).insert(n);
            original = t;
        } else if (!t.equals(original.trim()) && !t.isEmpty()) {
            NoteStore.get(this).updateBody(id, t);
            original = t;
        }
        return true;
    }

    private void confirmDelete() {
        if (id < 0) {
            deleted = true;
            finish();
            return;
        }
        Ui.show(Ui.dialog(this).setMessage("حذف شود؟")
                .setPositiveButton("حذف", (d, w) -> {
                    Items.delete(this, id);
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
                Note n = new Note();
                n.body = t;
                n.kind = kind;
                id = NoteStore.get(this).insert(n);
                original = t;
            }
        } else if (t.isEmpty()) {
            // موردِ خالی نگه داشته نمی‌شود.
            Items.delete(this, id);
            id = -1;
            original = "";
        } else if (!t.equals(original.trim())) {
            NoteStore.get(this).updateBody(id, t);
            original = t;
        }
    }
}
