package com.zaid.vdl;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

import java.util.List;

public class DownloadService extends Service {
    private static final int NOTIF_ID = 1001;
    private static DownloadService inst;

    public static void start(Context c) {
        try {
            Intent i = new Intent(c, DownloadService.class);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception ignored) {
        }
    }

    public static void maybeStop() {
        DownloadService s = inst;
        if (s == null) return;
        if (Db.get() == null) return;
        List<DownloadItem> act = Db.get().active();
        boolean working = false;
        for (DownloadItem it : act) {
            if (it.status == DownloadItem.RUNNING || it.status == DownloadItem.QUEUED) working = true;
        }
        if (!working) {
            s.stopForeground(true);
            s.stopSelf();
        }
    }

    public static void updateStatus() {
        DownloadService s = inst;
        if (s == null) return;
        try {
            List<DownloadItem> act = Db.get().active();
            if (act.isEmpty()) {
                s.stopForeground(true);
                s.stopSelf();
                return;
            }
            int n = 0;
            long done = 0;
            long total = 0;
            String current = "جارٍ التحميل";
            for (DownloadItem it : act) {
                if (it.status == DownloadItem.RUNNING || it.status == DownloadItem.QUEUED) {
                    n++;
                    if (it.status == DownloadItem.RUNNING) current = it.title;
                    done += it.done;
                    total += it.total;
                }
            }
            if (n == 0) {
                s.notify("التحميلات متوقفة", "اضغط للاستئناف", 0, true);
                return;
            }
            int pct = total > 0 ? (int) (done * 100 / total) : 0;
            s.notify(current, n + " قيد التحميل • " + pct + "%", pct, total <= 0);
        } catch (Exception ignored) {
        }
    }

    private void notify(String title, String text, int pct, boolean indeterminate) {
        try {
            startForeground(NOTIF_ID, Notifications.progress(this, title, text, pct, indeterminate));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        Notifications.createChannels(this);
        notify("محمّل الفيديوهات", "جارٍ التحضير…", 0, true);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        DownloadManagerX.get().pump();
        updateStatus();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        inst = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
