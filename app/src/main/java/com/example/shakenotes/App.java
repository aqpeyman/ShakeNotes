package com.example.shakenotes;

import android.app.Application;

public final class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        Notifs.ensureChannels(this);
    }
}
