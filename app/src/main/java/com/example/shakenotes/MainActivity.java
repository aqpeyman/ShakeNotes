package com.example.shakenotes;

import android.Manifest;
import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** صفحه‌ی اصلی: کلید تکان، افزودن سریع، فیلتر و ترتیب، فهرست فشرده‌ی یادداشت‌ها و کارها. */
public final class MainActivity extends Activity {

    private static final int RC_NOTIF = 7;

    static final String[] KIND_NAMES = {"همه", "یادداشت", "کار", "قرار", "رویداد"};
    static final int[] KIND_VALUES = {-1, 0, 1, 2, 3};
    static final String[] STATUS_NAMES = {"همه", "انجام‌نشده", "انجام‌شده", "دارای هشدار", "بدون زمان",
            "تکرارشونده", "موعد امروز", "عقب‌افتاده"};
    static final String[] SORT_NAMES = {"جدیدترین", "قدیمی‌ترین", "نزدیک‌ترین موعد", "دورترین موعد",
            "الفبایی", "نوع", "آخرین ویرایش"};

    private Prefs prefs;
    private Switch shakeSwitch;
    private TextView tvShakeState;
    private TextView banner;
    private TextView empty;
    private EditText search;
    private EditText quick;
    private TextView btnKind;
    private TextView btnStatus;
    private TextView btnSort;
    private ListView listView;
    private final List<Note> notes = new ArrayList<>();
    /** ردیف‌های نمایش‌داده‌شده: Note یا عنوان بخش (SectionHeader) */
    private final List<Object> rows = new ArrayList<>();
    private boolean doneCollapsed;

    private static final class SectionHeader {
        final String title;
        final boolean done;
        final int count;

        SectionHeader(String title, boolean done, int count) {
            this.title = title;
            this.done = done;
            this.count = count;
        }
    }
    private NotesAdapter adapter;
    private boolean updatingSwitch;

    private int fKind;
    private int fStatus;
    private int fSort;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = Prefs.of(this);
        doneCollapsed = prefs.getInt("done_collapsed", 0) == 1;
        fKind = Math.max(0, Math.min(KIND_NAMES.length - 1, prefs.getInt("f_kind", 0)));
        fStatus = Math.max(0, Math.min(STATUS_NAMES.length - 1, prefs.getInt("f_status", 0)));
        fSort = Math.max(0, Math.min(SORT_NAMES.length - 1, prefs.getInt("f_sort", 0)));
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
                Ui.iconButton(this, "🔍", v -> toggleSearch()),
                Ui.iconButton(this, "＋", v -> newItemMenu()),
                Ui.iconButton(this, "⏰", v -> startActivity(new Intent(this, AlarmLogActivity.class))),
                Ui.iconButton(this, "⚙", v -> startActivity(new Intent(this, SettingsActivity.class)))));

        // کلید تکان (فشرده)
        LinearLayout card = Ui.vbox(this);
        card.setBackground(Ui.rect(this, R.color.card, 14));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 2), Ui.dp(this, 14), Ui.dp(this, 2));
        LinearLayout row = Ui.switchRow(this, "تکان دادن گوشی", null, false, (btn, checked) -> {
            if (!updatingSwitch) onShakeToggled(checked);
        });
        shakeSwitch = (Switch) row.getTag();
        LinearLayout tx = (LinearLayout) row.getChildAt(0);
        tvShakeState = Ui.text(this, "", 12, R.color.text2, false);
        tx.addView(tvShakeState, Ui.wrap(this, 0, 1, 0, 0));
        card.addView(row);
        col.addView(card, Ui.match(this, 12, 4, 12, 0));

        banner = Ui.text(this, "", 13, R.color.warn, true);
        banner.setBackground(Ui.rect(this, R.color.warn_soft, 12));
        int bp = Ui.dp(this, 10);
        banner.setPadding(bp, bp, bp, bp);
        banner.setOnClickListener(v -> startActivity(new Intent(this, SetupActivity.class)));
        banner.setVisibility(View.GONE);
        col.addView(banner, Ui.match(this, 12, 6, 12, 0));

        // افزودن سریع کار
        LinearLayout qrow = Ui.hbox(this);
        quick = Ui.edit(this, "افزودن سریع کار… (مثلاً فردا ساعت ۸ جلسه هشدار)");
        quick.setSingleLine(true);
        quick.setTextSize(14.5f);
        quick.setImeOptions(EditorInfo.IME_ACTION_DONE);
        quick.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        quick.setBackground(Ui.rect(this, R.color.card, 12));
        quick.setOnEditorActionListener((v, actionId, ev) -> {
            quickAdd();
            return true;
        });
        TextView add = Ui.button(this, "＋", Ui.FILLED);
        add.setOnClickListener(v -> quickAdd());
        qrow.addView(quick, Ui.weight(this, 0, 0, 6, 0));
        qrow.addView(add, Ui.wrap(this, 0, 0, 0, 0));
        col.addView(qrow, Ui.match(this, 12, 6, 12, 0));

        search = Ui.edit(this, "جستجو در یادداشت‌ها و کارها…");
        search.setSingleLine(true);
        search.setTextSize(14.5f);
        search.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        search.setBackground(Ui.rect(this, R.color.card, 12));
        search.setVisibility(View.GONE);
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
        col.addView(search, Ui.match(this, 12, 6, 12, 0));

        // فیلتر و ترتیب
        LinearLayout frow = Ui.hbox(this);
        btnKind = filterButton();
        btnKind.setOnClickListener(v -> pickKind());
        btnStatus = filterButton();
        btnStatus.setOnClickListener(v -> pickStatus());
        btnSort = filterButton();
        btnSort.setOnClickListener(v -> pickSort());
        frow.addView(btnKind, Ui.weight(this, 0, 0, 4, 0));
        frow.addView(btnStatus, Ui.weight(this, 0, 0, 4, 0));
        frow.addView(btnSort, Ui.weight(this, 0, 0, 0, 0));
        col.addView(frow, Ui.match(this, 12, 6, 12, 2));

        listView = new ListView(this);
        listView.setDivider(new ColorDrawable(getColor(R.color.divider)));
        listView.setDividerHeight(1);
        listView.setHeaderDividersEnabled(false);
        listView.setFooterDividersEnabled(false);
        listView.setClipToPadding(false);
        listView.setPadding(Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 96));
        listView.setSelector(android.R.color.transparent);
        adapter = new NotesAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((p, v, pos, id) -> {
            Object it = rows.get(pos);
            if (it instanceof SectionHeader) {
                if (((SectionHeader) it).done) {
                    doneCollapsed = !doneCollapsed;
                    prefs.putInt("done_collapsed", doneCollapsed ? 1 : 0);
                    reload();
                }
                return;
            }
            Intent i = new Intent(this, NoteEditorActivity.class).putExtra(NoteEditorActivity.EXTRA_ID, ((Note) it).id);
            startActivity(i);
        });
        listView.setOnItemLongClickListener((p, v, pos, id) -> {
            Object it = rows.get(pos);
            if (it instanceof Note) showMenu((Note) it);
            return true;
        });
        col.addView(listView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        empty = Ui.text(this, "", 15, R.color.text2, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        elp.setMargins(Ui.dp(this, 32), Ui.dp(this, 120), Ui.dp(this, 32), 0);
        root.addView(empty, elp);

        TextView fab = Ui.text(this, "🎙", 28, R.color.on_accent, false);
        fab.setGravity(Gravity.CENTER);
        fab.setBackground(Ui.ripple(Ui.oval(this, R.color.accent)));
        fab.setElevation(Ui.dp(this, 6));
        fab.setClickable(true);
        fab.setOnClickListener(v -> startActivity(Notifs.dictateIntent(this, "fab")));
        int fs = Ui.dp(this, 60);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(fs, fs, Gravity.BOTTOM | Gravity.START);
        flp.setMargins(Ui.dp(this, 18), 0, 0, Ui.dp(this, 22));
        root.addView(fab, flp);

        setContentView(root);
    }

    private TextView filterButton() {
        TextView t = Ui.button(this, "", Ui.SOFT);
        t.setTextSize(12.5f);
        t.setPadding(Ui.dp(this, 6), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private void toggleSearch() {
        boolean show = search.getVisibility() != View.VISIBLE;
        search.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            search.requestFocus();
        } else {
            search.setText("");
        }
    }

    // ───────────────────────── افزودن ─────────────────────────

    private void newItemMenu() {
        String[] items = {"یادداشت جدید", "کار جدید", "قرار جدید", "رویداد جدید"};
        Ui.show(Ui.dialog(this).setItems(items, (d, which) ->
                startActivity(new Intent(this, NoteEditorActivity.class).putExtra(NoteEditorActivity.EXTRA_KIND, which))));
    }

    private void quickAdd() {
        String t = quick.getText().toString().trim();
        if (t.isEmpty()) return;
        Saver.Saved s = Saver.save(this, t, true, TaskParser.TASK);
        quick.setText("");
        String msg = TaskParser.kindName(s.kind) + " اضافه شد";
        if (s.alarmAt > 0) msg += " · " + Fa.when(s.alarmAt, System.currentTimeMillis());
        Ui.toast(this, msg);
        reload();
    }

    // ───────────────────────── فیلتر و ترتیب ─────────────────────────

    private void pickKind() {
        Ui.show(Ui.dialog(this).setTitle("نوع").setSingleChoiceItems(KIND_NAMES, fKind, (d, w) -> {
            fKind = w;
            prefs.putInt("f_kind", w);
            d.dismiss();
            reload();
        }));
    }

    private void pickStatus() {
        Ui.show(Ui.dialog(this).setTitle("وضعیت").setSingleChoiceItems(STATUS_NAMES, fStatus, (d, w) -> {
            fStatus = w;
            prefs.putInt("f_status", w);
            d.dismiss();
            reload();
        }));
    }

    private void pickSort() {
        Ui.show(Ui.dialog(this).setTitle("ترتیب").setSingleChoiceItems(SORT_NAMES, fSort, (d, w) -> {
            fSort = w;
            prefs.putInt("f_sort", w);
            d.dismiss();
            reload();
        }));
    }

    // ───────────────────────── چرخه‌ی عمر ─────────────────────────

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
        notes.addAll(NoteStore.get(this).query(q, KIND_VALUES[fKind], fStatus, fSort));
        // جدا کردن «انجام‌نشده» از «انجام‌شده» (یادداشت‌های ساده جزو انجام‌نشده‌ها هستند)
        List<Note> open = new ArrayList<>();
        List<Note> finished = new ArrayList<>();
        for (Note n : notes) {
            if (n.isTask() && n.done) finished.add(n);
            else open.add(n);
        }
        rows.clear();
        if (!open.isEmpty()) {
            rows.add(new SectionHeader("انجام‌نشده", false, open.size()));
            rows.addAll(open);
        }
        if (!finished.isEmpty()) {
            rows.add(new SectionHeader("انجام‌شده", true, finished.size()));
            if (!doneCollapsed) rows.addAll(finished);
        }
        adapter.notifyDataSetChanged();
        btnKind.setText("نوع: " + KIND_NAMES[fKind] + " ▾");
        btnStatus.setText(STATUS_NAMES[fStatus] + " ▾");
        btnSort.setText(SORT_NAMES[fSort] + " ▾");
        boolean none = notes.isEmpty();
        boolean filtered = fKind != 0 || fStatus != 0 || (q != null && !q.trim().isEmpty());
        if (none) {
            empty.setText(filtered ? "موردی با این فیلتر پیدا نشد."
                    : "هنوز چیزی ندارید.\nگوشی را تکان دهید یا دکمه‌ی میکروفون را بزنید و بگویید:\n«کار جدید اضافه کن … هشدار بذار»");
        }
        empty.setVisibility(none ? View.VISIBLE : View.GONE);
    }

    // ───────────────────────── منوی نگه‌داشتن ─────────────────────────

    private void showMenu(final Note n) {
        final List<String> items = new ArrayList<>();
        final List<Integer> ids = new ArrayList<>();
        if (n.isTask()) {
            items.add(n.done ? "برداشتن تیک" : "انجام شد ✓");
            ids.add(0);
        }
        items.add("تغییر نوع…");
        ids.add(1);
        items.add("کپی متن");
        ids.add(2);
        items.add("اشتراک‌گذاری");
        ids.add(3);
        items.add("حذف");
        ids.add(4);
        Ui.show(Ui.dialog(this).setItems(items.toArray(new String[0]), (d, which) -> {
            switch (ids.get(which)) {
                case 0:
                    toggle(n);
                    break;
                case 1:
                    pickKindFor(n);
                    break;
                case 2: {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("note", n.body));
                    Ui.toast(this, "کپی شد");
                    break;
                }
                case 3: {
                    Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, n.body);
                    startActivity(Intent.createChooser(s, "اشتراک‌گذاری"));
                    break;
                }
                default:
                    confirmDelete(n);
                    break;
            }
        }));
    }

    private void pickKindFor(final Note n) {
        String[] names = {"یادداشت", "کار", "قرار", "رویداد"};
        Ui.show(Ui.dialog(this).setTitle("نوع").setSingleChoiceItems(names, n.kind, (d, w) -> {
            NoteStore.get(this).setKind(n.id, w);
            d.dismiss();
            reload();
        }));
    }

    private void confirmDelete(final Note n) {
        Ui.show(Ui.dialog(this).setMessage("حذف شود؟")
                .setPositiveButton("حذف", (d, w) -> {
                    Items.delete(this, n.id);
                    reload();
                })
                .setNegativeButton("انصراف", null));
    }

    private void toggle(Note n) {
        int r = Items.toggleDone(this, n);
        if (r == Items.TICK_NEXT) {
            Note now = NoteStore.get(this).get(n.id);
            Ui.toast(this, "نوبت بعدی: " + (now == null ? "" : Fa.when(now.alarmAt, System.currentTimeMillis())));
        }
        reload();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        refreshShakeCard();
    }

    // ───────────────────────── فهرست (ردیف‌های نازک) ─────────────────────────

    private final class NotesAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public boolean isEnabled(int i) {
            return true;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int i) {
            return rows.get(i) instanceof SectionHeader ? 1 : 0;
        }

        @Override
        public Object getItem(int i) {
            return rows.get(i);
        }

        @Override
        public long getItemId(int i) {
            Object it = rows.get(i);
            return it instanceof Note ? ((Note) it).id : -1 - i;
        }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            Context c = MainActivity.this;
            Object item = rows.get(pos);
            if (item instanceof SectionHeader) {
                SectionHeader h = (SectionHeader) item;
                LinearLayout hr = Ui.hbox(c);
                Ui.rtl(hr);
                hr.setGravity(Gravity.CENTER_VERTICAL);
                hr.setPadding(Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 4));
                String label = (h.done ? (doneCollapsed ? "◂ " : "▾ ") : "") + h.title + " (" + Fa.digits(String.valueOf(h.count)) + ")";
                TextView t = Ui.text(c, label, 13, h.done ? R.color.success : R.color.accent, true);
                hr.addView(t, Ui.weight(c, 0, 0, 0, 0));
                if (h.done) {
                    TextView hint = Ui.text(c, doneCollapsed ? "نمایش" : "پنهان کردن", 11.5f, R.color.text2, false);
                    hr.addView(hint, Ui.wrap(c, 0, 0, 0, 0));
                }
                return hr;
            }
            final Note n = (Note) item;
            long now = System.currentTimeMillis();

            LinearLayout row = Ui.hbox(c);
            Ui.rtl(row);
            row.setPadding(Ui.dp(c, 2), Ui.dp(c, 2), Ui.dp(c, 6), Ui.dp(c, 2));
            row.setMinimumHeight(Ui.dp(c, 40));

            View lead;
            if (n.isTask()) {
                lead = Ui.checkbox(c, n.done, v -> toggle(n));
            } else {
                TextView g = Ui.text(c, "•", 18, R.color.text2, true);
                g.setGravity(Gravity.CENTER);
                g.setMinWidth(Ui.dp(c, 40));
                lead = g;
            }
            row.addView(lead, Ui.wrap(c, 0, 0, 0, 0));

            LinearLayout col = Ui.vbox(c);
            col.setPadding(0, Ui.dp(c, 3), 0, Ui.dp(c, 3));
            TextView title = Ui.text(c, Fa.snippet(n.body, 300), 15, n.done ? R.color.text2 : R.color.text, false);
            title.setMaxLines(2);
            title.setEllipsize(TextUtils.TruncateAt.END);
            if (n.done) title.setPaintFlags(title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            col.addView(title);

            List<String> parts = new ArrayList<>();
            if (n.kind > 0) parts.add(TaskParser.kindName(n.kind));
            boolean overdue = false;
            if (n.alarmAt > 0) {
                overdue = n.isTask() && !n.done && n.alarmAt < now;
                String t = Fa.when(n.alarmAt, now);
                if (n.alarmDone && !n.isRepeating()) t = "زنگ زد · " + t;
                parts.add((overdue ? "⚠ " : n.alarmOn ? "⏰ " : "📅 ") + t);
            }
            if (n.isRepeating()) parts.add("🔁 " + Repeat.describe(n.repType, n.repInterval, n.repDays));
            if (n.alarmAt == 0) parts.add(Fa.dateShort(n.created));
            TextView meta = Ui.text(c, TextUtils.join("  ·  ", parts), 11.5f, overdue ? R.color.danger : R.color.text2, false);
            meta.setSingleLine(true);
            meta.setEllipsize(TextUtils.TruncateAt.END);
            if (!parts.isEmpty()) col.addView(meta);
            row.addView(col, Ui.weight(c, 0, 0, 0, 0));
            return row;
        }
    }
}
