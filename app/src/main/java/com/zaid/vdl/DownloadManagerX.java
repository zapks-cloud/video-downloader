package com.zaid.vdl;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DownloadManagerX {
    public static final int CTRL_PAUSE = 1;
    public static final int CTRL_CANCEL = 2;

    private static DownloadManagerX inst;
    private Context ctx;
    private final ExecutorService pool = Executors.newCachedThreadPool();
    private final Set<Long> running = Collections.synchronizedSet(new HashSet<Long>());
    private final Map<Long, Integer> control = new ConcurrentHashMap<>();
    private final Map<Long, Long> speeds = new ConcurrentHashMap<>();
    private final Map<Long, Integer> attempts = new ConcurrentHashMap<>();
    private final CopyOnWriteArrayList<Runnable> listeners = new CopyOnWriteArrayList<>();
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean inited;

    private static class StopException extends Exception {
        final int code;
        StopException(int code) { this.code = code; }
    }

    public static synchronized DownloadManagerX get() {
        if (inst == null) inst = new DownloadManagerX();
        return inst;
    }

    public void init(Context c) {
        if (inited) return;
        inited = true;
        ctx = c.getApplicationContext();
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override public void onReceive(Context cc, Intent i) { onNetwork(); }
        };
        try {
            IntentFilter f = new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION);
            if (Build.VERSION.SDK_INT >= 33) ctx.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED);
            else ctx.registerReceiver(r, f);
        } catch (Exception ignored) {
        }
    }

    public void addListener(Runnable r) { listeners.addIfAbsent(r); }
    public void removeListener(Runnable r) { listeners.remove(r); }

    public void fire() {
        main.post(new Runnable() {
            @Override public void run() {
                for (Runnable r : listeners) {
                    try { r.run(); } catch (Exception ignored) { }
                }
            }
        });
    }

    public long speed(long id) {
        Long s = speeds.get(id);
        return s == null ? 0 : s;
    }

    public boolean isRunning(long id) { return running.contains(id); }

    public File videosDir() {
        File d = new File(ctx.getFilesDir(), "videos");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public File thumbsDir() {
        File d = new File(ctx.getFilesDir(), "thumbs");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public boolean isNetworkAvailable() {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo n = cm.getActiveNetworkInfo();
            return n != null && n.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    public boolean isWifi() {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo n = cm.getActiveNetworkInfo();
            return n != null && n.isConnected() && n.getType() == ConnectivityManager.TYPE_WIFI;
        } catch (Exception e) {
            return false;
        }
    }

    public void onAppStart() {
        // أي عنصر كان يعمل قبل إغلاق التطبيق يعاد إلى قائمة الانتظار
        List<DownloadItem> act = Db.get().query("status=1", null, null, 0);
        for (DownloadItem it : act) Db.get().updateProgress(it.id, it.done, it.total, DownloadItem.QUEUED);
        onNetwork();
    }

    public void onNetwork() {
        if (!isNetworkAvailable()) {
            fire();
            return;
        }
        List<DownloadItem> waiting = Db.get().query("status=6", null, "created ASC", 0);
        for (DownloadItem it : waiting) Db.get().updateProgress(it.id, it.done, it.total, DownloadItem.QUEUED);
        pump();
        fire();
    }

    public void enqueue(DownloadItem it) {
        it.status = DownloadItem.QUEUED;
        if (it.created <= 0) it.created = System.currentTimeMillis();
        long id = Db.get().insert(it);
        it.id = id;
        DownloadService.start(ctx);
        pump();
        fire();
    }

    public void enqueueAll(List<DownloadItem> items) {
        for (DownloadItem it : items) {
            it.status = DownloadItem.QUEUED;
            it.created = System.currentTimeMillis();
            it.id = Db.get().insert(it);
        }
        DownloadService.start(ctx);
        pump();
        fire();
    }

    public void pause(long id) {
        control.put(id, CTRL_PAUSE);
        if (!running.contains(id)) {
            DownloadItem it = Db.get().get(id);
            if (it != null && it.status != DownloadItem.DONE) {
                Db.get().updateProgress(id, it.done, it.total, DownloadItem.PAUSED);
            }
            control.remove(id);
            DownloadService.maybeStop();
        }
        fire();
    }

    public void resume(long id) {
        control.remove(id);
        DownloadItem it = Db.get().get(id);
        if (it != null && it.status != DownloadItem.DONE) {
            Db.get().updateProgress(id, it.done, it.total, DownloadItem.QUEUED);
            attempts.remove(id);
            DownloadService.start(ctx);
            pump();
        }
        fire();
    }

    public void retry(long id) {
        control.remove(id);
        attempts.remove(id);
        DownloadItem it = Db.get().get(id);
        if (it != null) {
            it.error = "";
            Db.get().updateProgress(id, it.done, it.total, DownloadItem.QUEUED);
            DownloadService.start(ctx);
            pump();
        }
        fire();
    }

    public void cancel(long id) {
        control.put(id, CTRL_CANCEL);
        if (!running.contains(id)) {
            DownloadItem it = Db.get().get(id);
            if (it != null) {
                deleteFiles(it);
                Db.get().delete(id);
            }
            control.remove(id);
            DownloadService.maybeStop();
        }
        fire();
    }

    public void pauseAll() {
        List<DownloadItem> act = Db.get().active();
        for (DownloadItem it : act) pause(it.id);
        fire();
    }

    public void resumeAll() {
        List<DownloadItem> act = Db.get().active();
        for (DownloadItem it : act) resume(it.id);
        fire();
    }

    public void deleteFiles(DownloadItem it) {
        try {
            if (it.path != null && !it.path.isEmpty()) new File(it.path).delete();
            if (it.thumb != null && !it.thumb.isEmpty()) new File(it.thumb).delete();
            File part = new File(videosDir(), it.id + ".part");
            if (part.exists()) part.delete();
        } catch (Exception ignored) {
        }
    }

    public synchronized void pump() {
        if (ctx == null) return;
        if (!isNetworkAvailable()) return;
        int slots = Prefs.parallel() - running.size();
        if (slots <= 0) return;
        List<DownloadItem> queue = Db.get().query("status=0", null, "created ASC", slots);
        for (DownloadItem it : queue) {
            if (running.contains(it.id)) continue;
            running.add(it.id);
            final DownloadItem task = it;
            pool.execute(new Runnable() {
                @Override public void run() { runTask(task); }
            });
        }
    }

    private void checkControl(long id) throws StopException {
        Integer c = control.get(id);
        if (c == null) return;
        if (c == CTRL_PAUSE) throw new StopException(CTRL_PAUSE);
        if (c == CTRL_CANCEL) throw new StopException(CTRL_CANCEL);
    }

    private void runTask(DownloadItem it) {
        File part = new File(videosDir(), it.id + ".part");
        boolean ok = false;
        try {
            DownloadItem fresh = Db.get().get(it.id);
            if (fresh == null || fresh.status == DownloadItem.CANCELED) {
                running.remove(it.id);
                return;
            }
            it = fresh;
            final DownloadItem item = it;
            if (item.status != DownloadItem.QUEUED && item.status != DownloadItem.RUNNING) {
                running.remove(it.id);
                pump();
                return;
            }
            if (Prefs.wifiOnly() && !isWifi()) {
                Db.get().updateProgress(it.id, it.done, it.total, DownloadItem.WAITING_WIFI);
                running.remove(it.id);
                fire();
                return;
            }
            Db.get().updateProgress(it.id, it.done, it.total, DownloadItem.RUNNING);
            fire();

            if (item.url.startsWith(Resolver.ENGINE_PREFIX)) {
                engineDownload(item, part);
            } else if (item.url.toLowerCase().contains(".m3u8")) {
                HlsDownloader.download(item, part, new HlsDownloader.Sink() {
                    @Override public void onProgress(long done, long total) {
                        Db.get().updateProgress(item.id, done, total, DownloadItem.RUNNING);
                        DownloadService.updateStatus();
                        fire();
                    }
                    @Override public void check() throws Exception { checkControl(item.id); }
                });
            } else {
                directDownload(item, part);
            }
            checkControl(it.id);

            String ext = LinkParser.extFromUrl(it.url);
            if (it.mime != null && it.mime.contains("webm")) ext = ".webm";
            File target = new File(videosDir(), it.id + "_" + Utils.cleanName(it.title) + ext);
            if (target.exists()) target.delete();
            if (!part.renameTo(target)) {
                copyFile(part, target);
                part.delete();
            }
            it.path = target.getAbsolutePath();
            it.total = target.length();
            it.done = it.total;
            probe(it);
            it.status = DownloadItem.DONE;
            it.error = "";
            Db.get().update(it);
            Notifications.done(ctx, it.title);
            ok = true;
        } catch (StopException e) {
            if (e.code == CTRL_PAUSE) {
                DownloadItem cur = Db.get().get(it.id);
                if (cur != null) {
                    int st = (Prefs.wifiOnly() && !isWifi()) ? DownloadItem.WAITING_WIFI : DownloadItem.PAUSED;
                    Db.get().updateProgress(it.id, cur.done, cur.total, st);
                }
            } else {
                deleteFiles(it);
                Db.get().delete(it.id);
            }
            control.remove(it.id);
        } catch (Exception e) {
            handleError(it, e);
        } finally {
            if (ok) control.remove(it.id);
            running.remove(it.id);
            speeds.remove(it.id);
            DownloadService.updateStatus();
            pump();
            fire();
        }
    }

    private void handleError(DownloadItem it, Exception e) {
        DownloadItem cur = Db.get().get(it.id);
        if (cur == null) return;
        if (!isNetworkAvailable()) {
            Db.get().updateProgress(it.id, cur.done, cur.total, DownloadItem.WAITING_WIFI);
            return;
        }
        int n = attempts.containsKey(it.id) ? attempts.get(it.id) : 0;
        if (n < 2) {
            attempts.put(it.id, n + 1);
            Db.get().updateProgress(it.id, cur.done, cur.total, DownloadItem.QUEUED);
            return;
        }
        cur.status = DownloadItem.FAILED;
        cur.error = message(e);
        Db.get().update(cur);
    }

    private String message(Exception e) {
        String m = e.getMessage();
        if (m == null || m.trim().isEmpty()) m = "تعذّر إكمال التحميل";
        if (m.contains("HTTP 429")) return "بلغتَ حد النقل اليومي في Pixeldrain. أعد المحاولة لاحقاً.";
        if (m.contains("HTTP 403")) return "الرابط محمي (403) — غالباً انتهت صلاحية الرابط الموقّع. أعد الالتقاط من المتصفح ثم حمّل من جديد.";
        if (m.contains("HTTP 404")) return "الملف غير موجود (404) — قد يكون الرابط قديماً أو منتهي الصلاحية.";
        if (m.contains("ENOSPC")) return "المساحة غير كافية على الهاتف.";
        return m;
    }

    private String readAll(File f) {
        StringBuilder sb = new StringBuilder();
        BufferedReader r = null;
        try {
            r = new BufferedReader(new FileReader(f));
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
        } catch (Exception ignored) {
        } finally {
            if (r != null) try { r.close(); } catch (Exception ignored) { }
        }
        return sb.toString();
    }

    /** ينزّل بمحرك yt-dlp داخل التطبيق ويكتب الناتج في ملف الجزء نفسه ليكمل المسار العادي. */
    private void engineDownload(final DownloadItem it, File part) throws Exception {
        final String real = it.url.substring(Resolver.ENGINE_PREFIX.length());
        final File prog = new File(ctx.getCacheDir(), "ytp_" + it.id + ".json");
        final File cancel = new File(ctx.getCacheDir(), "ytc_" + it.id);
        if (prog.exists()) prog.delete();
        if (cancel.exists()) cancel.delete();
        final String outTmpl = new File(videosDir(), "eng_" + it.id + ".%(ext)s").getAbsolutePath();
        final long id = it.id;

        Thread poller = new Thread(new Runnable() {
            @Override public void run() {
                while (running.contains(id)) {
                    try { Thread.sleep(800); } catch (InterruptedException e) { return; }
                    Integer c = control.get(id);
                    if (c != null && c == CTRL_PAUSE) {
                        try { if (!cancel.exists()) cancel.createNewFile(); } catch (Exception ignored) { }
                    }
                    try {
                        if (!prog.exists()) continue;
                        JSONObject o = new JSONObject(readAll(prog));
                        long done = o.optLong("done");
                        long total = o.optLong("total");
                        if (total > 1) {
                            Db.get().updateProgress(id, done, total, DownloadItem.RUNNING);
                            fire();
                        }
                    } catch (Exception ignored) { }
                }
            }
        }, "ytdlp-progress");
        poller.setDaemon(true);
        poller.start();

        String fmt = it.quality == null || it.quality.isEmpty() ? null : it.quality;
        String res = YtDlp.download(real, outTmpl, fmt, prog.getAbsolutePath(), cancel.getAbsolutePath());
        JSONObject o = new JSONObject(res);
        if (o.has("error")) {
            String code = o.optString("error");
            String detail = o.optString("detail", "");
            if (detail.contains("cancelled")) throw new StopException(CTRL_PAUSE);
            if ("private".equals(code)) throw new java.io.IOException("هذا الفيديو خاص أو يحتاج تسجيل دخول — سجّل الدخول من متصفح الالتقاط ثم أعد المحاولة.");
            if ("drm".equals(code)) throw new java.io.IOException("هذا المحتوى محمي (DRM) ولا يمكن تحميله.");
            if ("limit".equals(code)) throw new java.io.IOException("بلغتَ حد التنزيل في الموقع. أعد المحاولة لاحقاً.");
            throw new java.io.IOException("تعذّر التنزيل بالمحرك: " + detail);
        }
        File out = new File(o.optString("path"));
        if (!out.exists()) throw new java.io.IOException("لم يُنتج المحرك ملفاً.");
        if (part.exists()) part.delete();
        if (!out.renameTo(part)) {
            copyFile(out, part);
            out.delete();
        }
        if (prog.exists()) prog.delete();
    }

    private void directDownload(DownloadItem it, File part) throws Exception {
        if (it.done <= 0 && part.exists()) part.delete();
        long start = part.exists() ? part.length() : 0;
        HttpURLConnection con = (HttpURLConnection) new URL(it.url).openConnection();
        con.setConnectTimeout(20000);
        con.setReadTimeout(30000);
        con.setInstanceFollowRedirects(true);
        Http.apply(con, it.src);
        if (start > 0) con.setRequestProperty("Range", "bytes=" + start + "-");
        int code = con.getResponseCode();
        if (code == 416) {
            start = 0;
            part.delete();
            con.disconnect();
            directDownload(it, part);
            return;
        }
        if (code >= 400) throw new IOException("HTTP " + code);
        RandomAccessFile raf = new RandomAccessFile(part, "rw");
        long total;
        if (code == 206) {
            total = start + con.getContentLengthLong();
            raf.seek(start);
        } else {
            start = 0;
            raf.setLength(0);
            raf.seek(0);
            total = con.getContentLengthLong();
        }
        it.total = total;
        it.done = start;
        InputStream in = con.getInputStream();
        byte[] buf = new byte[65536];
        int r;
        long windowStart = System.currentTimeMillis();
        long windowBytes = 0;
        long lastUi = 0;
        while ((r = in.read(buf)) > 0) {
            checkControl(it.id);
            if (Prefs.wifiOnly() && !isWifi()) {
                raf.close();
                in.close();
                throw new StopException(CTRL_PAUSE);
            }
            raf.write(buf, 0, r);
            it.done += r;
            windowBytes += r;
            long now = System.currentTimeMillis();
            if (now - lastUi > 600) {
                long dt = Math.max(1, now - windowStart);
                speeds.put(it.id, windowBytes * 1000 / dt);
                windowStart = now;
                windowBytes = 0;
                lastUi = now;
                Db.get().updateProgress(it.id, it.done, it.total, DownloadItem.RUNNING);
                DownloadService.updateStatus();
                fire();
            }
        }
        raf.close();
        in.close();
        con.disconnect();
        if (it.total <= 0) it.total = part.length();
    }

    private void copyFile(File from, File to) throws Exception {
        java.io.FileInputStream in = new java.io.FileInputStream(from);
        FileOutputStream out = new FileOutputStream(to);
        byte[] buf = new byte[65536];
        int r;
        while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
        in.close();
        out.close();
    }

    private void probe(DownloadItem it) {
        MediaMetadataRetriever m = new MediaMetadataRetriever();
        try {
            m.setDataSource(it.path);
            String d = m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (d != null) it.duration = Long.parseLong(d);
            Bitmap b = m.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (b != null) {
                File f = new File(thumbsDir(), it.id + ".jpg");
                FileOutputStream out = new FileOutputStream(f);
                b.compress(Bitmap.CompressFormat.JPEG, 82, out);
                out.close();
                it.thumb = f.getAbsolutePath();
                b.recycle();
            }
        } catch (Exception ignored) {
        } finally {
            try { m.release(); } catch (Exception ignored) { }
        }
    }
}
