package com.zaid.vdl;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * استخراج فيديو فيسبوك العام داخل الجهاز: قراءة صفحة الفيديو وروابط الوسائط الموقّعة فيها.
 * نفس الأسلوب الذي يعمل في تطبيق «مشغل قوائم فيسبوك»، بلا خادم وبلا تسجيل دخول للفيديوهات العامة.
 */
public class FbExtractor {

    private static final String UA_DESKTOP =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/151.0.0.0 Safari/537.36";

    public static class Media {
        public final String url;
        public final String label;
        public Media(String url, String label) { this.url = url; this.label = label; }
    }

    public static boolean isFacebook(String url) {
        String u = url.toLowerCase();
        return u.contains("facebook.com") || u.contains("fb.watch") || u.contains("fb.com");
    }

    /** يرجع قائمة روابط قابلة للتنزيل، أو قائمة فارغة إذا احتاجت الصفحة تسجيل دخول أو لم تُعرض. */
    public static List<Media> extract(String pageUrl) {
        List<Media> out = new ArrayList<>();
        try {
            String html = fetch(pageUrl);
            if (html == null) return out;
            Set<String> seen = new LinkedHashSet<>();
            String[][] keys = {
                    {"\"playable_url_quality_hd\":\"", "HD"},
                    {"\"browser_native_hd_url\":\"", "HD"},
                    {"\"playable_url\":\"", "SD"},
                    {"\"browser_native_sd_url\":\"", "SD"},
                    {"\"hd_src\":\"", "HD"},
                    {"\"sd_src\":\"", "SD"},
                    {"\"download_hd_url\":\"", "HD"},
                    {"\"download_sd_url\":\"", "SD"},
            };
            for (String[] k : keys) {
                int from = 0;
                while (true) {
                    int i = html.indexOf(k[0], from);
                    if (i < 0) break;
                    from = i + k[0].length();
                    String v = readString(html, from);
                    if (v == null) continue;
                    v = unescape(v);
                    if (!v.startsWith("https://")) continue;
                    if (!(v.contains("fbcdn") || v.contains("facebook.com"))) continue;
                    if (!seen.add(v)) continue;
                    out.add(new Media(v, k[1]));
                    if (out.size() >= 4) return out;
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static String readString(String s, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < s.length() && i < start + 4096; i++) {
            char c = s.charAt(i);
            if (c == '"') return sb.toString();
            if (c == '\\') {
                sb.append(c);
                if (i + 1 < s.length()) sb.append(s.charAt(++i));
                continue;
            }
            sb.append(c);
        }
        return null;
    }

    private static String unescape(String s) {
        String r = s.replace("\\/", "/").replace("\\u0025", "%").replace("\\u0026", "&")
                .replace("\\u003D", "=").replace("\\u003d", "=").replace("\\u002F", "/")
                .replace("\\u003A", ":").replace("\\u003F", "?").replace("\\u0023", "#")
                .replace("&amp;", "&");
        return r;
    }

    private static String fetch(String pageUrl) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(pageUrl).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(20000);
        c.setReadTimeout(25000);
        c.setRequestProperty("User-Agent", UA_DESKTOP);
        c.setRequestProperty("Accept-Language", "ar,en;q=0.8");
        String cookie = "";
        try {
            android.webkit.CookieManager cm = android.webkit.CookieManager.getInstance();
            cookie = cm.getCookie(pageUrl);
        } catch (Exception ignored) {
        }
        if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
        int code = c.getResponseCode();
        if (code >= 400) return null;
        InputStream in = c.getInputStream();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[32768];
        int r;
        int total = 0;
        while ((r = in.read(buf)) > 0) {
            bos.write(buf, 0, r);
            total += r;
            if (total > 6 * 1024 * 1024) break;
        }
        in.close();
        c.disconnect();
        return bos.toString("UTF-8");
    }
}
