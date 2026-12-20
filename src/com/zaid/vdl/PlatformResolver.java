package com.zaid.vdl;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

public class PlatformResolver {
    public static final String UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36";

    public static String server() {
        String s = Prefs.server();
        if (s == null) return "";
        s = s.trim();
        while (s.endsWith("/")) s = s.substring(0, s.length() - 1);
        return s;
    }

    public static Resolver.Preview info(String url) throws Exception {
        String base = server();
        if (base.isEmpty()) {
            throw new Resolver.ResolveException(
                    "روابط يوتيوب وفيسبوك وانستغرام وتيك توك تحتاج خادم استخراج يعمل عليه yt-dlp.\n"
                            + "لم يُضبط الخادم بعد: الإعدادات ← خادم استخراج روابط المنصات.\n"
                            + "الروابط المباشرة (mp4, webm, m3u8) تعمل الآن بدون خادم.");
        }
        JSONObject body = new JSONObject();
        body.put("url", url);
        String res = post(base + "/info", body.toString());
        JSONObject o = new JSONObject(res);
        Resolver.Preview p = new Resolver.Preview();
        p.kind = LinkParser.PLATFORM;
        p.url = url;
        p.title = o.optString("title", LinkParser.titleFromUrl(url));
        p.thumb = o.optString("thumbnail", "");
        p.duration = o.optLong("duration", 0);
        p.src = o.optString("extractor", "platform");
        JSONArray fs = o.optJSONArray("formats");
        if (fs != null) {
            for (int i = 0; i < fs.length(); i++) {
                JSONObject f = fs.getJSONObject(i);
                String id = f.optString("id", "best");
                String label = f.optString("label", id);
                int h = f.optInt("height", 0);
                long size = f.optLong("filesize", 0);
                p.qualities.add(new Resolver.Quality(id, label, h, size));
            }
        }
        if (p.qualities.isEmpty()) p.qualities.add(new Resolver.Quality("best", "الأفضل", 0, 0));
        return p;
    }

    public static String downloadUrl(String url, String format) {
        String base = server();
        try {
            return base + "/download?url=" + URLEncoder.encode(url, "UTF-8") + "&format=" + URLEncoder.encode(format == null ? "best" : format, "UTF-8");
        } catch (Exception e) {
            return base + "/download?url=" + url;
        }
    }

    private static String post(String target, String json) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(target).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(20000);
        c.setReadTimeout(45000);
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        c.setRequestProperty("User-Agent", UA);
        OutputStream os = c.getOutputStream();
        os.write(json.getBytes("UTF-8"));
        os.flush();
        os.close();
        int code = c.getResponseCode();
        if (code >= 400) {
            throw new Resolver.ResolveException("الخادم لم يستطع تحليل الرابط (رمز " + code + "). قد يكون الفيديو خاصاً أو الرابط غير مدعوم.");
        }
        InputStream in = c.getInputStream();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line);
        r.close();
        c.disconnect();
        return sb.toString();
    }
}
