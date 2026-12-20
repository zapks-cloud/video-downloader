package com.zaid.vdl;

import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

public class SettingsTab extends BaseTab {

    private TextView valQuality, valParallel, valCapture, valStorage, valCache, valTheme, valVersion;
    private Switch swWifi, swLock;

    public SettingsTab(MainActivity a) { super(a); }

    @Override protected int layout() { return R.layout.view_settings; }

    @Override protected void bind(View v) {
        valQuality = v.findViewById(R.id.valQuality);
        valParallel = v.findViewById(R.id.valParallel);
        valCapture = v.findViewById(R.id.valCapture);
        valStorage = v.findViewById(R.id.valStorage);
        valCache = v.findViewById(R.id.valCache);
        valTheme = v.findViewById(R.id.valTheme);
        valVersion = v.findViewById(R.id.valVersion);
        swWifi = v.findViewById(R.id.swWifi);
        swLock = v.findViewById(R.id.swLock);

        v.findViewById(R.id.rowQuality).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { chooseQuality(); }
        });
        v.findViewById(R.id.rowParallel).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { chooseParallel(); }
        });
        v.findViewById(R.id.rowCapture).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { captureInfo(); }
        });
        v.findViewById(R.id.rowStorage).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { storageInfo(); }
        });
        v.findViewById(R.id.rowCache).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { clearCache(); }
        });
        v.findViewById(R.id.rowTheme).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { chooseTheme(); }
        });
        v.findViewById(R.id.rowUpdate).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                act.startActivity(new Intent(act, UpdateActivity.class));
            }
        });
        v.findViewById(R.id.rowAbout).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { about(); }
        });
        swWifi.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                Prefs.setBool("wifiOnly", swWifi.isChecked());
                if (!swWifi.isChecked()) DownloadManagerX.get().onNetwork();
            }
        });
        swLock.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                if (swLock.isChecked()) setPin();
                else disableLock();
            }
        });
        v.findViewById(R.id.rowLock).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { swLock.performClick(); }
        });
        addSitesRow(v);
        addEngineRow(v);
    }

    private void addEngineRow(View root) {
        ViewGroup container = (ViewGroup) ((ViewGroup) root).getChildAt(0);
        if (container == null) return;
        int d = (int) act.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card);
        row.setPadding(16 * d, 0, 16 * d, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 60 * d);
        lp.topMargin = 12 * d;
        row.setLayoutParams(lp);
        ImageView ic = new ImageView(act);
        ic.setImageResource(R.drawable.ic_update);
        ic.setColorFilter(act.getColor(R.color.text_dim));
        row.addView(ic, new LinearLayout.LayoutParams(20 * d, 20 * d));
        TextView label = new TextView(act);
        label.setText("محرك الاستخراج (yt-dlp)");
        label.setTextSize(14);
        label.setTextColor(act.getColor(R.color.text));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.setMarginStart(12 * d);
        row.addView(label, llp);
        TextView val = new TextView(act);
        val.setText(YtDlp.ready() ? YtDlp.version() : "غير جاهز");
        val.setTextSize(13);
        val.setTextColor(act.getColor(R.color.accent));
        row.addView(val);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                new android.app.AlertDialog.Builder(act)
                        .setTitle("تحديث محرك الاستخراج")
                        .setMessage("ينزّل أحدث نسخة رسمية من yt-dlp داخل التطبيق (بضع ميغابايت). لا خادم ولا حساب. بعد التحديث أعد فتح التطبيق.")
                        .setPositiveButton("حدّث", new android.content.DialogInterface.OnClickListener() {
                            @Override public void onClick(android.content.DialogInterface d2, int w) {
                                EngineUpdater.update(act, null);
                            }
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
            }
        });
        container.addView(row);
    }

    private void addSitesRow(View root) {
        ViewGroup container = (ViewGroup) ((ViewGroup) root).getChildAt(0);
        if (container == null) return;
        int d = (int) act.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(act);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setBackgroundResource(R.drawable.bg_card);
        row.setPadding(16 * d, 0, 16 * d, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 60 * d);
        lp.topMargin = 12 * d;
        row.setLayoutParams(lp);
        ImageView ic = new ImageView(act);
        ic.setImageResource(R.drawable.ic_globe);
        ic.setColorFilter(act.getColor(R.color.text_dim));
        row.addView(ic, new LinearLayout.LayoutParams(20 * d, 20 * d));
        TextView label = new TextView(act);
        label.setText("المواقع المدعومة");
        label.setTextSize(14);
        label.setTextColor(act.getColor(R.color.text));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.setMarginStart(12 * d);
        row.addView(label, llp);
        TextView val = new TextView(act);
        val.setText(SiteConfig.all().size() + " موقع");
        val.setTextSize(13);
        val.setTextColor(act.getColor(R.color.accent));
        row.addView(val);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                act.startActivity(new Intent(act, SitesActivity.class));
            }
        });
        container.addView(row);
    }

    @Override public void refresh() {
        valQuality.setText(Prefs.quality().equals("audio") ? "صوت فقط" : Prefs.quality());
        valParallel.setText(String.valueOf(Prefs.parallel()));
        valCapture.setText("داخل التطبيق");
        valStorage.setText("ذاكرة التطبيق");
        valCache.setText(Utils.bytes(cacheSize()));
        swWifi.setChecked(Prefs.wifiOnly());
        swLock.setChecked(Prefs.lockEnabled());
        int t = Prefs.theme();
        valTheme.setText(t == 1 ? "فاتح" : t == 2 ? "داكن" : "حسب النظام");
        valVersion.setText(Version.NAME);
    }

    private long cacheSize() {
        long n = 0;
        try {
            n += dirSize(act.getCacheDir());
            n += dirSize(DownloadManagerX.get().thumbsDir());
        } catch (Exception ignored) {
        }
        return n;
    }

    private long dirSize(File d) {
        long n = 0;
        File[] fs = d == null ? null : d.listFiles();
        if (fs == null) return 0;
        for (File f : fs) {
            if (f.isDirectory()) n += dirSize(f);
            else n += f.length();
        }
        return n;
    }

    private void chooseQuality() {
        final String[] labels = {"1080p", "720p", "480p", "360p", "صوت فقط"};
        final String[] values = {"1080p", "720p", "480p", "360p", "audio"};
        int sel = 1;
        for (int i = 0; i < values.length; i++) if (values[i].equals(Prefs.quality())) sel = i;
        new android.app.AlertDialog.Builder(act)
                .setTitle("الجودة الافتراضية")
                .setSingleChoiceItems(labels, sel, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Prefs.set("quality", values[which]);
                        d.dismiss();
                        refresh();
                    }
                }).show();
    }

    private void chooseParallel() {
        final String[] labels = {"1", "2", "3", "4", "5"};
        new android.app.AlertDialog.Builder(act)
                .setTitle("عدد التحميلات المتزامنة")
                .setSingleChoiceItems(labels, Prefs.parallel() - 1, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Prefs.setInt("parallel", which + 1);
                        d.dismiss();
                        DownloadManagerX.get().pump();
                        refresh();
                    }
                }).show();
    }

    private void captureInfo() {
        new android.app.AlertDialog.Builder(act)
                .setTitle("التقاط روابط المنصات")
                .setMessage("لا يوجد خادم ولا اشتراك: التطبيق يفتح الصفحة في متصفح داخلي ويقرأ رابط الوسائط منها (طلبات الشبكة، عناصر video، وJSON-LD).\n\n"
                        + "• فيسبوك (عام): استخراج تلقائي من الصفحة، وهو الأكثر نجاحاً.\n"
                        + "• انستغرام وتيك توك: شغّل الفيديو داخل المتصفح ثم اضغط «التقاط».\n"
                        + "• يوتيوب: يحمي روابطه بتوقيعات ومفتاح تشغيل؛ الالتقاط قد لا ينجح، وسنقول ذلك بصراحة بدل إظهار نجاح وهمي.\n\n"
                        + "للفيديوهات التي تحتاج تسجيل دخول، سجّل الدخول داخل المتصفح مرة واحدة وستُستخدم الكوكيز في التنزيل.")
                .setPositiveButton("حسناً", null)
                .show();
    }

    private void storageInfo() {
        new android.app.AlertDialog.Builder(act)
                .setTitle("مكان التخزين")
                .setMessage("تُحفظ الفيديوهات داخل ذاكرة التطبيق الخاصة:\n" + DownloadManagerX.get().videosDir().getAbsolutePath()
                        + "\n\nيمكنك تصدير أي فيديو إلى معرض الهاتف من المكتبة (تحديد ← تصدير).")
                .setPositiveButton("حسناً", null)
                .show();
    }

    private void clearCache() {
        new android.app.AlertDialog.Builder(act)
                .setTitle("مسح الذاكرة المؤقتة")
                .setMessage("ستُحذف الصور المصغرة والملفات المؤقتة فقط، دون حذف الفيديوهات.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("مسح", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        deleteRecursive(act.getCacheDir());
                        deleteRecursive(DownloadManagerX.get().thumbsDir());
                        refresh();
                        Toast.makeText(act, "تم مسح الذاكرة المؤقتة", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        File[] fs = f.listFiles();
        if (fs != null) for (File c : fs) deleteRecursive(c);
        f.delete();
    }

    private void chooseTheme() {
        final String[] labels = {"حسب النظام", "فاتح", "داكن"};
        new android.app.AlertDialog.Builder(act)
                .setTitle("المظهر")
                .setSingleChoiceItems(labels, Prefs.theme(), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        Prefs.setInt("theme", which);
                        d.dismiss();
                        act.recreate();
                    }
                }).show();
    }

    private void setPin() {
        final EditText e = new EditText(act);
        e.setHint("رمز PIN من 4 أرقام");
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setTextColor(act.getColor(R.color.text));
        new android.app.AlertDialog.Builder(act)
                .setTitle("تعيين رمز PIN")
                .setView(e)
                .setNegativeButton("إلغاء", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { swLock.setChecked(false); }
                })
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String pin = e.getText().toString().trim();
                        if (pin.length() < 4) {
                            Toast.makeText(act, "الرمز قصير جداً", Toast.LENGTH_SHORT).show();
                            swLock.setChecked(false);
                            return;
                        }
                        Prefs.set("pin", Utils.hash(pin));
                        Prefs.setBool("lock", true);
                        Toast.makeText(act, "تم تفعيل القفل", Toast.LENGTH_SHORT).show();
                        refresh();
                    }
                }).show();
    }

    private void disableLock() {
        final EditText e = new EditText(act);
        e.setHint("رمز PIN الحالي");
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        e.setTextColor(act.getColor(R.color.text));
        new android.app.AlertDialog.Builder(act)
                .setTitle("إيقاف القفل")
                .setView(e)
                .setNegativeButton("إلغاء", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { swLock.setChecked(true); }
                })
                .setPositiveButton("تأكيد", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (Utils.hash(e.getText().toString().trim()).equals(Prefs.pin())) {
                            Prefs.setBool("lock", false);
                            Prefs.set("pin", "");
                            Toast.makeText(act, "أُوقف القفل", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(act, "رمز غير صحيح", Toast.LENGTH_SHORT).show();
                        }
                        refresh();
                    }
                }).show();
    }

    private void about() {
        new android.app.AlertDialog.Builder(act)
                .setTitle("حول التطبيق")
                .setMessage("محمّل الفيديوهات " + Version.NAME + "\n\n"
                        + "تحميل الفيديوهات من الروابط المباشرة وحفظها ومشاهدتها داخل التطبيق.\n"
                        + "بدون إعلانات، وبدون تسجيل دخول.\n\n"
                        + "تطوير: ZA ID LH")
                .setPositiveButton("حسناً", null)
                .show();
    }
}
