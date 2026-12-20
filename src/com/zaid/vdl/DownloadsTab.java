package com.zaid.vdl;

import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class DownloadsTab extends BaseTab {

    private ListView list;
    private TextView summary, empty;
    private final List<DownloadItem> items = new ArrayList<>();
    private Adapter adapter;

    public DownloadsTab(MainActivity a) { super(a); }

    @Override protected int layout() { return R.layout.view_downloads; }

    @Override protected void bind(View v) {
        list = v.findViewById(R.id.dlList);
        summary = v.findViewById(R.id.dlSummary);
        empty = v.findViewById(R.id.dlEmpty);
        adapter = new Adapter();
        list.setAdapter(adapter);
        v.findViewById(R.id.dlPauseAll).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                boolean anyRunning = false;
                for (DownloadItem it : items) {
                    if (it.status == DownloadItem.RUNNING || it.status == DownloadItem.QUEUED) anyRunning = true;
                }
                if (anyRunning) DownloadManagerX.get().pauseAll();
                else DownloadManagerX.get().resumeAll();
                refresh();
            }
        });
    }

    @Override public void refresh() {
        items.clear();
        items.addAll(Db.get().query("status!=5", null, "created DESC", 0));
        adapter.notifyDataSetChanged();
        empty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
        int act = 0;
        int done = 0;
        for (DownloadItem it : items) {
            if (it.status == DownloadItem.RUNNING || it.status == DownloadItem.QUEUED || it.status == DownloadItem.WAITING_WIFI) act++;
            if (it.status == DownloadItem.DONE) done++;
        }
        summary.setText(act + " قيد التحميل • " + done + " مكتمل");
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int i) { return items.get(i); }
        @Override public long getItemId(int i) { return items.get(i).id; }

        @Override public View getView(int i, View convertView, ViewGroup parent) {
            View row = convertView;
            if (row == null) row = inf.inflate(R.layout.item_download, parent, false);
            final DownloadItem it = items.get(i);
            ((TextView) row.findViewById(R.id.dTitle)).setText(it.title);
            TextView status = row.findViewById(R.id.dStatus);
            status.setText(it.statusText(DownloadManagerX.get().speed(it.id)));
            ProgressBar pb = row.findViewById(R.id.dProgress);
            pb.setProgress(it.percent());
            ImageView icon = row.findViewById(R.id.dIcon);
            icon.setImageResource(it.audio == 1 ? R.drawable.ic_music : R.drawable.ic_movie);
            final ImageView action = row.findViewById(R.id.dAction);
            switch (it.status) {
                case DownloadItem.RUNNING:
                case DownloadItem.QUEUED:
                    action.setImageResource(R.drawable.ic_pause);
                    action.setVisibility(View.VISIBLE);
                    break;
                case DownloadItem.PAUSED:
                case DownloadItem.WAITING_WIFI:
                    action.setImageResource(R.drawable.ic_play);
                    action.setVisibility(View.VISIBLE);
                    break;
                case DownloadItem.FAILED:
                    action.setImageResource(R.drawable.ic_refresh);
                    action.setVisibility(View.VISIBLE);
                    break;
                case DownloadItem.DONE:
                    action.setImageResource(R.drawable.ic_play);
                    action.setVisibility(View.VISIBLE);
                    break;
                default:
                    action.setVisibility(View.GONE);
            }
            action.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (it.status == DownloadItem.RUNNING || it.status == DownloadItem.QUEUED) {
                        DownloadManagerX.get().pause(it.id);
                    } else if (it.status == DownloadItem.FAILED) {
                        DownloadManagerX.get().retry(it.id);
                    } else if (it.status == DownloadItem.DONE) {
                        List<DownloadItem> one = new ArrayList<>();
                        one.add(it);
                        act.openPlayer(one, 0);
                    } else {
                        DownloadManagerX.get().resume(it.id);
                    }
                    refresh();
                }
            });
            row.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    confirmDelete(it);
                    return true;
                }
            });
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (it.status == DownloadItem.DONE) {
                        List<DownloadItem> one = new ArrayList<>();
                        one.add(it);
                        act.openPlayer(one, 0);
                    }
                }
            });
            return row;
        }
    }

    private void confirmDelete(final DownloadItem it) {
        new android.app.AlertDialog.Builder(act)
                .setTitle("حذف التحميل")
                .setMessage("سيُحذف «" + it.title + "»" + (it.status == DownloadItem.DONE ? " والملف من المكتبة" : "") + ".")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حذف", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        if (it.status == DownloadItem.RUNNING || it.status == DownloadItem.QUEUED) {
                            DownloadManagerX.get().cancel(it.id);
                        } else {
                            DownloadManagerX.get().deleteFiles(it);
                            Db.get().delete(it.id);
                            Toast.makeText(act, "حُذف", Toast.LENGTH_SHORT).show();
                        }
                        refresh();
                    }
                }).show();
    }
}
