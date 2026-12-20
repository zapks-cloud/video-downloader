package com.zaid.vdl;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private FrameLayout content;
    private LinearLayout nav;
    private int current = 0;
    private BaseTab[] tabs = new BaseTab[4];
    private final int[] icons = {R.drawable.ic_home, R.drawable.ic_download, R.drawable.ic_library, R.drawable.ic_settings};
    private final String[] labels = {"الرئيسية", "التحميلات", "المكتبة", "الإعدادات"};
    private View[] items = new View[4];
    private ImageView[] iconViews = new ImageView[4];
    private TextView[] labelViews = new TextView[4];
    private String pendingShare;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        content = findViewById(R.id.content);
        nav = findViewById(R.id.nav);

        tabs[0] = new HomeTab(this);
        tabs[1] = new DownloadsTab(this);
        tabs[2] = new LibraryTab(this);
        tabs[3] = new SettingsTab(this);
        for (BaseTab t : tabs) t.attach();

        buildNav();
        select(0);
        askNotifications();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            String text = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (text == null) text = intent.getStringExtra(Intent.EXTRA_SUBJECT);
            if (text != null) {
                pendingShare = text;
                select(0);
                if (tabs[0] instanceof HomeTab) ((HomeTab) tabs[0]).addFromShare(text);
            }
        }
    }

    private void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 10);
            }
        }
    }

    private void buildNav() {
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, 6, 0, 4);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(6), dp(2), dp(6), 0);
            item.setLayoutParams(lp);

            ImageView ic = new ImageView(this);
            ic.setLayoutParams(new LinearLayout.LayoutParams(dp(24), dp(24)));
            ic.setImageResource(icons[i]);
            ic.setColorFilter(getColor(R.color.text_dim));

            TextView tv = new TextView(this);
            tv.setText(labels[i]);
            tv.setTextSize(10);
            tv.setTextColor(getColor(R.color.text_dim));
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, dp(3), 0, 0);

            item.addView(ic);
            item.addView(tv);
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { select(idx); }
            });
            nav.addView(item);
            items[i] = item;
            iconViews[i] = ic;
            labelViews[i] = tv;
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    public void select(int i) {
        current = i;
        content.removeAllViews();
        content.addView(tabs[i].getView());
        for (int k = 0; k < 4; k++) {
            boolean on = k == i;
            int color = getColor(on ? R.color.accent : R.color.text_dim);
            iconViews[k].setColorFilter(color);
            labelViews[k].setTextColor(color);
            iconViews[k].setAlpha(on ? 1f : 0.85f);
            items[k].setBackgroundResource(on ? R.drawable.bg_nav_active : 0);
        }
        tabs[i].refresh();
    }

    public void openDownloads() { select(1); }
    public void openLibrary() { select(2); }

    public void openPlayer(java.util.List<DownloadItem> list, int index) {
        if (list == null || list.isEmpty()) return;
        String[] paths = new String[list.size()];
        long[] ids = new long[list.size()];
        for (int i = 0; i < list.size(); i++) {
            paths[i] = list.get(i).path;
            ids[i] = list.get(i).id;
        }
        Intent intent = new Intent(this, PlayerActivity.class);
        intent.putExtra("paths", paths);
        intent.putExtra("ids", ids);
        intent.putExtra("index", index);
        intent.putExtra("pos", list.get(index).pos);
        startActivity(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (tabs[current] != null) tabs[current].refresh();
    }
}
