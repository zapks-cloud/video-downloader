package com.zaid.vdl;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Resolver {

    /** بادئة تعني: نزّل هذا الرابط بمحرك yt-dlp لا بمحرك HTTP البسيط. */
    public static final String ENGINE_PREFIX = "ytdlp:";

    public static class Quality {
        public String id;
        public String label;
        public int height;
        public long size;
        public Quality(String id, String label, int height, long size) {
            this.id = id; this.label = label; this.height = height; this.size = size;
        }
    }

    public static class Preview {
        public String url;
        public String title = "";
        public String mime = "";
        public String thumb = "";
        public long size;
        public long duration;
        public int kind;
        public String src = "";
        public boolean hls;
        public boolean needsCapture;
        public List<Quality> qualities = new ArrayList<>();
    }

    public static class ResolveException extends Exception {
        public ResolveException(String m) { super(m); }
    }

    /** آخر سبب فشل من محرك yt-dlp، لعرضه إن فشل الالتقاط أيضاً. */
    public static String lastYtError = "";

    public static Preview resolve(String rawUrl) throws Exception {
        String url = rawUrl == null ? "" : rawUrl.trim();
        if (!LinkParser.looksLikeUrl(url)) throw new ResolveException("الرابط غير صالح. تأكد أنه يبدأ بـ http أو https.");
        Preview p = new Preview();
        p.url = url;
        p.kind = LinkParser.kind(url);
        if (p.kind == LinkParser.PLATFORM && YtDlp.ready()) {
            try {
                Resolver.Preview ep = YtDlp.resolve(url);
                ep.url = ENGINE_PREFIX + url;
                return ep;
            } catch (ResolveException yte) {
                lastYtError = yte.getMessage();
            }
        }
        if (p.kind == LinkParser.PLATFORM) {
            p.needsCapture = true;
            p.title = LinkParser.titleFromUrl(url);
            p.qualities.add(new Quality("capture", "التقاط من الصفحة", 0, 0));
            return p;
        }
        if (p.kind == LinkParser.HLS) {
            p.hls = true;
            p.mime = "application/vnd.apple.mpegurl";
            p.title = LinkParser.titleFromUrl(url);
            p.qualities = hlsQualities(url);
            if (p.qualities.isEmpty()) p.qualities.add(new Quality("auto", "تلقائي", 0, 0));
            return p;
        }
        if (p.kind == LinkParser.UNKNOWN) {
            // قد يكون رابطاً مباشراً بلا امتداد واضح، نجرب HEAD
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestMethod("HEAD");
                c.setConnectTimeout(15000);
                c.setReadTimeout(15000);
                c.setInstanceFollowRedirects(true);
                Http.apply(c, null);
                int code = c.getResponseCode();
                String type = String.valueOf(c.getContentType());
                if (code < 400 && (type.contains("video") || type.contains("audio") || type.contains("octet-stream"))) {
                    p.kind = LinkParser.DIRECT;
                    p.mime = type;
                    p.size = c.getContentLengthLong();
                    p.title = LinkParser.titleFromUrl(url);
                    p.qualities.add(new Quality("orig", "الجودة الأصلية", 0, p.size));
                    return p;
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.disconnect();
            }
            throw new ResolveException("الرابط غير مدعوم. استخدم رابط فيديو مباشر أو رابط منصة مدعومة.");
        }
        // DIRECT
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod("HEAD");
            c.setConnectTimeout(15000);
            c.setReadTimeout(15000);
            c.setInstanceFollowRedirects(true);
            Http.apply(c, null);
            int code = c.getResponseCode();
            if (code >= 400) throw new ResolveException("تعذّر الوصول إلى الرابط (رمز " + code + "). قد يكون الرابط تالفاً أو خاصاً.");
            p.mime = String.valueOf(c.getContentType());
            p.size = c.getContentLengthLong();
            p.url = c.getURL().toString();
            if (p.mime.contains("mpegurl")) {
                p.hls = true;
                p.qualities = hlsQualities(p.url);
                if (p.qualities.isEmpty()) p.qualities.add(new Quality("auto", "تلقائي", 0, 0));
            } else {
                if (p.mime.contains("text/html")) {
                    throw new ResolveException("هذا الرابط صفحة ويب وليس ملف فيديو. روابط المنصات تحتاج خادم استخراج.");
                }
                p.qualities.add(new Quality("orig", "الجودة الأصلية", 0, p.size));
            }
        } catch (ResolveException e) {
            throw e;
        } catch (Exception e) {
            throw new ResolveException("تعذّر قراءة الرابط. تحقق من الاتصال بالإنترنت.");
        } finally {
            if (c != null) c.disconnect();
        }
        p.title = LinkParser.titleFromUrl(p.url);
        if (p.title.equals("فيديو")) p.title = "فيديو " + System.currentTimeMillis() % 10000;
        return p;
    }

    public static List<Quality> hlsQualities(String url) {
        return hlsQualities(url, null);
    }

    public static List<Quality> hlsQualities(String url, String referer) {
        List<Quality> out = new ArrayList<>();
        try {
            String text = fetch(url, referer);
            String[] lines = text.split("\\r?\\n");
            String pendingBand = null;
            for (String line : lines) {
                line = line.trim();
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    pendingBand = line;
                } else if (!line.isEmpty() && !line.startsWith("#") && pendingBand != null) {
                    int h = 0;
                    int ri = pendingBand.indexOf("RESOLUTION=");
                    if (ri >= 0) {
                        int x = pendingBand.indexOf('x', ri);
                        if (x > 0) {
                            int end = pendingBand.indexOf(',', x);
                            String hs = end > 0 ? pendingBand.substring(x + 1, end) : pendingBand.substring(x + 1);
                            hs = hs.replaceAll("[^0-9].*$", "");
                            try { h = Integer.parseInt(hs.trim()); } catch (Exception ignored) { }
                        }
                    }
                    String label = h > 0 ? h + "p" : "نسخة " + (out.size() + 1);
                    out.add(new Quality(absolute(url, line), label, h, 0));
                    pendingBand = null;
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static String fetch(String url) throws Exception {
        return fetch(url, null);
    }

    public static String fetch(String url, String referer) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        Http.apply(c, referer);
        StringBuilder sb = new StringBuilder();
        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        c.disconnect();
        return sb.toString();
    }

    public static String absolute(String base, String rel) {
        try {
            return new URL(new URL(base), rel).toString();
        } catch (Exception e) {
            return rel;
        }
    }

    public static String pickHls(String url, String quality) {
        List<Quality> list = hlsQualities(url);
        if (list.isEmpty()) return url;
        int want = 0;
        String q = quality == null ? "" : quality.toLowerCase(Locale.US);
        if (q.startsWith("1080")) want = 1080;
        else if (q.startsWith("720")) want = 720;
        else if (q.startsWith("480")) want = 480;
        else if (q.startsWith("360")) want = 360;
        if (want == 0) {
            Quality best = null;
            for (Quality x : list) if (best == null || x.height > best.height) best = x;
            return best == null ? url : best.id;
        }
        Quality best = null;
        for (Quality x : list) {
            if (x.height <= want && (best == null || x.height > best.height)) best = x;
        }
        if (best == null) {
            for (Quality x : list) if (best == null || x.height < best.height) best = x;
        }
        return best == null ? url : best.id;
    }
}
