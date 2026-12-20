package com.zaid.vdl;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import android.view.Surface;

import java.io.File;

public class PlaybackService extends Service implements MediaPlayer.OnPreparedListener,
        MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {

    public interface Listener { void onPlaybackChanged(); }

    private static final int NOTIF_ID = 2002;
    private static PlaybackService inst;

    private MediaPlayer mp;
    private Surface surface;
    private String[] paths = new String[0];
    private long[] ids = new long[0];
    private int index;
    private long pendingSeek = -1;
    private float speed = 1f;
    private boolean prepared;
    private String error = "";
    private Listener listener;

    public static PlaybackService get() { return inst; }

    public static void start(Context c, String[] paths, long[] ids, int index, long startMs) {
        Intent i = new Intent(c, PlaybackService.class);
        i.putExtra("paths", paths);
        i.putExtra("ids", ids);
        i.putExtra("index", index);
        i.putExtra("pos", startMs);
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
        else c.startService(i);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        inst = this;
        Notifications.createChannels(this);
        startForeground(NOTIF_ID, Notifications.playbackNote(this, "مشغل الفيديو", false));
        mp = new MediaPlayer();
        mp.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                .build());
        mp.setOnPreparedListener(this);
        mp.setOnCompletionListener(this);
        mp.setOnErrorListener(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.hasExtra("paths")) {
            paths = intent.getStringArrayExtra("paths");
            ids = intent.getLongArrayExtra("ids");
            index = intent.getIntExtra("index", 0);
            pendingSeek = intent.getLongExtra("pos", -1);
            if (paths == null) paths = new String[0];
            if (ids == null) ids = new long[0];
            open(index);
        }
        return START_NOT_STICKY;
    }

    public void setListener(Listener l) { listener = l; }

    public void setSurface(Surface s) {
        surface = s;
        if (mp != null) mp.setSurface(s);
        notifyChanged();
    }

    private void notifyChanged() {
        if (listener != null) {
            android.os.Handler h = new android.os.Handler(getMainLooper());
            h.post(new Runnable() {
                @Override public void run() {
                    if (listener != null) listener.onPlaybackChanged();
                }
            });
        }
    }

    private void open(int i) {
        if (i < 0 || i >= paths.length) return;
        index = i;
        prepared = false;
        try {
            mp.reset();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build());
            mp.setDataSource(paths[i]);
            if (surface != null) mp.setSurface(surface);
            mp.prepareAsync();
            startForeground(NOTIF_ID, Notifications.playbackNote(this, title(), false));
        } catch (Exception e) {
            error = "تعذّر تشغيل الملف";
            notifyChanged();
        }
    }

    @Override
    public void onPrepared(MediaPlayer m) {
        prepared = true;
        if (pendingSeek > 0) {
            m.seekTo((int) pendingSeek);
            pendingSeek = -1;
        }
        applySpeed();
        m.start();
        updateNotif(true);
        notifyChanged();
    }

    private void applySpeed() {
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                MediaPlayer p = mp;
                android.media.PlaybackParams pp = p.getPlaybackParams();
                pp.setSpeed(speed);
                p.setPlaybackParams(pp);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onCompletion(MediaPlayer m) {
        if (index + 1 < paths.length) {
            open(index + 1);
        } else {
            updateNotif(false);
            notifyChanged();
        }
    }

    @Override
    public boolean onError(MediaPlayer m, int what, int extra) {
        error = "تعذّر تشغيل هذا الملف";
        notifyChanged();
        return true;
    }

    public String title() {
        if (index >= 0 && index < ids.length) {
            DownloadItem it = Db.get().get(ids[index]);
            if (it != null && !it.title.isEmpty()) return it.title;
        }
        return "فيديو";
    }

    public void toggle() {
        if (!prepared) return;
        if (mp.isPlaying()) {
            mp.pause();
            updateNotif(false);
        } else {
            mp.start();
            updateNotif(true);
        }
        notifyChanged();
    }

    public void play() { if (prepared && !mp.isPlaying()) { mp.start(); updateNotif(true); notifyChanged(); } }
    public void pause() { if (prepared && mp.isPlaying()) { mp.pause(); updateNotif(false); notifyChanged(); } }

    public boolean isPlaying() { try { return prepared && mp.isPlaying(); } catch (Exception e) { return false; } }

    public long position() { try { return prepared ? mp.getCurrentPosition() : 0; } catch (Exception e) { return 0; } }

    public long duration() { try { return prepared ? mp.getDuration() : 0; } catch (Exception e) { return 0; } }

    public void seekTo(long ms) {
        if (prepared) {
            mp.seekTo((int) Math.max(0, ms));
            notifyChanged();
        }
    }

    public void setSpeed(float f) {
        speed = f;
        applySpeed();
        notifyChanged();
    }

    public float speed() { return speed; }

    public void next() {
        if (index + 1 < paths.length) open(index + 1);
        notifyChanged();
    }

    public void prev() {
        if (index > 0) open(index - 1);
        notifyChanged();
    }

    public int index() { return index; }
    public int count() { return paths.length; }
    public String error() { return error; }
    public boolean isPrepared() { return prepared; }

    public String currentPath() {
        return index >= 0 && index < paths.length ? paths[index] : "";
    }

    public long currentId() {
        return index >= 0 && index < ids.length ? ids[index] : 0;
    }

    private void updateNotif(boolean playing) {
        try {
            startForeground(NOTIF_ID, Notifications.playbackNote(this, title(), playing));
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onDestroy() {
        try { if (mp != null) { mp.release(); mp = null; } } catch (Exception ignored) { }
        inst = null;
        super.onDestroy();
    }

    public class LocalBinder extends android.os.Binder {
        public PlaybackService service() { return PlaybackService.this; }
    }

    private final LocalBinder binder = new LocalBinder();

    @Override
    public IBinder onBind(Intent intent) { return binder; }
}
