package com.example.shakenotes;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)) return;
        Notifs.ensureChannels(c);
        AlarmScheduler.rescheduleAll(c);
        Prefs p = Prefs.of(c);
        if (p.serviceEnabled() && p.startOnBoot()) {
            ShakeService.start(c);
        }
    }
}
