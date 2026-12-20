package com.zaid.vdl;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class UpdateActivity extends Activity {

    private TextView status, current, button;
    private ProgressBar progress;
    private final Handler h = new Handler(Looper.getMainLooper());
    private String downloadUrl;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_update);
        status = findViewById(R.id.uStatus);
        current = findViewById(R.id.uCurrent);
        button = findViewById(R.id.uButton);
        progress = findViewById(R.id.uProgress);
        current.setText("النسخة الحالية: " + Version.NAME);
        findViewById(R.id.uBack).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        button.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (downloadUrl != null) download();
                else check();
            }
        });
        check();
    }

    private void check() {
        status.setText("جارٍ التحقق من التحديثات…");
        button.setEnabled(false);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String api = "https://api.github.com/repos/" + Version.REPO + "/releases/latest";
                    HttpURLConnection c = (HttpURLConnection) new URL(api).openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(15000);
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    c.setRequestProperty("User-Agent", "vdl-app");
                    if (c.getResponseCode() >= 400) {
                        post("لا توجد إصدارات منشورة بعد", false);
                        return;
                    }
                    StringBuilder sb = new StringBuilder();
                    BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
                    String line;
                    while ((line = r.readLine()) != null) sb.append(line);
                    r.close();
                    c.disconnect();
                    JSONObject o = new JSONObject(sb.toString());
                    String tag = o.optString("tag_name", "").replace("v", "").trim();
                    JSONArray assets = o.optJSONArray("assets");
                    String url = null;
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject a = assets.getJSONObject(i);
                            if (a.optString("name", "").endsWith(".apk")) {
                                url = a.optString("browser_download_url", null);
                                break;
                            }
                        }
                    }
                    if (url != null && tag.equals(Version.NAME)) {
                        downloadUrl = null;
                        post("لديك أحدث نسخة (" + Version.NAME + ")", false);
                    } else if (url != null) {
                        downloadUrl = url;
                        post("تتوفر نسخة جديدة: " + tag, true);
                    } else {
                        post("لا توجد نسخة APK في آخر إصدار", false);
                    }
                } catch (Exception e) {
                    post("تعذّر التحقق. تحقق من الاتصال بالإنترنت.", false);
                }
            }
        }).start();
    }

    private void post(final String text, final boolean canDownload) {
        h.post(new Runnable() {
            @Override public void run() {
                status.setText(text);
                button.setEnabled(true);
                button.setText(canDownload ? "تنزيل التحديث وتثبيته" : "تحقق من التحديثات");
            }
        });
    }

    private void download() {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, "اسمح بتثبيت التطبيقات لهذا التطبيق أولاً", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            return;
        }
        progress.setVisibility(View.VISIBLE);
        button.setEnabled(false);
        status.setText("جارٍ تنزيل التحديث…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(downloadUrl).openConnection();
                    c.setInstanceFollowRedirects(true);
                    c.setRequestProperty("User-Agent", "vdl-app");
                    int total = c.getContentLength();
                    File out = new File(getCacheDir(), "update.apk");
                    InputStream in = c.getInputStream();
                    FileOutputStream fos = new FileOutputStream(out);
                    byte[] buf = new byte[65536];
                    int r;
                    long done = 0;
                    int lastPct = -1;
                    while ((r = in.read(buf)) > 0) {
                        fos.write(buf, 0, r);
                        done += r;
                        if (total > 0) {
                            final int pct = (int) (done * 100 / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                h.post(new Runnable() {
                                    @Override public void run() { progress.setProgress(pct); }
                                });
                            }
                        }
                    }
                    fos.close();
                    in.close();
                    c.disconnect();
                    final File apk = out;
                    h.post(new Runnable() {
                        @Override public void run() { install(apk); }
                    });
                } catch (Exception e) {
                    h.post(new Runnable() {
                        @Override public void run() {
                            status.setText("تعذّر تنزيل التحديث");
                            button.setEnabled(true);
                        }
                    });
                }
            }
        }).start();
    }

    private void install(File apk) {
        try {
            Uri uri = MyFileProvider.uriFor(this, apk);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            status.setText("اكتمل التنزيل، أكمل التثبيت");
        } catch (Exception e) {
            Toast.makeText(this, "تعذّر فتح المثبّت", Toast.LENGTH_SHORT).show();
        }
    }
}
