package com.zaid.vdl;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

public class SplashActivity extends Activity {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_splash);
        DownloadManagerX.get().onAppStart();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override public void run() {
                Intent next;
                if (Prefs.lockEnabled() && !Prefs.pin().isEmpty()) next = new Intent(SplashActivity.this, LockActivity.class);
                else next = new Intent(SplashActivity.this, MainActivity.class);
                if (getIntent() != null && getIntent().getAction() != null) {
                    next.setAction(getIntent().getAction());
                    next.putExtras(getIntent());
                }
                startActivity(next);
                finish();
            }
        }, 850);
    }
}
