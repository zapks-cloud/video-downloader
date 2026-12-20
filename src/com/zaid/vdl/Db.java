package com.zaid.vdl;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class Db extends SQLiteOpenHelper {
    private static Db instance;

    public static void init(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
    }

    public static Db get() { return instance; }

    private Db(Context c) {
        super(c, "vdl.db", null, 1);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE downloads(_id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT, title TEXT, path TEXT, mime TEXT, quality TEXT, total INTEGER DEFAULT 0, done INTEGER DEFAULT 0, status INTEGER DEFAULT 0, error TEXT, created INTEGER, duration INTEGER DEFAULT 0, thumb TEXT, audio INTEGER DEFAULT 0, folder_id INTEGER DEFAULT 0, fav INTEGER DEFAULT 0, pos INTEGER DEFAULT 0, src TEXT)");
        db.execSQL("CREATE TABLE folders(_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, created INTEGER)");
        db.execSQL("CREATE INDEX idx_status ON downloads(status)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }

    private ContentValues values(DownloadItem it) {
        ContentValues v = new ContentValues();
        v.put("url", it.url);
        v.put("title", it.title);
        v.put("path", it.path);
        v.put("mime", it.mime);
        v.put("quality", it.quality);
        v.put("total", it.total);
        v.put("done", it.done);
        v.put("status", it.status);
        v.put("error", it.error);
        v.put("created", it.created);
        v.put("duration", it.duration);
        v.put("thumb", it.thumb);
        v.put("audio", it.audio);
        v.put("folder_id", it.folderId);
        v.put("fav", it.fav);
        v.put("pos", it.pos);
        v.put("src", it.src);
        return v;
    }

    private DownloadItem read(Cursor c) {
        DownloadItem it = new DownloadItem();
        it.id = c.getLong(c.getColumnIndexOrThrow("_id"));
        it.url = n(c.getString(c.getColumnIndexOrThrow("url")));
        it.title = n(c.getString(c.getColumnIndexOrThrow("title")));
        it.path = n(c.getString(c.getColumnIndexOrThrow("path")));
        it.mime = n(c.getString(c.getColumnIndexOrThrow("mime")));
        it.quality = n(c.getString(c.getColumnIndexOrThrow("quality")));
        it.total = c.getLong(c.getColumnIndexOrThrow("total"));
        it.done = c.getLong(c.getColumnIndexOrThrow("done"));
        it.status = c.getInt(c.getColumnIndexOrThrow("status"));
        it.error = n(c.getString(c.getColumnIndexOrThrow("error")));
        it.created = c.getLong(c.getColumnIndexOrThrow("created"));
        it.duration = c.getLong(c.getColumnIndexOrThrow("duration"));
        it.thumb = n(c.getString(c.getColumnIndexOrThrow("thumb")));
        it.audio = c.getInt(c.getColumnIndexOrThrow("audio"));
        it.folderId = c.getLong(c.getColumnIndexOrThrow("folder_id"));
        it.fav = c.getInt(c.getColumnIndexOrThrow("fav"));
        it.pos = c.getLong(c.getColumnIndexOrThrow("pos"));
        it.src = n(c.getString(c.getColumnIndexOrThrow("src")));
        return it;
    }

    private static String n(String s) { return s == null ? "" : s; }

    public synchronized long insert(DownloadItem it) {
        long id = getWritableDatabase().insert("downloads", null, values(it));
        it.id = id;
        return id;
    }

    public synchronized void update(DownloadItem it) {
        if (it.id <= 0) return;
        getWritableDatabase().update("downloads", values(it), "_id=?", new String[]{String.valueOf(it.id)});
    }

    public synchronized void updateProgress(long id, long done, long total, int status) {
        ContentValues v = new ContentValues();
        v.put("done", done);
        if (total > 0) v.put("total", total);
        v.put("status", status);
        getWritableDatabase().update("downloads", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public synchronized DownloadItem get(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT * FROM downloads WHERE _id=?", new String[]{String.valueOf(id)});
        DownloadItem it = null;
        if (c.moveToFirst()) it = read(c);
        c.close();
        return it;
    }

    public synchronized List<DownloadItem> query(String where, String[] args, String order, int limit) {
        String sql = "SELECT * FROM downloads";
        if (where != null && !where.isEmpty()) sql += " WHERE " + where;
        if (order != null) sql += " ORDER BY " + order;
        if (limit > 0) sql += " LIMIT " + limit;
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        List<DownloadItem> out = new ArrayList<>();
        while (c.moveToNext()) out.add(read(c));
        c.close();
        return out;
    }

    public List<DownloadItem> active() {
        return query("status IN (0,1,2,6)", null, "created ASC", 0);
    }

    public List<DownloadItem> recent(int n) {
        return query("status != 5", null, "created DESC", n);
    }

    public List<DownloadItem> library(String q, long folderId, boolean favOnly, int sort) {
        StringBuilder w = new StringBuilder("status=3");
        List<String> args = new ArrayList<>();
        if (q != null && !q.trim().isEmpty()) {
            w.append(" AND title LIKE ?");
            args.add("%" + q.trim() + "%");
        }
        if (favOnly) w.append(" AND fav=1");
        else if (folderId > 0) {
            w.append(" AND folder_id=?");
            args.add(String.valueOf(folderId));
        }
        String order;
        switch (sort) {
            case 1: order = "created ASC"; break;
            case 2: order = "title COLLATE NOCASE ASC"; break;
            case 3: order = "total DESC"; break;
            default: order = "created DESC";
        }
        return query(w.toString(), args.toArray(new String[0]), order, 0);
    }

    public int count(int... statuses) {
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < statuses.length; i++) {
            if (i > 0) in.append(',');
            in.append(statuses[i]);
        }
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM downloads WHERE status IN (" + in + ")", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    public long sumDone() {
        Cursor c = getReadableDatabase().rawQuery("SELECT SUM(CASE WHEN total>0 THEN total ELSE done END) FROM downloads WHERE status=3", null);
        long v = c.moveToFirst() ? c.getLong(0) : 0;
        c.close();
        return v;
    }

    public void delete(long id) {
        getWritableDatabase().delete("downloads", "_id=?", new String[]{String.valueOf(id)});
    }

    public void setFav(long id, int fav) {
        ContentValues v = new ContentValues();
        v.put("fav", fav);
        getWritableDatabase().update("downloads", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void setPos(long id, long pos) {
        ContentValues v = new ContentValues();
        v.put("pos", pos);
        getWritableDatabase().update("downloads", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void setTitle(long id, String title) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        getWritableDatabase().update("downloads", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void setFolder(long id, long folderId) {
        ContentValues v = new ContentValues();
        v.put("folder_id", folderId);
        getWritableDatabase().update("downloads", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public long addFolder(String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("created", System.currentTimeMillis());
        return getWritableDatabase().insert("folders", null, v);
    }

    public void renameFolder(long id, String name) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        getWritableDatabase().update("folders", v, "_id=?", new String[]{String.valueOf(id)});
    }

    public void deleteFolder(long id) {
        ContentValues v = new ContentValues();
        v.put("folder_id", 0);
        getWritableDatabase().update("downloads", v, "folder_id=?", new String[]{String.valueOf(id)});
        getWritableDatabase().delete("folders", "_id=?", new String[]{String.valueOf(id)});
    }

    public List<String[]> folders() {
        Cursor c = getReadableDatabase().rawQuery("SELECT _id, name FROM folders ORDER BY _id ASC", null);
        List<String[]> out = new ArrayList<>();
        while (c.moveToNext()) out.add(new String[]{String.valueOf(c.getLong(0)), c.getString(1)});
        c.close();
        return out;
    }
}
