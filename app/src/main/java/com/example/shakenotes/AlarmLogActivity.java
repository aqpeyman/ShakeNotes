package com.example.shakenotes;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** دیتابیس همه‌ی زمان‌های هشدار (در انتظار، زنگ‌خورده، از دست رفته، لغوشده، انجام‌شده) با فیلتر و ترتیب. */
public final class AlarmLogActivity extends Activity {

    private static final String[] STATE_NAMES = {"همه", "در انتظار", "زنگ زده", "از دست رفته", "لغو شده", "انجام شد"};
    private static final int[] STATE_VALUES = {-1, NoteStore.LOG_PENDING, NoteStore.LOG_FIRED,
            NoteStore.LOG_MISSED, NoteStore.LOG_CANCELLED, NoteStore.LOG_COMPLETED};
    private static final String[] SORT_NAMES = {"جدیدترین زمان", "قدیمی‌ترین زمان"};

    private Prefs prefs;
    private int fState;
    private int fKind;
    private int fSort;

    private TextView btnState;
    private TextView btnKind;
    private TextView btnSort;
    private TextView count;
    private TextView empty;
    private ListView list;
    private final List<NoteStore.LogRow> rows = new ArrayList<>();
    /** ردیف‌های نمایشی: LogRow یا عنوان بخش (String) */
    private final java.util.List<Object> shown = new ArrayList<>();
    private LogAdapter adapter;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = Prefs.of(this);
        fState = Math.max(0, Math.min(STATE_NAMES.length - 1, prefs.getInt("l_state", 0)));
        fKind = Math.max(0, Math.min(MainActivity.KIND_NAMES.length - 1, prefs.getInt("l_kind", 0)));
        fSort = Math.max(0, Math.min(1, prefs.getInt("l_sort", 0)));

        LinearLayout root = Ui.vbox(this);
        Ui.rtl(root);
        root.setBackgroundColor(getColor(R.color.bg));
        root.addView(Ui.header(this, "همه‌ی هشدارها", v -> finish(),
                Ui.iconButton(this, "⬇", v -> exportCsv())));

        LinearLayout frow = Ui.hbox(this);
        btnState = filterButton();
        btnState.setOnClickListener(v -> Ui.show(Ui.dialog(this).setTitle("وضعیت")
                .setSingleChoiceItems(STATE_NAMES, fState, (d, w) -> {
                    fState = w;
                    prefs.putInt("l_state", w);
                    d.dismiss();
                    reload();
                })));
        btnKind = filterButton();
        btnKind.setOnClickListener(v -> Ui.show(Ui.dialog(this).setTitle("نوع")
                .setSingleChoiceItems(MainActivity.KIND_NAMES, fKind, (d, w) -> {
                    fKind = w;
                    prefs.putInt("l_kind", w);
                    d.dismiss();
                    reload();
                })));
        btnSort = filterButton();
        btnSort.setOnClickListener(v -> Ui.show(Ui.dialog(this).setTitle("ترتیب")
                .setSingleChoiceItems(SORT_NAMES, fSort, (d, w) -> {
                    fSort = w;
                    prefs.putInt("l_sort", w);
                    d.dismiss();
                    reload();
                })));
        frow.addView(btnState, Ui.weight(this, 0, 0, 4, 0));
        frow.addView(btnKind, Ui.weight(this, 0, 0, 4, 0));
        frow.addView(btnSort, Ui.weight(this, 0, 0, 0, 0));
        root.addView(frow, Ui.match(this, 12, 4, 12, 2));

        count = Ui.text(this, "", 12, R.color.text2, false);
        root.addView(count, Ui.match(this, 16, 2, 16, 2));

        list = new ListView(this);
        list.setDivider(new ColorDrawable(getColor(R.color.divider)));
        list.setDividerHeight(1);
        list.setHeaderDividersEnabled(false);
        list.setFooterDividersEnabled(false);
        list.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 16));
        list.setClipToPadding(false);
        list.setSelector(android.R.color.transparent);
        adapter = new LogAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            if (!(shown.get(pos) instanceof NoteStore.LogRow)) return;
            NoteStore.LogRow r = (NoteStore.LogRow) shown.get(pos);
            if (NoteStore.get(this).get(r.noteId) != null) {
                startActivity(new Intent(this, NoteEditorActivity.class).putExtra(NoteEditorActivity.EXTRA_ID, r.noteId));
            } else {
                Ui.toast(this, "این مورد حذف شده است");
            }
        });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        empty = Ui.text(this, "هنوز هشداری ثبت نشده است.", 15, R.color.text2, false);
        empty.setGravity(Gravity.CENTER);
        empty.setVisibility(View.GONE);
        root.addView(empty, Ui.match(this, 24, 24, 24, 24));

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

    @Override
    protected void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        rows.clear();
        rows.addAll(NoteStore.get(this).queryLog(null, STATE_VALUES[fState], MainActivity.KIND_VALUES[fKind], fSort == 1));
        shown.clear();
        java.util.List<NoteStore.LogRow> open = new ArrayList<>();
        java.util.List<NoteStore.LogRow> fin = new ArrayList<>();
        for (NoteStore.LogRow r : rows) {
            if (r.state == NoteStore.LOG_COMPLETED) fin.add(r);
            else open.add(r);
        }
        if (!open.isEmpty()) {
            shown.add("انجام‌نشده (" + Fa.digits(open.size()) + ")");
            shown.addAll(open);
        }
        if (!fin.isEmpty()) {
            shown.add("انجام‌شده (" + Fa.digits(fin.size()) + ")");
            shown.addAll(fin);
        }
        adapter.notifyDataSetChanged();
        btnState.setText(STATE_NAMES[fState] + " ▾");
        btnKind.setText("نوع: " + MainActivity.KIND_NAMES[fKind] + " ▾");
        btnSort.setText(SORT_NAMES[fSort] + " ▾");
        count.setText(Fa.digits(rows.size()) + " زمان");
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private static String stateName(int s) {
        switch (s) {
            case NoteStore.LOG_PENDING:
                return "در انتظار";
            case NoteStore.LOG_FIRED:
                return "زنگ زد";
            case NoteStore.LOG_MISSED:
                return "از دست رفت";
            case NoteStore.LOG_CANCELLED:
                return "لغو شد";
            case NoteStore.LOG_COMPLETED:
                return "انجام شد";
            default:
                return "";
        }
    }

    private static int stateColor(int s) {
        switch (s) {
            case NoteStore.LOG_PENDING:
                return R.color.accent;
            case NoteStore.LOG_FIRED:
            case NoteStore.LOG_COMPLETED:
                return R.color.success;
            case NoteStore.LOG_MISSED:
                return R.color.danger;
            default:
                return R.color.text2;
        }
    }

    // ───────────────────────── خروجی CSV ─────────────────────────

    private static String q(String s) {
        return "\"" + (s == null ? "" : s.replace("\"", "\"\"").replace("\n", " ")) + "\"";
    }

    private static String iso(long ms) {
        if (ms <= 0) return "";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date(ms));
    }

    private static String jal(long ms) {
        return ms <= 0 ? "" : Fa.dateShort(ms) + " " + Fa.time(ms);
    }

    private void exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("# items\n");
        sb.append("id,kind,text,created,due_or_alarm,due_jalali,rings,repeat,done,done_at\n");
        for (Note n : NoteStore.get(this).all()) {
            sb.append(n.id).append(',').append(q(TaskParser.kindName(n.kind))).append(',').append(q(n.body)).append(',')
                    .append(iso(n.created)).append(',').append(iso(n.alarmAt)).append(',').append(q(jal(n.alarmAt))).append(',')
                    .append(n.alarmOn ? 1 : 0).append(',').append(q(n.isRepeating() ? Repeat.describe(n.repType, n.repInterval, n.repDays) : ""))
                    .append(',').append(n.done ? 1 : 0).append(',').append(iso(n.doneAt)).append('\n');
        }
        sb.append("\n# alarm_times\n");
        sb.append("note_id,kind,title,time,time_jalali,state,fired_at\n");
        for (NoteStore.LogRow r : NoteStore.get(this).queryLog(null, -1, -1, true)) {
            sb.append(r.noteId).append(',').append(q(TaskParser.kindName(r.kind))).append(',').append(q(r.title)).append(',')
                    .append(iso(r.at)).append(',').append(q(jal(r.at))).append(',').append(q(stateName(r.state))).append(',')
                    .append(iso(r.firedAt)).append('\n');
        }
        Intent s = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "ShakeNotes export")
                .putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(s, "خروجی CSV (کارها و زمان‌های هشدار)"));
    }

    // ───────────────────────── فهرست ─────────────────────────

    private final class LogAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public boolean isEnabled(int i) {
            return shown.get(i) instanceof NoteStore.LogRow;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int i) {
            return shown.get(i) instanceof NoteStore.LogRow ? 0 : 1;
        }

        @Override
        public Object getItem(int i) {
            return shown.get(i);
        }

        @Override
        public long getItemId(int i) {
            Object o = shown.get(i);
            return o instanceof NoteStore.LogRow ? ((NoteStore.LogRow) o).id : -1 - i;
        }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            AlarmLogActivity c = AlarmLogActivity.this;
            if (!(shown.get(pos) instanceof NoteStore.LogRow)) {
                boolean fin = ((String) shown.get(pos)).startsWith("انجام‌شده");
                TextView h = Ui.text(c, (String) shown.get(pos), 13, fin ? R.color.success : R.color.accent, true);
                h.setPadding(Ui.dp(c, 10), Ui.dp(c, 12), Ui.dp(c, 10), Ui.dp(c, 4));
                return h;
            }
            NoteStore.LogRow r = (NoteStore.LogRow) shown.get(pos);
            LinearLayout row = Ui.hbox(c);
            Ui.rtl(row);
            row.setPadding(Ui.dp(c, 8), Ui.dp(c, 6), Ui.dp(c, 8), Ui.dp(c, 6));

            LinearLayout col = Ui.vbox(c);
            TextView t = Ui.text(c, r.title, 14.5f, R.color.text, false);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(t);
            String when = Fa.date(r.at) + " · " + Fa.time(r.at);
            if (r.kind > 0) when = TaskParser.kindName(r.kind) + "  ·  " + when;
            TextView m = Ui.text(c, when, 11.5f, R.color.text2, false);
            m.setSingleLine(true);
            m.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(m);
            row.addView(col, Ui.weight(c, 0, 0, 6, 0));

            TextView st = Ui.text(c, stateName(r.state), 11.5f, stateColor(r.state), true);
            st.setGravity(Gravity.CENTER);
            st.setPadding(Ui.dp(c, 8), Ui.dp(c, 3), Ui.dp(c, 8), Ui.dp(c, 3));
            st.setBackground(Ui.rect(c, R.color.divider, 10));
            row.addView(st, Ui.wrap(c, 0, 0, 0, 0));
            return row;
        }
    }
}
