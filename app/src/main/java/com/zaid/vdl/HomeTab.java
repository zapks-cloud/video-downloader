package com.zaid.vdl;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class HomeTab extends BaseTab {

    private EditText urlInput, multiInput;
    private View singleBox, multiBox, clipBanner;
    private TextView modeToggle, addBtn, addAllBtn, clipText, clipAdd;
    private LinearLayout recentList;
    private TextView recentEmpty, statActive, statLibrary, statSpace;
    private boolean multi;
    private String lastClip = "";
    private final Handler h = new Handler(Looper.getMainLooper());

    public HomeTab(MainActivity a) { super(a); }

    @Override protected int layout() { return R.layout.view_home; }

    @Override protected void bind(View v) {
        urlInput = v.findViewById(R.id.urlInput);
        multiInput = v.findViewById(R.id.multiInput);
        singleBox = v.findViewById(R.id.singleBox);
        multiBox = v.findViewById(R.id.multiBox);
        clipBanner = v.findViewById(R.id.clipBanner);
        clipText = v.findViewById(R.id.clipText);
        clipAdd = v.findViewById(R.id.clipAdd);
        modeToggle = v.findViewById(R.id.modeToggle);
        addBtn = v.findViewById(R.id.addBtn);
        addAllBtn = v.findViewById(R.id.addAllBtn);
        recentList = v.findViewById(R.id.recentList);
        recentEmpty = v.findViewById(R.id.recentEmpty);
        statActive = v.findViewById(R.id.statActive);
        statLibrary = v.findViewById(R.id.statLibrary);
        statSpace = v.findViewById(R.id.statSpace);

        v.findViewById(R.id.pasteBtn).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { paste(); }
        });
        v.findViewById(R.id.clipClose).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { clipBanner.setVisibility(View.GONE); }
        });
        clipAdd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                if (!lastClip.isEmpty()) {
                    urlInput.setText(lastClip);
                    doResolve(lastClip);
                }
            }
        });
        modeToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { setMulti(!multi); }
        });
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                String u = urlInput.getText().toString().trim();
                if (u.isEmpty()) {
                    toast("الصق رابطاً أولاً");
                    return;
                }
                doResolve(u);
            }
        });
        addAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { addMany(); }
        });
        buildPlatformChips(v);
        v.findViewById(R.id.openBrowser).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                String u = urlInput.getText().toString().trim();
                if (u.isEmpty()) u = clipboardUrl();
                if (u.isEmpty()) {
                    toast("الصق رابط منصة أولاً ثم اضغط هنا");
                    return;
                }
                openCapture(u);
            }
        });
        v.findViewById(R.id.seeAll).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { act.openDownloads(); }
        });
    }

    private void setMulti(boolean on) {
        multi = on;
        singleBox.setVisibility(on ? View.GONE : View.VISIBLE);
        multiBox.setVisibility(on ? View.VISIBLE : View.GONE);
        modeToggle.setText(on ? "رابط واحد" : "عدة روابط");
    }

    private void paste() {
        try {
            ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData cd = cm.getPrimaryClip();
                if (cd != null && cd.getItemCount() > 0) {
                    CharSequence t = cd.getItemAt(0).coerceToText(act);
                    if (t != null) {
                        String text = t.toString();
                        if (multi) multiInput.setText(text);
                        else urlInput.setText(LinkParser.firstUrl(text));
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    public void addFromShare(String text) {
        String u = LinkParser.firstUrl(text);
        if (!u.isEmpty()) {
            urlInput.setText(u);
            toast("أُضيف الرابط من المشاركة");
            doResolve(u);
        }
    }

    private void toast(String m) {
        Toast.makeText(act, m, Toast.LENGTH_SHORT).show();
    }

    private void pixeldrainList(final String listUrl) {
        toast("جارٍ قراءة قائمة Pixeldrain…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final List<DownloadItem> items = Pixeldrain.expandList(listUrl);
                    h.post(new Runnable() {
                        @Override public void run() { showPdList(items); }
                    });
                } catch (final Exception e) {
                    h.post(new Runnable() {
                        @Override public void run() {
                            new android.app.AlertDialog.Builder(act)
                                    .setTitle("Pixeldrain")
                                    .setMessage(e.getMessage() == null ? "تعذّر قراءة القائمة" : e.getMessage())
                                    .setPositiveButton("حسناً", null)
                                    .setNegativeButton("إعادة المحاولة لاحقاً", null)
                                    .show();
                        }
                    });
                }
            }
        }).start();
    }

    private void showPdList(final List<DownloadItem> items) {
        if (items.isEmpty()) {
            toast("القائمة فارغة");
            return;
        }
        StringBuilder sb = new StringBuilder();
        long total = 0;
        int shown = 0;
        for (DownloadItem it : items) {
            if (shown++ < 12) {
                sb.append("• ").append(it.title);
                if (it.total > 0) sb.append(" — ").append(Utils.bytes(it.total));
                sb.append("\n");
            }
            total += it.total;
        }
        if (items.size() > 12) sb.append("… و").append(items.size() - 12).append(" ملفاً آخر");
        new android.app.AlertDialog.Builder(act)
                .setTitle(items.size() + " ملف • " + Utils.bytes(total))
                .setMessage(sb.toString())
                .setPositiveButton("أضف الكل", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        for (DownloadItem it : items) DownloadManagerX.get().enqueue(it);
                        act.openDownloads();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void showDrm() {
        new android.app.AlertDialog.Builder(act)
                .setTitle("محتوى محمي")
                .setMessage("هذا المحتوى محمي بـDRM (مثل Netflix وDisney+ وPrime Video)، ولا يمكن تنزيله. لا أعد بشيء لا أستطيعه.")
                .setPositiveButton("حسناً", null)
                .show();
    }

    private void doResolve(String rawUrl) {
        final String url = Pixeldrain.isPixeldrain(rawUrl) && !Pixeldrain.isList(rawUrl)
                ? Pixeldrain.directUrl(rawUrl) : rawUrl;
        if (SiteConfig.DRM.equals(SiteConfig.statusOf(url))) { showDrm(); return; }
        if (Pixeldrain.isList(url)) { pixeldrainList(url); return; }
        toast("جارٍ تحليل الرابط…");
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    final Resolver.Preview p = Resolver.resolve(url);
                    if (p.needsCapture) {
                        if (FbExtractor.isFacebook(p.url)) {
                            final List<FbExtractor.Media> fb = FbExtractor.extract(p.url);
                            if (!fb.isEmpty()) {
                                h.post(new Runnable() {
                                    @Override public void run() { showFb(p.url, fb); }
                                });
                                return;
                            }
                        }
                        h.post(new Runnable() {
                            @Override public void run() { openCapture(p.url); }
                        });
                        return;
                    }
                    h.post(new Runnable() {
                        @Override public void run() { showPreview(p); }
                    });
                } catch (final Exception e) {
                    h.post(new Runnable() {
                        @Override public void run() { showError(e); }
                    });
                }
            }
        }).start();
    }

    private void showError(Exception e) {
        String msg = e.getMessage() == null ? "تعذّر تحليل الرابط" : e.getMessage();
        new android.app.AlertDialog.Builder(act)
                .setTitle("تعذّر تحليل الرابط")
                .setMessage(msg)
                .setPositiveButton("حسناً", null)
                .show();
    }

    private void showPreview(final Resolver.Preview p) {
        final Dialog d = new Dialog(act);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View v = act.getLayoutInflater().inflate(R.layout.dialog_preview, null);
        d.setContentView(v);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        ((TextView) v.findViewById(R.id.pvTitle)).setText(p.title);
        TextView meta = v.findViewById(R.id.pvMeta);
        StringBuilder sb = new StringBuilder();
        if (p.duration > 0) sb.append(Utils.duration(p.duration)).append(" • ");
        if (p.size > 0) sb.append(Utils.bytes(p.size)).append(" • ");
        if (p.kind == LinkParser.PLATFORM) sb.append("منصة • ");
        else if (p.hls) sb.append("بث HLS • ");
        else sb.append("ملف مباشر • ");
        sb.append(p.mime == null || p.mime.isEmpty() ? "فيديو" : p.mime.split(";")[0]);
        meta.setText(sb.toString());

        final ImageView thumb = v.findViewById(R.id.pvThumb);
        if (p.thumb != null && !p.thumb.isEmpty()) {
            new Thread(new Runnable() {
                @Override public void run() {
                    try {
                        HttpURLConnection c = (HttpURLConnection) new URL(p.thumb).openConnection();
                        c.setConnectTimeout(10000);
                        c.setRequestProperty("User-Agent", Http.UA);
                        InputStream in = c.getInputStream();
                        final Bitmap bmp = BitmapFactory.decodeStream(in);
                        in.close();
                        c.disconnect();
                        h.post(new Runnable() {
                            @Override public void run() { if (bmp != null) thumb.setImageBitmap(bmp); }
                        });
                    } catch (Exception ignored) {
                    }
                }
            }).start();
        }

        LinearLayout qs = v.findViewById(R.id.pvQualities);
        final int[] selected = {0};
        final List<TextView> chips = new ArrayList<>();
        for (int i = 0; i < p.qualities.size(); i++) {
            final Resolver.Quality q = p.qualities.get(i);
            final int idx = i;
            TextView chip = new TextView(act);
            String label = q.label;
            if (q.size > 0) label += " • " + Utils.bytes(q.size);
            chip.setText(label);
            chip.setTextSize(13);
            chip.setPadding(dp(14), dp(9), dp(14), dp(9));
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setTextColor(act.getColor(R.color.text));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(8));
            chip.setLayoutParams(lp);
            chip.setSelected(i == 0);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    selected[0] = idx;
                    for (int k = 0; k < chips.size(); k++) chips.get(k).setSelected(k == idx);
                }
            });
            chips.add(chip);
            qs.addView(chip);
        }
        if (p.qualities.isEmpty()) {
            TextView chip = new TextView(act);
            chip.setText("الجودة الأصلية");
            chip.setTextSize(13);
            chip.setPadding(dp(14), dp(9), dp(14), dp(9));
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setSelected(true);
            qs.addView(chip);
        }

        v.findViewById(R.id.pvCancel).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { d.dismiss(); }
        });
        v.findViewById(R.id.pvStart).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                DownloadItem it = new DownloadItem();
                Resolver.Quality q = p.qualities.isEmpty() ? new Resolver.Quality("best", "الأفضل", 0, 0) : p.qualities.get(selected[0]);
                it.title = p.title;
                it.mime = p.mime;
                it.quality = p.url.startsWith(Resolver.ENGINE_PREFIX) ? q.id : q.label;
                it.src = "";
                it.url = p.url;
                if (p.kind == LinkParser.HLS || p.hls) it.quality = q.height > 0 ? q.height + "p" : Prefs.quality();
                if (q.label.contains("صوت")) it.audio = 1;
                if (q.size > 0) it.total = q.size;
                DownloadManagerX.get().enqueue(it);
                d.dismiss();
                toast("بدأ التحميل");
                act.openDownloads();
            }
        });
        d.show();
    }

    private int dp(int v) {
        return (int) (v * act.getResources().getDisplayMetrics().density);
    }

    private void buildPlatformChips(View root) {
        LinearLayout box = root.findViewById(R.id.platformChips);
        if (box == null) return;
        String[][] defs = {
                {"فيسبوك", "يعمل غالباً", "1", "الفيديوهات العامة تُستخرج تلقائياً من الصفحة. الفيديوهات الخاصة تحتاج تسجيل دخول داخل المتصفح."},
                {"تيك توك", "حسب الصفحة", "2", "شغّل الفيديو داخل متصفح الالتقاط ثم اضغط «التقاط». الفيديوهات العامة تُستخرج عادة، والخاصة لا."},
                {"انستغرام", "حسب الصفحة", "2", "بعض المنشورات تُعرض بعد تسجيل الدخول. سجّل الدخول داخل المتصفح ثم التقاط."},
                {"يوتيوب", "غير مدعوم", "3", "لا ندعم تحميل يوتيوب: يحمي روابطه بتوقيعات ومفتاح تشغيل، والتنزيل يُرفض غالباً. التطبيق يعرض ما وجده فعلاً ولا يعد بالنجاح."},
        };
        for (int i = 0; i < defs.length; i++) {
            final String[] d = defs[i];
            LinearLayout chip = new LinearLayout(act);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(android.view.Gravity.CENTER_VERTICAL);
            chip.setBackgroundResource(R.drawable.bg_pill_soft);
            chip.setPadding(dp(10), dp(7), dp(10), dp(7));
            View dot = new View(act);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(7), dp(7));
            dlp.setMarginEnd(dp(6));
            dot.setLayoutParams(dlp);
            dot.setBackgroundResource(R.drawable.bg_dot);
            int color = d[2].equals("1") ? R.color.success : (d[2].equals("2") ? R.color.warn : R.color.error);
            dot.setBackgroundTintList(android.content.res.ColorStateList.valueOf(act.getColor(color)));
            TextView label = new TextView(act);
            label.setText(d[0]);
            label.setTextSize(11);
            label.setTextColor(act.getColor(R.color.text));
            chip.addView(dot);
            chip.addView(label);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new android.app.AlertDialog.Builder(act)
                            .setTitle(d[0] + " — " + d[1])
                            .setMessage(d[3])
                            .setPositiveButton("حسناً", null)
                            .show();
                }
            });
            box.addView(chip);
        }
    }

    private String clipboardUrl() {
        try {
            ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData cd = cm.getPrimaryClip();
                if (cd != null && cd.getItemCount() > 0) {
                    CharSequence t = cd.getItemAt(0).coerceToText(act);
                    if (t != null) return LinkParser.firstUrl(t.toString());
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private void openCapture(String url) {
        android.content.Intent i = new android.content.Intent(act, WebExtractActivity.class);
        i.putExtra(WebExtractActivity.EXTRA_URL, url);
        act.startActivity(i);
    }

    private void showFb(final String pageUrl, final List<FbExtractor.Media> media) {
        String[] labels = new String[media.size()];
        for (int i = 0; i < media.size(); i++) {
            FbExtractor.Media m = media.get(i);
            String host = "fbcdn";
            try { host = android.net.Uri.parse(m.url).getHost(); } catch (Exception ignored) { }
            labels[i] = "جودة " + m.label + " — " + host;
        }
        new android.app.AlertDialog.Builder(act)
                .setTitle("فيديو فيسبوك")
                .setItems(labels, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int which) {
                        FbExtractor.Media m = media.get(which);
                        DownloadItem it = new DownloadItem();
                        it.url = m.url;
                        it.src = pageUrl;
                        it.title = LinkParser.titleFromUrl(pageUrl);
                        it.quality = m.label;
                        DownloadManagerX.get().enqueue(it);
                        toast("بدأ التحميل");
                        act.openDownloads();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void addMany() {
        final List<String> urls = LinkParser.extract(multiInput.getText().toString());
        if (urls.isEmpty()) {
            toast("لم يُعثر على روابط في النص");
            return;
        }
        toast("جارٍ تحليل " + urls.size() + " روابط…");
        new Thread(new Runnable() {
            @Override public void run() {
                int ok = 0;
                int fail = 0;
                for (String u : urls) {
                    try {
                        if (Pixeldrain.isList(u)) {
                            List<DownloadItem> list = Pixeldrain.expandList(u);
                            for (DownloadItem li : list) { DownloadManagerX.get().enqueue(li); ok++; }
                            continue;
                        }
                        if (Pixeldrain.isPixeldrain(u)) u = Pixeldrain.directUrl(u);
                        if (SiteConfig.DRM.equals(SiteConfig.statusOf(u))) { fail++; continue; }
                        Resolver.Preview p = Resolver.resolve(u);
                        DownloadItem it = new DownloadItem();
                        it.title = p.title;
                        it.mime = p.mime;
                        if (p.needsCapture) {
                            fail++;
                            continue;
                        }
                        it.src = "";
                        it.quality = Prefs.quality();
                        it.url = p.url;
                        if (p.size > 0) it.total = p.size;
                        DownloadManagerX.get().enqueue(it);
                        ok++;
                    } catch (Exception e) {
                        fail++;
                    }
                }
                final int okf = ok;
                final int failf = fail;
                h.post(new Runnable() {
                    @Override public void run() {
                        multiInput.setText("");
                        toast("أُضيف " + okf + " رابطاً" + (failf > 0 ? " • فشل " + failf : ""));
                        act.openDownloads();
                    }
                });
            }
        }).start();
    }

    @Override public void refresh() {
        int active = Db.get().count(DownloadItem.QUEUED, DownloadItem.RUNNING, DownloadItem.PAUSED, DownloadItem.WAITING_WIFI);
        int lib = Db.get().count(DownloadItem.DONE);
        statActive.setText(String.valueOf(active));
        statLibrary.setText(String.valueOf(lib));
        statSpace.setText(Utils.bytes(Db.get().sumDone()));

        List<DownloadItem> recent = Db.get().recent(3);
        recentList.removeAllViews();
        recentEmpty.setVisibility(recent.isEmpty() ? View.VISIBLE : View.GONE);
        for (final DownloadItem it : recent) {
            View row = act.getLayoutInflater().inflate(R.layout.item_download, recentList, false);
            ((TextView) row.findViewById(R.id.dTitle)).setText(it.title);
            ((TextView) row.findViewById(R.id.dStatus)).setText(it.statusText(DownloadManagerX.get().speed(it.id)));
            RingView ring = row.findViewById(R.id.dRing);
            ring.setPercent(it.percent());
            ring.setState(it.status);
            TextView pill = row.findViewById(R.id.dPill);
            if (it.status == DownloadItem.DONE) {
                pill.setText("مكتمل");
                pill.setTextColor(act.getColor(R.color.success));
                pill.setBackgroundTintList(android.content.res.ColorStateList.valueOf(act.getColor(R.color.success_soft)));
            } else if (it.status == DownloadItem.RUNNING || it.status == DownloadItem.QUEUED) {
                pill.setText(it.status == DownloadItem.RUNNING ? "جارٍ" : "بالانتظار");
                pill.setTextColor(act.getColor(R.color.accent));
                pill.setBackgroundTintList(android.content.res.ColorStateList.valueOf(act.getColor(R.color.accent_soft)));
            } else {
                pill.setText(it.status == DownloadItem.FAILED ? "فشل" : "متوقف");
                pill.setTextColor(act.getColor(R.color.warn));
                pill.setBackgroundTintList(android.content.res.ColorStateList.valueOf(act.getColor(R.color.warn_soft)));
            }
            ImageView action = row.findViewById(R.id.dAction);
            action.setVisibility(View.GONE);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (it.status == DownloadItem.DONE) {
                        List<DownloadItem> one = new ArrayList<>();
                        one.add(it);
                        act.openPlayer(one, 0);
                    } else {
                        act.openDownloads();
                    }
                }
            });
            recentList.addView(row);
        }
        checkClipboard();
    }

    private void checkClipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return;
            ClipData cd = cm.getPrimaryClip();
            if (cd == null || cd.getItemCount() == 0) return;
            CharSequence t = cd.getItemAt(0).coerceToText(act);
            if (t == null) return;
            String u = LinkParser.firstUrl(t.toString());
            if (!u.isEmpty() && !u.equals(lastClip)) {
                lastClip = u;
                clipText.setText("تم العثور على رابط، هل تريد تحميله؟");
                clipBanner.setVisibility(View.VISIBLE);
            }
        } catch (Exception ignored) {
        }
    }
}
