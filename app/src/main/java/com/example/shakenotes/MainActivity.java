package com.example.shakenotes;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** صفحه‌ی اصلی: فهرست یادداشت‌ها، کلید روشن/خاموش تکان و دکمه‌ی ضبط. */
public final class MainActivity extends Activity {

    private static final int RC_NOTIF = 7;

    private Prefs prefs;
    private Switch shakeSwitch;
    private TextView tvShakeState;
    private TextView banner;
    private TextView empty;
    private EditText search;
    private ListView listView;
    private final List<Note> notes = new ArrayList<>();
    private NotesAdapter adapter;
    private boolean updatingSwitch;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = Prefs.of(this);
        buildUi();
        if (Build.VERSION.SDK_INT >= 33 && !Perms.hasNotif(this)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, RC_NOTIF);
        }
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        Ui.rtl(root);
        root.setBackgroundColor(getColor(R.color.bg));

        LinearLayout col = Ui.vbox(this);

        col.addView(Ui.header(this, getString(R.string.app_name), null,
                Ui.iconButton(this, "✎", v -> startActivity(new Intent(this, NoteEditorActivity.class))),
                Ui.iconButton(this, "⚙", v -> startActivity(new Intent(this, SettingsActivity.class)))));

        // کارت کلید تکان
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.switchRow(this, "تکان دادن گوشی", null, false, (btn, checked) -> {
            if (!updatingSwitch) onShakeToggled(checked);
        });
        shakeSwitch = (Switch) row.getTag();
        // توضیح پویا زیر عنوان
        LinearLayout tx = (LinearLayout) row.getChildAt(0);
        tvShakeState = Ui.text(this, "", 12.5f, R.color.text2, false);
        tx.addView(tvShakeState, Ui.wrap(this, 0, 2, 0, 0));
        card.addView(row);
        col.addView(card, Ui.match(this, 16, 6, 16, 0));

        banner = Ui.text(this, "", 13.5f, R.color.warn, true);
        banner.setBackground(Ui.rect(this, R.color.warn_soft, 14));
        int bp = Ui.dp(this, 12);
        banner.setPadding(bp, bp, bp, bp);
        banner.setOnClickListener(v -> startActivity(new Intent(this, SetupActivity.class)));
        banner.setVisibility(View.GONE);
        col.addView(banner, Ui.match(this, 16, 10, 16, 0));

        search = Ui.edit(this, "جستجو در یادداشت‌ها…");
        search.setSingleLine(true);
        search.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        search.setBackground(Ui.rect(this, R.color.card, 14));
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) { }

            @Override
            public void afterTextChanged(Editable e) {
                reload();
            }
        });
        col.addView(search, Ui.match(this, 16, 10, 16, 4));

        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setClipToPadding(false);
        listView.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 100));
        listView.setSelector(android.R.color.transparent);
        adapter = new NotesAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((p, v, pos, id) -> {
            Intent i = new Intent(this, NoteEditorActivity.class).putExtra(NoteEditorActivity.EXTRA_ID, notes.get(pos).id);
            startActivity(i);
        });
        listView.setOnItemLongClickListener((p, v, pos, id) -> {
            showMenu(notes.get(pos));
            return true;
        });
        col.addView(listView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = Ui.text(this, "هنوز یادداشتی ندارید.\nگوشی را تکان دهید یا دکمه‌ی میکروفون را بزنید و حرف بزنید.", 15, R.color.text2, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        elp.setMargins(Ui.dp(this, 32), Ui.dp(this, 80), Ui.dp(this, 32), 0);
        root.addView(empty, elp);

        TextView fab = Ui.text(this, "🎙", 28, R.color.on_accent, false);
        fab.setGravity(Gravity.CENTER);
        fab.setBackground(Ui.ripple(Ui.oval(this, R.color.accent)));
        fab.setElevation(Ui.dp(this, 6));
        fab.setClickable(true);
        fab.setOnClickListener(v -> startActivity(Notifs.dictateIntent(this, "fab")));
        int fs = Ui.dp(this, 64);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(fs, fs, Gravity.BOTTOM | Gravity.START);
        flp.setMargins(Ui.dp(this, 20), 0, 0, Ui.dp(this, 24));
        root.addView(fab, flp);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs.serviceEnabled() && !ShakeService.isRunning()) ShakeService.start(this);
        refreshShakeCard();
        reload();
        if (!prefs.setupHintShown()) {
            prefs.setSetupHintShown();
            Ui.show(Ui.dialog(this).setTitle("یک قدم تا آماده شدن")
                    .setMessage("برای این‌که تکان دادن و هشدارها روی گوشی شما (به‌ویژه شیائومی) همیشه کار کنند، چند تنظیم لازم است. راهنمای قدم‌به‌قدم را باز کنید؟")
                    .setPositiveButton("باز کردن راهنما", (d, w) -> startActivity(new Intent(this, SetupActivity.class)))
                    .setNegativeButton("بعداً", null));
        }
    }

    private void refreshShakeCard() {
        updatingSwitch = true;
        shakeSwitch.setChecked(prefs.serviceEnabled() && ShakeService.isRunning());
        updatingSwitch = false;
        tvShakeState.setText(shakeSwitch.isChecked()
                ? "فعال است؛ گوشی را تکان دهید تا ضبط شروع شود"
                : "خاموش است؛ برای فعال شدن کلید را بزنید");
        List<String> problems = Perms.problems(this);
        if (problems.isEmpty()) {
            banner.setVisibility(View.GONE);
        } else {
            banner.setText("برای کار کردن مطمئن، این موارد را تنظیم کنید: " + join(problems) + "  ‹ لمس کنید");
            banner.setVisibility(View.VISIBLE);
        }
    }

    private static String join(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) sb.append("، ");
            sb.append(l.get(i));
        }
        return sb.toString();
    }

    private void onShakeToggled(boolean on) {
        prefs.setServiceEnabled(on);
        if (on) {
            ShakeService.start(this);
        } else {
            ShakeService.stop(this);
        }
        tvShakeState.setText(on ? "فعال است؛ گوشی را تکان دهید تا ضبط شروع شود"
                : "خاموش است؛ برای فعال شدن کلید را بزنید");
    }

    private void reload() {
        String q = search == null ? null : search.getText().toString();
        notes.clear();
        notes.addAll(NoteStore.get(this).list(q));
        adapter.notifyDataSetChanged();
        boolean none = notes.isEmpty();
        empty.setVisibility(none && (q == null || q.trim().isEmpty()) ? View.VISIBLE : View.GONE);
    }

    private void showMenu(final Note n) {
        String[] items = {"کپی متن", "اشتراک‌گذاری", "حذف"};
        Ui.show(Ui.dialog(this).setItems(items, (d, which) -> {
            if (which == 0) {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("note", n.body));
                Ui.toast(this, "کپی شد");
            } else if (which == 1) {
                Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, n.body);
                startActivity(Intent.createChooser(s, "اشتراک‌گذاری"));
            } else {
                confirmDelete(n);
            }
        }));
    }

    private void confirmDelete(final Note n) {
        Ui.show(Ui.dialog(this).setMessage("این یادداشت حذف شود؟")
                .setPositiveButton("حذف", (d, w) -> {
                    NoteStore.get(this).delete(n.id);
                    AlarmScheduler.cancel(this, n.id);
                    reload();
                })
                .setNegativeButton("انصراف", null));
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        refreshShakeCard();
    }

    // ───────────────────────── فهرست ─────────────────────────

    private final class NotesAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return notes.size();
        }

        @Override
        public Object getItem(int i) {
            return notes.get(i);
        }

        @Override
        public long getItemId(int i) {
            return notes.get(i).id;
        }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            Note n = notes.get(pos);
            Context c = MainActivity.this;
            LinearLayout card = Ui.card(c);
            card.setBackground(Ui.ripple(Ui.rect(c, R.color.card, 18)));
            TextView body = Ui.text(c, Fa.snippet(n.body, 400), 15.5f, R.color.text, false);
            body.setMaxLines(4);
            card.addView(body);

            LinearLayout meta = Ui.hbox(c);
            TextView stamp = Ui.text(c, Fa.stamp(n.created), 12, R.color.text2, false);
            meta.addView(stamp, Ui.weight(c, 0, 0, 0, 0));
            if (n.alarmAt > 0) {
                long now = System.currentTimeMillis();
                boolean fired = n.alarmDone || n.alarmAt < now;
                TextView chip = Ui.text(c, fired ? "⏰ زنگ زد" : "⏰ " + Fa.when(n.alarmAt, now), 12, fired ? R.color.text2 : R.color.accent, true);
                chip.setBackground(Ui.rect(c, fired ? R.color.divider : R.color.accent_soft, 10));
                chip.setPadding(Ui.dp(c, 8), Ui.dp(c, 3), Ui.dp(c, 8), Ui.dp(c, 3));
                meta.addView(chip, Ui.wrap(c, 0, 0, 0, 0));
            }
            card.addView(meta, Ui.match(c, 0, 10, 0, 0));

            FrameLayout wrap = new FrameLayout(c);
            wrap.setPadding(0, 0, 0, Ui.dp(c, 10));
            wrap.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            Ui.rtl(wrap);
            return wrap;
        }
    }
}
