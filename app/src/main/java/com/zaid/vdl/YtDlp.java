package com.zaid.vdl;

import android.content.Context;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** جسر إلى yt-dlp الذي يعمل داخل التطبيق ببايثون مدمج — بلا خادم ولا حساب. */
public class YtDlp {

    private static volatile boolean ready;
    private static volatile String lastError = "";

    public static synchronized void init(Context c) {
        if (ready) return;
        try {
            if (!Python.isStarted()) Python.start(new AndroidPlatform(c));
            File upd = new File(c.getFilesDir(), "ytdlp_update");
            if (upd.isDirectory()) {
                try { mod().callAttr("set_update_dir", upd.getAbsolutePath()); } catch (Throwable ignored) { }
            }
            try {
                String qjs = c.getApplicationInfo().nativeLibraryDir + "/libqjs.so";
                mod().callAttr("set_qjs_path", qjs);
            } catch (Throwable ignored) { }
            ready = true;
        } catch (Throwable t) {
            ready = false;
            lastError = "python: " + t;
        }
    }

    public static boolean ready() { return ready; }

    public static String lastError() { return lastError; }

    private static PyObject mod() {
        return Python.getInstance().getModule("vdl_ytdlp");
    }

    public static String version() {
        if (!ready) return "—";
        try { return mod().callAttr("version").toString(); } catch (Throwable t) { return "ERR"; }
    }

    /** اسم مستخرج yt-dlp لهذا الرابط، أو "" إذا لم يدعمه. */
    public static String extractorFor(String url) {
        if (!ready) return "";
        try { return mod().callAttr("suitable", url).toString(); } catch (Throwable t) { return ""; }
    }

    /** ينزّل بمحرك yt-dlp نفسه ويُرجع JSON: {ok:true,path:...} أو {error:...}. */
    public static String download(String url, String outTmpl, String formatId, String progressPath, String cancelPath) {
        if (!ready) return "{\"error\":\"engine\",\"detail\":\"not ready\"}";
        try {
            return mod().callAttr("download", url, outTmpl, formatId, progressPath, cancelPath).toString();
        } catch (Throwable t) {
            return "{\"error\":\"engine\",\"detail\":\"" + String.valueOf(t).replace("\"", "'") + "\"}";
        }
    }

    public static Resolver.Preview resolve(String url) throws Exception {
        if (!ready) throw new Resolver.ResolveException("المحرك لم يجهز بعد");
        String raw = mod().callAttr("probe", url).toString();
        JSONObject o = new JSONObject(raw);
        if (o.has("error")) {
            String code = o.optString("error");
            String detail = o.optString("detail", "");
            if ("private".equals(code))
                throw new Resolver.ResolveException("هذا الفيديو خاص أو يحتاج تسجيل دخول. سجّل الدخول من متصفح الالتقاط ثم أعد المحاولة.");
            if ("drm".equals(code))
                throw new Resolver.ResolveException("هذا المحتوى محمي (DRM) ولا يمكن تحميله.");
            throw new Resolver.ResolveException("تعذّر الاستخراج: " + detail);
        }
        Resolver.Preview p = new Resolver.Preview();
        p.title = o.optString("title");
        p.thumb = o.optString("thumb");
        p.duration = o.optLong("duration");
        p.src = o.optString("webpage", url);
        p.url = url;
        p.kind = LinkParser.DIRECT;
        p.mime = "video/mp4";

        JSONArray fs = o.optJSONArray("formats");
        List<JSONObject> progressive = new ArrayList<>();
        List<JSONObject> hlsOnly = new ArrayList<>();
        List<JSONObject> videoOnly = new ArrayList<>();
        if (fs != null) {
            for (int i = 0; i < fs.length(); i++) {
                JSONObject f = fs.optJSONObject(i);
                if (f == null) continue;
                String v = f.optString("vcodec", "none");
                String a = f.optString("acodec", "none");
                if (f.optString("url").isEmpty()) continue;
                String proto = f.optString("proto", "");
                boolean hls = proto.contains("m3u8") || f.optString("url").contains(".m3u8");
                if (!"none".equals(v) && !"none".equals(a)) {
                    if (hls) hlsOnly.add(f); else progressive.add(f);
                } else if (!"none".equals(v)) videoOnly.add(f);
                else if (hls) hlsOnly.add(f);
            }
        }
        Comparator<JSONObject> byHeight = new Comparator<JSONObject>() {
            @Override public int compare(JSONObject x, JSONObject y) {
                return y.optInt("height") - x.optInt("height");
            }
        };
        Collections.sort(progressive, byHeight);
        Collections.sort(hlsOnly, byHeight);
        Collections.sort(videoOnly, byHeight);

        List<JSONObject> pool = progressive.isEmpty() ? hlsOnly : progressive;
        for (JSONObject f : pool) {
            int h = f.optInt("height");
            String label = h > 0 ? h + "p" : f.optString("ext", "ملف");
            p.qualities.add(new Resolver.Quality(f.optString("id"), label + " • " + f.optString("ext"),
                    h, f.optLong("size")));
        }
        if (p.qualities.isEmpty()) {
            if (!videoOnly.isEmpty()) {
                throw new Resolver.ResolveException(
                        "هذا الموقع يعرض الصورة والصوت منفصلين، ويحتاج ffmpeg للدمج — لم أضمّنه بعد حتى لا يكبر التطبيق 20 م.ب.");
            }
            throw new Resolver.ResolveException("لم أجد صيغة قابلة للتنزيل لهذا الرابط.");
        }
        // الجودة الأولى = أعلى صيغة مدمجة (أو HLS إن لم توجد)
        p.url = pool.get(0).optString("url");
        p.size = pool.get(0).optLong("size");
        p.hls = p.url.contains(".m3u8") || pool.get(0).optString("proto").contains("m3u8");
        if (p.hls) p.mime = "application/vnd.apple.mpegurl";
        if (p.title.isEmpty()) p.title = LinkParser.titleFromUrl(url);
        return p;
    }
}
