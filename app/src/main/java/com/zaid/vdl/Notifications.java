package com.zaid.vdl;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class Notifications {
    public static final String CH_DOWNLOADS = "downloads";
    public static final String CH_PLAYBACK = "playback";
    public static final String CH_GENERAL = "general";

    public static void createChannels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        NotificationChannel d = new NotificationChannel(CH_DOWNLOADS, "التحميلات", NotificationManager.IMPORTANCE_LOW);
        d.setDescription("تقدم التحميل في الخلفية");
        nm.createNotificationChannel(d);
        NotificationChannel p = new NotificationChannel(CH_PLAYBACK, "التشغيل", NotificationManager.IMPORTANCE_LOW);
        p.setDescription("تشغيل الصوت في الخلفية");
        nm.createNotificationChannel(p);
        NotificationChannel g = new NotificationChannel(CH_GENERAL, "تنبيهات عامة", NotificationManager.IMPORTANCE_DEFAULT);
        nm.createNotificationChannel(g);
    }

    public static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(c, 0, i, flags);
    }

    public static Notification progress(Context c, String title, String text, int pct, boolean indeterminate) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CH_DOWNLOADS)
                : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(openApp(c));
        if (indeterminate) b.setProgress(0, 0, true);
        else b.setProgress(100, Math.max(0, Math.min(100, pct)), false);
        return b.build();
    }

    public static void done(Context c, String title) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CH_GENERAL)
                : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("اكتمل التحميل")
                .setContentText(title)
                .setAutoCancel(true)
                .setContentIntent(openApp(c));
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify((int) (System.currentTimeMillis() % 100000), b.build());
    }

    public static Notification playbackNote(Context c, String title, boolean playing) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CH_PLAYBACK)
                : new Notification.Builder(c);
        b.setSmallIcon(playing ? android.R.drawable.ic_media_play : android.R.drawable.ic_media_pause)
                .setContentTitle(title)
                .setContentText(playing ? "جارٍ التشغيل في الخلفية" : "متوقف مؤقتاً")
                .setOngoing(true)
                .setContentIntent(openApp(c));
        return b.build();
    }

    public static void playback(Context c, String title, boolean playing) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CH_PLAYBACK)
                : new Notification.Builder(c);
        b.setSmallIcon(playing ? android.R.drawable.ic_media_play : android.R.drawable.ic_media_pause)
                .setContentTitle(title)
                .setContentText(playing ? "جارٍ التشغيل" : "متوقف مؤقتاً")
                .setOngoing(true)
                .setContentIntent(openApp(c));
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(2002, b.build());
    }
}
