package com.zaid.vdl;

import android.app.Application;
import android.content.Context;

public class App extends Application {
    private static App instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        Prefs.init(this);
        Db.init(this);
        Notifications.createChannels(this);
        DownloadManagerX.get().init(this);
    }

    public static Context ctx() {
        return instance == null ? null : instance.getApplicationContext();
    }
}
