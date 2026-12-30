package com.example.shakenotes;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!AlarmScheduler.ACTION_FIRE.equals(i.getAction())) return;
        long id = i.getLongExtra(AlarmScheduler.EXTRA_NOTE_ID, -1);
        if (id < 0) return;
        Intent s = new Intent(c, AlarmService.class)
                .setAction(AlarmService.ACTION_FIRE)
                .putExtra(AlarmScheduler.EXTRA_NOTE_ID, id);
        try {
            c.startForegroundService(s);
        } catch (Exception e) {
            // اگر سرویس شروع نشد، دست‌کم با اعلانِ صدادار هشدار بده.
            NoteStore store = NoteStore.get(c);
            Note n = store.get(id);
            if (n != null && !n.done) {
                Notifs.backupAlarm(c, n);
                Items.onFired(c, n);
            }
        }
    }
}
