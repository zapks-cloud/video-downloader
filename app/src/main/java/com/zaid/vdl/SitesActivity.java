package com.zaid.vdl;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** شاشة «المواقع المدعومة»: بحث + تصنيفات + حالة صريحة لكل موقع. */
public class SitesActivity extends Activity {

    private EditText search;
    private LinearLayout listBox, cats;
    private TextView count;
    private String category = "";
    private String query = "";

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_sites);
        SiteConfig.load(this);
        search = findViewById(R.id.sSearch);
        listBox = findViewById(R.id.sList);
        cats = findViewById(R.id.sCats);
        count = findViewById(R.id.sCount);
        findViewById(R.id.sBack).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        findViewById(R.id.sSuggest).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { suggest(); }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { query = s.toString(); render(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        buildCats();
        render();
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private void buildCats() {
        cats.removeAllViews();
        List<String> all = new ArrayList<>();
        all.add("");
        all.addAll(SiteConfig.categories());
        for (final String name : all) {
            TextView chip = new TextView(this);
            chip.setText(name.isEmpty() ? "الكل" : name);
            chip.setTextSize(12);
            chip.setPadding(dp(12), dp(7), dp(12), dp(7));
            chip.setBackgroundResource(category.equals(name) ? R.drawable.bg_chip : R.drawable.bg_pill_soft);
            chip.setTextColor(getColor(category.equals(name) ? R.color.accent : R.color.text_dim));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(6));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    category = name;
                    buildCats();
                    render();
                }
            });
            cats.addView(chip);
        }
    }

    private void render() {
        listBox.removeAllViews();
        List<SiteConfig.Site> sites = SiteConfig.all();
        if (sites.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("تعذّر تحميل قائمة المواقع.");
            t.setTextColor(getColor(R.color.text_dim));
            listBox.addView(t);
            count.setText("");
            return;
        }
        String q = query.trim().toLowerCase(Locale.US);
        int shown = 0;
        for (SiteConfig.Site s : sites) {
            if (!category.isEmpty() && !category.equals(s.category)) continue;
            if (!q.isEmpty()) {
                boolean hit = s.name.toLowerCase(Locale.US).contains(q);
                if (!hit) for (String h : s.hosts) if (h.toLowerCase(Locale.US).contains(q)) { hit = true; break; }
                if (!hit) continue;
            }
            listBox.addView(row(s));
            shown++;
        }
        count.setText(shown + " موقع من " + sites.size() + " — الحالة تعني ما يصل إليه المتصفح والجافاسكربت فعلاً");
    }

    private View row(final SiteConfig.Site s) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        card.setLayoutParams(lp);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        TextView name = new TextView(this);
        name.setText(s.name);
        name.setTextSize(14);
        name.setTextColor(getColor(R.color.text));
        name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
        name.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(name);

        TextView pill = new TextView(this);
        pill.setText(SiteConfig.statusLabel(s.status));
        pill.setTextSize(11);
        pill.setTextColor(getColor(SiteConfig.statusColor(s.status)));
        pill.setBackgroundResource(R.drawable.bg_pill_soft);
        pill.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(SiteConfig.statusSoft(s.status))));
        pill.setPadding(dp(10), dp(4), dp(10), dp(4));
        head.addView(pill);
        card.addView(head);

        if (!s.note.isEmpty()) {
            TextView note = new TextView(this);
            note.setText(s.note);
            note.setTextSize(12);
            note.setTextColor(getColor(R.color.text_dim));
            note.setMaxLines(3);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.topMargin = dp(5);
            note.setLayoutParams(nlp);
            card.addView(note);
        }

        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { detail(s); }
        });
        return card;
    }

    private void detail(final SiteConfig.Site s) {
        StringBuilder sb = new StringBuilder();
        String ex = "";
        if (YtDlp.ready() && !s.hosts.isEmpty()) {
            try { ex = YtDlp.extractorFor("https://" + s.hosts.get(0) + "/"); } catch (Throwable ignored) { }
        }
        boolean engineOk = ex != null && !ex.isEmpty();
        String statusLine = engineOk ? "مدعوم بمحرك yt-dlp" : SiteConfig.statusLabel(s.status);
        sb.append(statusLine).append("\n\n");
        if (!s.note.isEmpty()) sb.append(s.note).append("\n\n");
        sb.append("التصنيف: ").append(s.category).append("\n");
        if (!s.hosts.isEmpty()) sb.append("المضيف: ").append(join(s.hosts)).append("\n");
        if (!s.qualities.isEmpty()) sb.append("الجودات: ").append(join(s.qualities)).append("\n");
        sb.append(s.login ? "يحتاج تسجيل دخول غالباً — يمكنك تسجيله داخل المتصفح." : "لا يحتاج تسجيل دخول عادة.");
        if (YtDlp.ready() && !s.hosts.isEmpty()) {
            sb.append("\n\nمحرك yt-dlp: ").append(engineOk ? "مستخرج موجود (" + ex + ")" : "لا يوجد مستخرج لهذا الموقع");
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(s.name)
                .setMessage(sb.toString())
                .setPositiveButton("إغلاق", null);
        if (s.login || !s.hosts.isEmpty()) {
            b.setNeutralButton("تسجيل الدخول", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    String url = s.loginUrl.isEmpty() ? "https://" + s.hosts.get(0) : s.loginUrl;
                    Intent i = new Intent(SitesActivity.this, WebExtractActivity.class);
                    i.putExtra(WebExtractActivity.EXTRA_URL, url);
                    startActivity(i);
                }
            });
        }
        b.setNegativeButton("اختبار رابط", new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int w) { testLink(); }
        });
        b.show();
    }

    private String join(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append("، ");
            sb.append(list.get(i));
        }
        return sb.toString();
    }

    private void testLink() {
        final EditText in = new EditText(this);
        in.setHint("https://…");
        in.setTextColor(getColor(R.color.text));
        in.setHintTextColor(getColor(R.color.text_dim));
        new AlertDialog.Builder(this)
                .setTitle("اختبار رابط")
                .setMessage("ألصق الرابط لأقول لك هل موقعه مدعوم قبل التنزيل.")
                .setView(in)
                .setPositiveButton("اختبر", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String url = in.getText().toString().trim();
                        if (url.isEmpty()) return;
                        SiteConfig.Site s = SiteConfig.match(url);
                        String msg;
                        if (s == null) {
                            msg = "موقع غير معروف. سأحاول تحليله تلقائياً، وإن لم أجد رابط وسائط سأقول ذلك بصراحة.";
                        } else {
                            msg = s.name + " — " + SiteConfig.statusLabel(s.status) + "\n\n" + s.note;
                        }
                        new AlertDialog.Builder(SitesActivity.this)
                                .setTitle("نتيجة الاختبار")
                                .setMessage(msg)
                                .setPositiveButton("حسناً", null)
                                .show();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void suggest() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), 0);
        final EditText name = new EditText(this);
        name.setHint("اسم الموقع");
        name.setTextColor(getColor(R.color.text));
        name.setHintTextColor(getColor(R.color.text_dim));
        final EditText link = new EditText(this);
        link.setHint("رابط مثال (اختياري)");
        link.setTextColor(getColor(R.color.text));
        link.setHintTextColor(getColor(R.color.text_dim));
        box.addView(name);
        box.addView(link);
        new AlertDialog.Builder(this)
                .setTitle("اقتراح موقع جديد")
                .setMessage("سيُفتح تطبيق البريد برسالة جاهزة — أرسلها كما هي.")
                .setView(box)
                .setPositiveButton("إرسال", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String n = name.getText().toString().trim();
                        String l = link.getText().toString().trim();
                        if (n.isEmpty()) { Toast.makeText(SitesActivity.this, "اكتب اسم الموقع", Toast.LENGTH_SHORT).show(); return; }
                        Intent mail = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:zapks.cloud@gmail.com"));
                        mail.putExtra(Intent.EXTRA_SUBJECT, "اقتراح موقع — محمّل الفيديوهات");
                        mail.putExtra(Intent.EXTRA_TEXT, "الموقع: " + n + (l.isEmpty() ? "" : "\nرابط مثال: " + l));
                        try {
                            startActivity(mail);
                        } catch (Exception e) {
                            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("اقتراح", n + " " + l));
                            Toast.makeText(SitesActivity.this, "لا يوجد تطبيق بريد — نُسخ الاقتراح", Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
