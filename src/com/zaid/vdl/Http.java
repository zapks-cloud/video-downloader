package com.zaid.vdl;

import java.net.HttpURLConnection;

/** رؤوس الطلبات الموحّدة: وكيل المستخدم، ومرجع الصفحة، وكوكيز متصفح التطبيق (لفيديوهات المنصات). */
public class Http {
    public static final String UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36";

    public static void apply(HttpURLConnection c, String referer) {
        try {
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "*/*");
            if (referer != null && !referer.isEmpty()) {
                c.setRequestProperty("Referer", referer);
                String cookie = android.webkit.CookieManager.getInstance().getCookie(referer);
                if (cookie != null && !cookie.isEmpty()) c.setRequestProperty("Cookie", cookie);
            }
        } catch (Exception ignored) {
        }
    }
}
