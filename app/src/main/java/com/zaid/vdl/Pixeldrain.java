package com.zaid.vdl;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pixeldrain: /u/ID و/d/ID يتحولان إلى /api/file/ID (يدعم Range)،
 * و/l/ID قائمة تُقرأ من /api/list/ID فيُضاف كل ملف باسمه وحجمه.
 */
public class Pixeldrain {

    public static final String API = "https://pixeldrain.com/api/file/";
    public static final String LIST = "https://pixeldrain.com/api/list/";

    public static boolean isPixeldrain(String url) {
        String h = SiteConfig.host(url);
        return h.equals("pixeldrain.com") || h.endsWith(".pixeldrain.com");
    }

    public static boolean isList(String url) {
        return isPixeldrain(url) && url.contains("/l/");
    }

    private static String tail(String url) {
        String u = url.trim();
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        int h = u.indexOf('#');
        if (h >= 0) u = u.substring(0, h);
        while (u.endsWith("/")) u = u.substring(0, u.length() - 1);
        int i = u.lastIndexOf('/');
        return i >= 0 ? u.substring(i + 1) : u;
    }

    /** رابط تنزيل مباشر يدعم الاستئناف. */
    public static String directUrl(String url) {
        String id = tail(url);
        if (url.contains("/api/file/")) return url;
        return API + id;
    }

    public static List<DownloadItem> expandList(String url) throws Exception {
        String id = tail(url);
        HttpURLConnection c = (HttpURLConnection) new URL(LIST + id).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Accept", "application/json");
        Http.apply(c, "");
        int code = c.getResponseCode();
        if (code >= 400) throw new java.io.IOException(limitMessage(code));
        InputStream in = c.getInputStream();
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) bo.write(b, 0, n);
        in.close();
        c.disconnect();
        JSONObject root = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
        JSONArray files = root.optJSONArray("files");
        List<DownloadItem> out = new ArrayList<>();
        if (files == null) return out;
        for (int i = 0; i < files.length(); i++) {
            JSONObject f = files.getJSONObject(i);
            String fid = f.optString("id", "");
            if (fid.isEmpty()) continue;
            DownloadItem it = new DownloadItem();
            it.url = API + fid;
            it.title = f.optString("name", fid);
            it.total = f.optLong("size", 0);
            it.src = "https://pixeldrain.com/l/" + id;
            String name = it.title.toLowerCase(Locale.US);
            if (name.endsWith(".mp3") || name.endsWith(".m4a") || name.endsWith(".flac")) {
                it.audio = 1;
                it.mime = "audio/mpeg";
            } else {
                it.mime = name.endsWith(".mkv") ? "video/x-matroska" : "video/mp4";
            }
            out.add(it);
        }
        return out;
    }

    /** رسالة عربية واضحة لحد النقل أو الحظر المؤقت. */
    public static String limitMessage(int code) {
        if (code == 429) return "بلغتَ حد النقل اليومي في Pixeldrain. أعد المحاولة لاحقاً أو استخدم حساباً مدفوعاً.";
        if (code == 403) return "Pixeldrain رفض الطلب (403) — قد يكون الملف محمياً أو انتهت صلاحية الرابط.";
        if (code == 404) return "الملف غير موجود في Pixeldrain (404).";
        return "تعذّر قراءة القائمة من Pixeldrain (HTTP " + code + ").";
    }
}
