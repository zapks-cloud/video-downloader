package com.zaid.vdl;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** قائمة المواقع المدعومة تُقرأ من assets/sites.json — لا قائمة مكتوبة في الكود. */
public class SiteConfig {

    public static final String DIRECT = "direct";
    public static final String SOMETIMES = "sometimes";
    public static final String UNSUPPORTED = "unsupported";
    public static final String DRM = "drm";

    public static class Site {
        public String name = "";
        public String category = "";
        public String status = SOMETIMES;
        public String note = "";
        public String loginUrl = "";
        public boolean login;
        public List<String> hosts = new ArrayList<>();
        public List<String> qualities = new ArrayList<>();
    }

    private static List<Site> sites;
    private static final List<String> categories = new ArrayList<>();

    public static synchronized void load(Context c) {
        if (sites != null) return;
        List<Site> out = new ArrayList<>();
        categories.clear();
        try {
            InputStream in = c.getAssets().open("sites.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONObject root = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            JSONArray cats = root.getJSONArray("categories");
            for (int i = 0; i < cats.length(); i++) {
                JSONObject cat = cats.getJSONObject(i);
                String cname = cat.getString("name");
                categories.add(cname);
                JSONArray arr = cat.getJSONArray("sites");
                for (int j = 0; j < arr.length(); j++) {
                    JSONObject o = arr.getJSONObject(j);
                    Site s = new Site();
                    s.name = o.optString("name");
                    s.category = cname;
                    s.status = o.optString("status", SOMETIMES);
                    s.note = o.optString("note", "");
                    s.login = o.optBoolean("login", false);
                    s.loginUrl = o.optString("loginUrl", "");
                    JSONArray hs = o.optJSONArray("hosts");
                    if (hs != null) for (int k = 0; k < hs.length(); k++) s.hosts.add(hs.getString(k));
                    JSONArray qs = o.optJSONArray("qualities");
                    if (qs != null) for (int k = 0; k < qs.length(); k++) s.qualities.add(qs.getString(k));
                    out.add(s);
                }
            }
        } catch (Exception e) {
            // تبقى القائمة فارغة: الشاشة تقول ذلك صراحة بدل أن تدّعي دعماً غير موجود
        }
        sites = out;
    }

    public static List<Site> all() {
        return sites == null ? new ArrayList<Site>() : sites;
    }

    public static List<String> categories() {
        return categories;
    }

    public static String statusLabel(String status) {
        if (DIRECT.equals(status)) return "يعمل عادة";
        if (UNSUPPORTED.equals(status)) return "غير مدعوم";
        if (DRM.equals(status)) return "محمي DRM";
        return "حسب الصفحة";
    }

    public static int statusColor(String status) {
        if (DIRECT.equals(status)) return R.color.success;
        if (UNSUPPORTED.equals(status)) return R.color.error;
        if (DRM.equals(status)) return R.color.error;
        return R.color.warn;
    }

    public static int statusSoft(String status) {
        if (DIRECT.equals(status)) return R.color.success_soft;
        if (UNSUPPORTED.equals(status) || DRM.equals(status)) return R.color.error_soft;
        return R.color.warn_soft;
    }

    public static String host(String url) {
        try {
            String u = url.trim();
            if (!u.contains("://")) u = "http://" + u;
            URI uri = new URI(u);
            String h = uri.getHost();
            return h == null ? "" : h.toLowerCase(Locale.US);
        } catch (Exception e) {
            return "";
        }
    }

    /** يطابق المضيف أو امتداد الملف، ويرجّع null إذا لم يُعرف الموقع. */
    public static Site match(String url) {
        if (url == null) return null;
        String h = host(url);
        String path = url.toLowerCase(Locale.US);
        List<Site> list = all();
        if (!h.isEmpty()) {
            for (Site s : list) {
                for (String cand : s.hosts) {
                    if (cand.indexOf('.') < 0) continue; // ليست مضيفاً
                    if (h.equals(cand) || h.endsWith("." + cand)) return s;
                }
            }
        }
        for (Site s : list) {
            for (String cand : s.hosts) {
                if (cand.indexOf('.') >= 0) continue; // امتداد ملف
                if (cand.equals("m3u8") ? path.contains(".m3u8") : path.contains("." + cand)) return s;
            }
        }
        return null;
    }

    public static String statusOf(String url) {
        Site s = match(url);
        return s == null ? SOMETIMES : s.status;
    }

    public static String nameOf(String url) {
        Site s = match(url);
        return s == null ? "موقع غير معروف" : s.name;
    }
}
