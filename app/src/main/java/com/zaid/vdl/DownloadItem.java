package com.zaid.vdl;

public class DownloadItem {
    public static final int QUEUED = 0;
    public static final int RUNNING = 1;
    public static final int PAUSED = 2;
    public static final int DONE = 3;
    public static final int FAILED = 4;
    public static final int CANCELED = 5;
    public static final int WAITING_WIFI = 6;

    public long id;
    public String url = "";
    public String title = "";
    public String path = "";
    public String mime = "";
    public String quality = "";
    public String error = "";
    public String src = "";
    public String thumb = "";
    public long total;
    public long done;
    public long created = System.currentTimeMillis();
    public long duration;
    public long folderId;
    public long pos;
    public int status = QUEUED;
    public int audio;
    public int fav;

    public int percent() {
        if (status == DONE) return 100;
        if (total <= 0) return 0;
        long p = done * 100 / total;
        if (p > 100) p = 100;
        return (int) p;
    }

    public boolean active() {
        return status == QUEUED || status == RUNNING || status == PAUSED || status == WAITING_WIFI;
    }

    public String statusText(long speed) {
        switch (status) {
            case QUEUED: return "في الانتظار…";
            case RUNNING:
                if (total > 0) {
                    String line1 = Utils.bytes(done) + " من " + Utils.bytes(total);
                    StringBuilder line2 = new StringBuilder();
                    if (speed > 0) line2.append(Utils.speed(speed));
                    String e = Utils.eta(total - done, speed);
                    if (!e.isEmpty()) {
                        if (line2.length() > 0) line2.append(" • ");
                        line2.append(e);
                    }
                    return line2.length() == 0 ? line1 : line1 + "\n" + line2;
                }
                return Utils.bytes(done) + " • جارٍ التحميل…";
            case PAUSED: return "متوقف مؤقتاً • " + Utils.bytes(done) + (total > 0 ? " من " + Utils.bytes(total) : "");
            case WAITING_WIFI: return "بانتظار شبكة الواي فاي";
            case DONE: return Utils.bytes(total > 0 ? total : done) + (duration > 0 ? " • " + Utils.duration(duration) : "");
            case FAILED: return error == null || error.isEmpty() ? "فشل التحميل" : error;
            case CANCELED: return "أُلغي";
        }
        return "";
    }
}
