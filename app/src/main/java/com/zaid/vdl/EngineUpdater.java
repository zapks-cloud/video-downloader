package com.zaid.vdl;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * تحديث محرك yt-dlp من داخل التطبيق: ينزّل أحدث حزمة رسمية من GitHub
 * ويضعها في مجلد التطبيق ليُقدّمها على المحرك المدمج عند التشغيل التالي.
 * لا خادم ولا حساب.
 */
public class EngineUpdater {

    public interface Done { void onResult(boolean ok, String message); }

    private static final String API = "https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest";

    public static void update(final Context c, final Done done) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(new Runnable() {
            @Override public void run() {
                String msg;
                boolean ok = false;
                try {
                    String json = get(API);
                    JSONObject rel = new JSONObject(json);
                    String tag = rel.optString("tag_name");
                    JSONArray assets = rel.optJSONArray("assets");
                    String url = null;
                    for (int i = 0; assets != null && i < assets.length(); i++) {
                        JSONObject a = assets.getJSONObject(i);
                        String name = a.optString("name");
                        if (name.startsWith("yt_dlp-") && name.endsWith(".whl")) {
                            url = a.optString("browser_download_url");
                            break;
                        }
                    }
                    if (url == null) throw new Exception("لم أجد حزمة رسمية في الإصدار " + tag);
                    File dir = new File(c.getFilesDir(), "ytdlp_update");
                    File zip = new File(c.getCacheDir(), "ytdlp.whl");
                    download(url, zip);
                    deleteTree(dir);
                    dir.mkdirs();
                    unzip(zip, dir);
                    zip.delete();
                    ok = true;
                    msg = "حُدِّث المحرك إلى " + tag + ". أعد فتح التطبيق ليُستخدم.";
                } catch (Exception e) {
                    msg = "تعذّر التحديث: " + (e.getMessage() == null ? e.toString() : e.getMessage());
                }
                final boolean fok = ok;
                final String fmsg = msg;
                h.post(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(c, fmsg, Toast.LENGTH_LONG).show();
                        if (done != null) done.onResult(fok, fmsg);
                    }
                });
            }
        }, "ytdlp-update").start();
    }

    private static String get(String u) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(u).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(20000);
        con.setRequestProperty("Accept", "application/vnd.github+json");
        con.setRequestProperty("User-Agent", Http.UA);
        InputStream in = con.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        in.close();
        con.disconnect();
        return new String(bo.toByteArray(), "UTF-8");
    }

    private static void download(String u, File out) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(u).openConnection();
        con.setInstanceFollowRedirects(true);
        con.setConnectTimeout(20000);
        con.setReadTimeout(60000);
        con.setRequestProperty("User-Agent", Http.UA);
        InputStream in = con.getInputStream();
        FileOutputStream fo = new FileOutputStream(out);
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) > 0) fo.write(b, 0, n);
        fo.close();
        in.close();
        con.disconnect();
    }

    private static void unzip(File zip, File dir) throws Exception {
        ZipInputStream zin = new ZipInputStream(new java.io.FileInputStream(zip));
        ZipEntry e;
        byte[] b = new byte[16384];
        while ((e = zin.getNextEntry()) != null) {
            File f = new File(dir, e.getName());
            if (e.isDirectory()) { f.mkdirs(); continue; }
            File parent = f.getParentFile();
            if (parent != null) parent.mkdirs();
            FileOutputStream fo = new FileOutputStream(f);
            int n;
            while ((n = zin.read(b)) > 0) fo.write(b, 0, n);
            fo.close();
        }
        zin.close();
    }

    private static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        f.delete();
    }
}
