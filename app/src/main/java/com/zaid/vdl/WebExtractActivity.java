package com.zaid.vdl;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * متصفح داخل التطبيق يلتقط روابط الوسائط من الصفحة نفسها: طلبات الشبكة، عناصر video/source، وJSON-LD.
 * لا خادم ولا استخراج خارجي. النتيجة تُعرض كما هي: إن لم يوجد رابط قابل للتحميل نقول ذلك بصراحة.
 */
public class WebExtractActivity extends Activity {

    public static final String EXTRA_URL = "url";

    private WebView web;
    private TextView banner, found, title;
    private LinearLayout list;
    private String pageUrl;
    private String pageTitle = "";
    private final Set<String> network = new LinkedHashSet<>();
    private final List<MediaCapture.Candidate> shown = new ArrayList<>();
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean resumed;

    private final Runnable poll = new Runnable() {
        @Override public void run() {
            if (!resumed) return;
            scan(false);
            h.postDelayed(this, 2500);
        }
    };

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_web_extract);
        pageUrl = getIntent().getStringExtra(EXTRA_URL);
        if (pageUrl == null || pageUrl.isEmpty()) {
            finish();
            return;
        }
        web = findViewById(R.id.wWeb);
        banner = findViewById(R.id.wBanner);
        found = findViewById(R.id.wFound);
        title = findViewById(R.id.wTitle);
        list = findViewById(R.id.wList);

        if (SiteConfig.DRM.equals(SiteConfig.statusOf(pageUrl))) {
            banner.setText("هذا المحتوى محمي (DRM) ولا يمكن تحميله.");
        } else {
            banner.setText(bannerFor(pageUrl));
        }

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setUserAgentString(Http.UA);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                try {
                    String u = request.getUrl().toString();
                    if (MediaCapture.looksLikeMedia(u)) {
                        synchronized (network) { network.add(u); }
                    }
                } catch (Exception ignored) {
                }
                return null;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                web.evaluateJavascript(MediaCapture.JS_HOOK, null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                web.evaluateJavascript(MediaCapture.JS_HOOK, null);
                web.evaluateJavascript(
                        "(function(){try{return !!(window.MediaSource && navigator.requestMediaKeySystemAccess);}catch(e){return false;}})()",
                        new ValueCallback<String>() {
                            @Override public void onReceiveValue(String v) {
                                if ("true".equals(v)) banner.setText("هذا المحتوى محمي (DRM) ولا يمكن تحميله.");
                            }
                        });
                scan(false);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView view, String t) {
                if (t != null && !t.isEmpty()) {
                    pageTitle = t;
                    title.setText(t);
                }
            }
        });

        findViewById(R.id.wClose).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.wReload).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { web.reload(); }
        });
        findViewById(R.id.wCapture).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { scan(true); }
        });

        web.loadUrl(pageUrl);
    }

    private String bannerFor(String url) {
        String u = url.toLowerCase();
        if (u.contains("youtube.com") || u.contains("youtu.be")) {
            return "يوتيوب يحمي روابط الفيديو بتوقيعات ومفتاح تشغيل، وقد لا يُقبل التنزيل. "
                    + "شغّل الفيديو ثم اضغط «التقاط» — إن ظهر رابط قابل للتحميل سيُعرض، وإلا فسنقول لك بصراحة إنه لم يُعثر عليه.";
        }
        if (u.contains("facebook.com") || u.contains("fb.watch")) {
            return "فيديوهات فيسبوك العامة: شغّل الفيديو ثم اضغط «التقاط». الفيديوهات الخاصة أو التي تتطلب تسجيل دخول قد لا تُستخرج.";
        }
        if (u.contains("instagram.com")) {
            return "انستغرام: شغّل الريل ثم اضغط «التقاط». قد تتطلب الصفحة تسجيل دخول لبعض المنشورات.";
        }
        if (u.contains("tiktok.com")) {
            return "تيك توك: شغّل الفيديو ثم اضغط «التقاط». الفيديوهات العامة عادةً تُستخرج، والخاصة لا.";
        }
        return "شغّل الفيديو داخل الصفحة، ثم اضغط «التقاط». يبحث التطبيق عن رابط الوسائط في الصفحة نفسها.";
    }

    private void scan(final boolean userPressed) {
        if (web == null) return;
        if (userPressed) found.setText("جارٍ البحث في الصفحة…");
        web.evaluateJavascript(MediaCapture.JS_COLLECT, new ValueCallback<String>() {
            @Override public void onReceiveValue(String value) {
                List<MediaCapture.Candidate> list2 = new ArrayList<>();
                try {
                    Object o = new org.json.JSONTokener(value).nextValue();
                    if (o instanceof String) list2 = MediaCapture.parse((String) o);
                } catch (Exception ignored) {
                }
                synchronized (network) {
                    for (String u : network) {
                        boolean dup = false;
                        for (MediaCapture.Candidate c : list2) if (c.url.equals(u)) { dup = true; break; }
                        if (!dup) list2.add(new MediaCapture.Candidate(u, "net"));
                    }
                }
                if (list2.size() != shown.size()) render(list2);
                else if (userPressed) {
                    if (list2.isEmpty()) {
                        found.setText("لم يُعثر على رابط قابل للتحميل في هذه الصفحة");
                        Toast.makeText(WebExtractActivity.this, "لم يُعثر على رابط قابل للتحميل", Toast.LENGTH_SHORT).show();
                    } else {
                        found.setText("عُثر على " + list2.size() + " رابط — اختر واحداً");
                    }
                }
            }
        });
    }

    private void render(List<MediaCapture.Candidate> candidates) {
        shown.clear();
        shown.addAll(candidates);
        list.removeAllViews();
        if (candidates.isEmpty()) {
            found.setText("لم يُعثر على رابط بعد — شغّل الفيديو ثم اضغط «التقاط»");
            return;
        }
        found.setText("عُثر على " + candidates.size() + " رابط — اختر واحداً");
        int limit = Math.min(candidates.size(), 8);
        for (int i = 0; i < limit; i++) {
            final MediaCapture.Candidate c = candidates.get(i);
            View row = getLayoutInflater().inflate(R.layout.item_media, list, false);
            ((TextView) row.findViewById(R.id.mLabel)).setText(c.label());
            String host = c.url;
            try {
                host = android.net.Uri.parse(c.url).getHost();
            } catch (Exception ignored) {
            }
            ((TextView) row.findViewById(R.id.mHost)).setText(host + " • " + c.how);
            row.findViewById(R.id.mDownload).setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { download(c); }
            });
            list.addView(row);
        }
    }

    private void download(MediaCapture.Candidate c) {
        try {
            CookieManager.getInstance().flush();
        } catch (Exception ignored) {
        }
        DownloadItem it = new DownloadItem();
        it.url = c.url;
        it.src = pageUrl;
        it.title = pageTitle == null || pageTitle.trim().isEmpty() ? LinkParser.titleFromUrl(c.url) : pageTitle.trim();
        if (c.url.toLowerCase().contains(".m3u8")) it.mime = "application/vnd.apple.mpegurl";
        it.quality = "";
        DownloadManagerX.get().enqueue(it);
        Toast.makeText(this, "بدأ التحميل — تابع التقدم من تبويب التحميلات", Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        h.postDelayed(poll, 3000);
    }

    @Override
    protected void onPause() {
        resumed = false;
        h.removeCallbacks(poll);
        super.onPause();
    }
}
