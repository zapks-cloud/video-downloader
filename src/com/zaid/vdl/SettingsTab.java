package com.zaid.vdl;

import android.content.DialogInterface;
import android.content.Intent;
import android.view.View;
import android.widget.EditText;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

public class SettingsTab extends BaseTab {

    private TextView valQuality, valParallel, valServer, valStorage, valCache, valTheme, valVersion;
    private Switch swWifi, swLock;

    public SettingsTab(MainActivity a) { super(a); }

    @Override protected int layout() { return R.layout.view_settings; }

    @Override protected void bind(View v) {
        valQuality = v.findViewById(R.id.valQuality);
        valParallel = v.findViewById(R.id.valParallel);
        valServer = v.findViewById(R.id.valServer);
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
        v.findViewById(R.id.rowServer).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { editServer(); }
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
    }

    @Override public void refresh() {
        valQuality.setText(Prefs.quality().equals("audio") ? "صوت فقط" : Prefs.quality());
        valParallel.setText(String.valueOf(Prefs.parallel()));
        String s = PlatformResolver.server();
        valServer.setText(s.isEmpty() ? "غير مفعّل" : "مضبوط");
        valServer.setTextColor(act.getColor(s.isEmpty() ? R.color.text_dim : R.color.accent));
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

    private void editServer() {
        final EditText e = new EditText(act);
        e.setText(Prefs.server());
        e.setHint("https://example.com");
        e.setTextColor(act.getColor(R.color.text));
        e.setTextSize(14);
        new android.app.AlertDialog.Builder(act)
                .setTitle("خادم استخراج روابط المنصات")
                .setMessage("عنوان خادم yt-dlp الذي يوفّر /info و /download. اتركه فارغاً لتعطيل دعم المنصات.")
                .setView(e)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حفظ", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        String s = e.getText().toString().trim();
                        Prefs.set("server", s);
                        refresh();
                        Toast.makeText(act, s.isEmpty() ? "عُطّل دعم المنصات" : "حُفظ عنوان الخادم", Toast.LENGTH_SHORT).show();
                    }
                }).show();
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
