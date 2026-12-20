package com.zaid.vdl;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.LruCache;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class LibraryTab extends BaseTab {

    private GridView grid;
    private TextView info, sortBtn, empty, selCount;
    private EditText search;
    private LinearLayout chips, selBar;
    private final List<DownloadItem> items = new ArrayList<>();
    private final Set<Long> selected = new HashSet<>();
    private boolean selecting;
    private long folder;
    private boolean favOnly;
    private int sort = 0;
    private String query = "";
    private Adapter adapter;
    private final LruCache<String, Bitmap> thumbs = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String key, Bitmap value) { return value.getByteCount(); }
    };

    public LibraryTab(MainActivity a) { super(a); }

    @Override protected int layout() { return R.layout.view_library; }

    @Override protected void bind(View v) {
        grid = v.findViewById(R.id.libGrid);
        info = v.findViewById(R.id.libInfo);
        sortBtn = v.findViewById(R.id.libSort);
        empty = v.findViewById(R.id.libEmpty);
        search = v.findViewById(R.id.libSearch);
        chips = v.findViewById(R.id.libChips);
        selBar = v.findViewById(R.id.selBar);
        selCount = v.findViewById(R.id.selCount);
        adapter = new Adapter();
        grid.setAdapter(adapter);
        sort = Prefs.sort();
        sortBtn.setText(sortName(sort));
        sortBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { chooseSort(); }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { query = s.toString(); refresh(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        v.findViewById(R.id.selClose).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { stopSelect(); }
        });
        v.findViewById(R.id.selDelete).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { deleteSelected(); }
        });
        v.findViewById(R.id.selShare).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { shareSelected(); }
        });
        v.findViewById(R.id.selExport).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) { exportSelected(); }
        });
        v.findViewById(R.id.libSelect).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                if (selecting) stopSelect();
                else startSelect(null);
            }
        });
        grid.setOnItemLongClickListener(new android.widget.AdapterView.OnItemLongClickListener() {
            @Override public boolean onItemLongClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                startSelect(items.get(position).id);
                return true;
            }
        });
        grid.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener() {
            @Override public void onItemClick(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (selecting) {
                    toggle(items.get(position).id);
                } else {
                    act.openPlayer(items, position);
                }
            }
        });
    }

    private String sortName(int s) {
        switch (s) {
            case 1: return "الأقدم";
            case 2: return "الاسم";
            case 3: return "الحجم";
            default: return "الأحدث";
        }
    }

    private void chooseSort() {
        final String[] names = {"الأحدث", "الأقدم", "الاسم", "الحجم"};
        new android.app.AlertDialog.Builder(act)
                .setTitle("الترتيب")
                .setItems(names, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int which) {
                        sort = which;
                        Prefs.setInt("sort", which);
                        sortBtn.setText(names[which]);
                        refresh();
                    }
                }).show();
    }

    private void startSelect(Long id) {
        selecting = true;
        selected.clear();
        if (id != null) selected.add(id);
        selBar.setVisibility(View.VISIBLE);
        updateSelCount();
        adapter.notifyDataSetChanged();
    }

    private void stopSelect() {
        selecting = false;
        selected.clear();
        selBar.setVisibility(View.GONE);
        adapter.notifyDataSetChanged();
    }

    private void toggle(long id) {
        if (selected.contains(id)) selected.remove(id);
        else selected.add(id);
        if (selected.isEmpty()) stopSelect();
        updateSelCount();
        adapter.notifyDataSetChanged();
    }

    private void updateSelCount() {
        selCount.setText(selected.size() + " محدد");
    }

    private void deleteSelected() {
        if (selected.isEmpty()) return;
        new android.app.AlertDialog.Builder(act)
                .setTitle("حذف " + selected.size() + " فيديو")
                .setMessage("ستُحذف الملفات نهائياً من ذاكرة التطبيق.")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حذف", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        for (long id : new ArrayList<>(selected)) {
                            DownloadItem it = Db.get().get(id);
                            if (it != null) {
                                DownloadManagerX.get().deleteFiles(it);
                                Db.get().delete(id);
                            }
                        }
                        stopSelect();
                        refresh();
                        Toast.makeText(act, "حُذفت الملفات", Toast.LENGTH_SHORT).show();
                    }
                }).show();
    }

    private void shareSelected() {
        if (selected.isEmpty()) return;
        long id = selected.iterator().next();
        DownloadItem it = Db.get().get(id);
        if (it == null) return;
        try {
            Uri uri = MyFileProvider.uriFor(act, new File(it.path));
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType(it.audio == 1 ? "audio/*" : "video/*");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            act.startActivity(Intent.createChooser(i, "مشاركة"));
        } catch (Exception e) {
            Toast.makeText(act, "تعذّرت المشاركة", Toast.LENGTH_SHORT).show();
        }
    }

    private void exportSelected() {
        if (selected.isEmpty()) return;
        int ok = 0;
        for (long id : new ArrayList<>(selected)) {
            DownloadItem it = Db.get().get(id);
            if (it == null) continue;
            try {
                exportOne(it);
                ok++;
            } catch (Exception ignored) {
            }
        }
        Toast.makeText(act, ok > 0 ? "تم التصدير إلى معرض الهاتف" : "تعذّر التصدير", Toast.LENGTH_SHORT).show();
    }

    private void exportOne(DownloadItem it) throws Exception {
        File src = new File(it.path);
        String name = Utils.cleanName(it.title) + (it.audio == 1 ? ".mp3" : ".mp4");
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Video.Media.DISPLAY_NAME, name);
            v.put(MediaStore.Video.Media.MIME_TYPE, it.audio == 1 ? "audio/mpeg" : "video/mp4");
            v.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/VideoDownloader");
            Uri uri = act.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new Exception("insert failed");
            OutputStream out = act.getContentResolver().openOutputStream(uri);
            FileInputStream in = new FileInputStream(src);
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            in.close();
            out.close();
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "VideoDownloader");
            if (!dir.exists()) dir.mkdirs();
            File dst = new File(dir, name);
            FileInputStream in = new FileInputStream(src);
            FileOutputStream out = new FileOutputStream(dst);
            byte[] buf = new byte[65536];
            int r;
            while ((r = in.read(buf)) > 0) out.write(buf, 0, r);
            in.close();
            out.close();
            android.media.MediaScannerConnection.scanFile(act, new String[]{dst.getAbsolutePath()}, null, null);
        }
    }

    @Override public void refresh() {
        items.clear();
        items.addAll(Db.get().library(query, folder, favOnly, sort));
        adapter.notifyDataSetChanged();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        long total = 0;
        for (DownloadItem it : items) total += it.total > 0 ? it.total : it.done;
        info.setText(items.size() + " فيديو • " + Utils.bytes(total));
        buildChips();
    }

    private void buildChips() {
        chips.removeAllViews();
        addChip("الكل", !favOnly && folder == 0, new View.OnClickListener() {
            @Override public void onClick(View v) { favOnly = false; folder = 0; refresh(); }
        });
        addChip("المفضلة", favOnly, new View.OnClickListener() {
            @Override public void onClick(View v) { favOnly = true; folder = 0; refresh(); }
        });
        for (final String[] f : Db.get().folders()) {
            addChip(f[1], !favOnly && folder == Long.parseLong(f[0]), new View.OnClickListener() {
                @Override public void onClick(View v) { favOnly = false; folder = Long.parseLong(f[0]); refresh(); }
            });
        }
        addChip("+ مجلد", false, new View.OnClickListener() {
            @Override public void onClick(View v) { newFolder(); }
        });
    }

    private void addChip(String label, boolean on, View.OnClickListener l) {
        TextView t = new TextView(act);
        t.setText(label);
        t.setTextSize(13);
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        t.setBackgroundResource(R.drawable.bg_chip);
        t.setTextColor(act.getColor(on ? R.color.accent : R.color.text_dim));
        t.setSelected(on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(dp(8));
        t.setLayoutParams(lp);
        t.setOnClickListener(l);
        chips.addView(t);
    }

    private void newFolder() {
        final android.widget.EditText input = new android.widget.EditText(act);
        input.setHint("اسم المجلد");
        input.setTextColor(act.getColor(R.color.text));
        new android.app.AlertDialog.Builder(act)
                .setTitle("مجلد جديد")
                .setView(input)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("إنشاء", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String name = input.getText().toString().trim();
                        if (!name.isEmpty()) {
                            Db.get().addFolder(name);
                            refresh();
                        }
                    }
                }).show();
    }

    private int dp(int v) {
        return (int) (v * act.getResources().getDisplayMetrics().density);
    }

    private Bitmap thumbFor(DownloadItem it) {
        if (it.thumb == null || it.thumb.isEmpty()) return null;
        Bitmap cached = thumbs.get(it.thumb);
        if (cached != null) return cached;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 4;
            Bitmap b = BitmapFactory.decodeFile(it.thumb, o);
            if (b != null) thumbs.put(it.thumb, b);
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return items.get(i).id; }

        @Override public View getView(int i, View convertView, ViewGroup parent) {
            View row = convertView;
            if (row == null) row = inf.inflate(R.layout.item_video, parent, false);
            DownloadItem it = items.get(i);
            ImageView th = row.findViewById(R.id.vThumb);
            Bitmap b = thumbFor(it);
            if (b != null) th.setImageBitmap(b);
            else th.setImageResource(it.audio == 1 ? R.drawable.ic_music : R.drawable.ic_movie);
            TextView dur = row.findViewById(R.id.vDur);
            dur.setText(Utils.duration(it.duration));
            ((TextView) row.findViewById(R.id.vTitle)).setText(it.title);
            ((TextView) row.findViewById(R.id.vMeta)).setText(Utils.bytes(it.total > 0 ? it.total : it.done));
            row.findViewById(R.id.vFav).setVisibility(it.fav == 1 ? View.VISIBLE : View.GONE);
            row.findViewById(R.id.vCheck).setVisibility(selecting && selected.contains(it.id) ? View.VISIBLE : View.GONE);
            return row;
        }
    }
}
