package com.zaid.vdl;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.File;

public class PlayerActivity extends Activity implements PlaybackService.Listener {

    private SurfaceView surfaceView;
    private View controls;
    private ImageView play, fav;
    private SeekBar seek;
    private TextView pos, dur, title, speedBtn;
    private View buffering;
    private PlaybackService svc;
    private boolean bound;
    private boolean dragging;
    private boolean controlsVisible = true;
    private final Handler h = new Handler(Looper.getMainLooper());
    private String[] paths;
    private long[] ids;
    private int startIndex;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            svc = ((PlaybackService.LocalBinder) binder).service();
            svc.setListener(PlayerActivity.this);
            if (surfaceView.getHolder().getSurface() != null) {
                svc.setSurface(surfaceView.getHolder().getSurface());
            }
            refresh();
        }

        @Override public void onServiceDisconnected(ComponentName name) {
            svc = null;
        }
    };

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (svc != null && !dragging) {
                long p = svc.position();
                long d = svc.duration();
                seek.setMax(1000);
                seek.setProgress(d > 0 ? (int) (p * 1000 / d) : 0);
                pos.setText(Utils.duration(p));
                dur.setText(Utils.duration(d));
                play.setImageResource(svc.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
                buffering.setVisibility(svc.isPrepared() ? View.GONE : View.VISIBLE);
                title.setText(svc.title());
            }
            h.postDelayed(this, 400);
        }
    };

    private final Runnable hideControls = new Runnable() {
        @Override public void run() { showControls(false); }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_player);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUi();

        surfaceView = findViewById(R.id.surface);
        controls = findViewById(R.id.controls);
        play = findViewById(R.id.pPlay);
        fav = findViewById(R.id.pFav);
        seek = findViewById(R.id.pSeek);
        pos = findViewById(R.id.pPos);
        dur = findViewById(R.id.pDur);
        title = findViewById(R.id.pTitle);
        speedBtn = findViewById(R.id.pSpeed);
        buffering = findViewById(R.id.buffering);

        paths = getIntent().getStringArrayExtra("paths");
        ids = getIntent().getLongArrayExtra("ids");
        startIndex = getIntent().getIntExtra("index", 0);
        long startPos = getIntent().getLongExtra("pos", 0);

        if (paths == null || paths.length == 0) {
            finish();
            return;
        }

        surfaceView.getHolder().addCallback(new SurfaceHolder.Callback() {
            @Override public void surfaceCreated(SurfaceHolder holder) {
                if (svc != null) svc.setSurface(holder.getSurface());
            }
            @Override public void surfaceChanged(SurfaceHolder holder, int f, int w, int hh) {
                if (svc != null) svc.setSurface(holder.getSurface());
            }
            @Override public void surfaceDestroyed(SurfaceHolder holder) {
                if (svc != null) svc.setSurface(null);
            }
        });

        PlaybackService.start(this, paths, ids, startIndex, startPos);
        Intent i = new Intent(this, PlaybackService.class);
        bound = bindService(i, conn, Context.BIND_AUTO_CREATE);

        findViewById(R.id.pBack).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        play.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (svc != null) { svc.toggle(); refresh(); } }
        });
        findViewById(R.id.pFwd10).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (svc != null) svc.seekTo(svc.position() + 10000); }
        });
        findViewById(R.id.pBack10).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (svc != null) svc.seekTo(Math.max(0, svc.position() - 10000)); }
        });
        findViewById(R.id.pNext).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (svc != null) { savePos(); svc.next(); refresh(); } }
        });
        findViewById(R.id.pPrev).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (svc != null) { savePos(); svc.prev(); refresh(); } }
        });
        findViewById(R.id.pFull).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggleOrientation(); }
        });
        speedBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSpeed(); }
        });
        fav.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (svc == null) return;
                DownloadItem it = Db.get().get(svc.currentId());
                if (it == null) return;
                Db.get().setFav(it.id, it.fav == 1 ? 0 : 1);
                updateFav();
            }
        });

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser && svc != null) {
                    long d = svc.duration();
                    pos.setText(Utils.duration(d * progress / 1000));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { dragging = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                dragging = false;
                if (svc != null) svc.seekTo(svc.duration() * sb.getProgress() / 1000);
            }
        });

        controls.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showControls(!controlsVisible); }
        });
        surfaceView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showControls(!controlsVisible); }
        });
    }

    private void toggleOrientation() {
        if (getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        }
    }

    private void showSpeed() {
        final float[] speeds = {0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f};
        String[] labels = {"0.5x", "0.75x", "1x", "1.25x", "1.5x", "1.75x", "2x"};
        new android.app.AlertDialog.Builder(this)
                .setTitle("سرعة التشغيل")
                .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int which) {
                        if (svc != null) svc.setSpeed(speeds[which]);
                        speedBtn.setText(labels[which]);
                    }
                }).show();
    }

    private void updateFav() {
        if (svc == null) return;
        DownloadItem it = Db.get().get(svc.currentId());
        fav.setImageResource(R.drawable.ic_star);
        fav.setAlpha(it != null && it.fav == 1 ? 1f : 0.45f);
    }

    private void refresh() {
        if (svc == null) return;
        title.setText(svc.title());
        updateFav();
        play.setImageResource(svc.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
    }

    private void showControls(boolean show) {
        controlsVisible = show;
        controls.animate().alpha(show ? 1f : 0f).setDuration(180).start();
        controls.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            h.removeCallbacks(hideControls);
            h.postDelayed(hideControls, 4000);
        }
    }

    private void savePos() {
        if (svc != null) {
            long id = svc.currentId();
            long p = svc.position();
            if (id > 0 && p > 0) Db.get().setPos(id, p);
        }
    }

    @Override
    public void onPlaybackChanged() {
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        h.post(ticker);
        showControls(true);
        hideSystemUi();
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(ticker);
        savePos();
    }

    @Override
    protected void onDestroy() {
        savePos();
        try {
            if (svc != null && !svc.isPlaying()) {
                stopService(new Intent(this, PlaybackService.class));
            }
        } catch (Exception ignored) {
        }
        if (bound) {
            try { unbindService(conn); } catch (Exception ignored) { }
            bound = false;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        savePos();
        super.onBackPressed();
    }

    private void hideSystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
    }
}
