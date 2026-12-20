package com.zaid.vdl;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class LockActivity extends Activity {

    private StringBuilder entered = new StringBuilder();
    private LinearLayout dots;
    private TextView msg;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(ThemeHelper.wrap(base));
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_lock);
        dots = findViewById(R.id.dots);
        msg = findViewById(R.id.lockMsg);
        GridLayout keys = findViewById(R.id.keys);
        drawDots();

        String[] labels = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "مسح", "0", "⌫"};
        for (String l : labels) {
            TextView k = new TextView(this);
            k.setText(l);
            k.setTextSize(l.length() > 1 ? 14 : 22);
            k.setTextColor(getColor(R.color.text));
            k.setGravity(Gravity.CENTER);
            int size = dp(74);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = size;
            lp.height = size;
            lp.setMargins(dp(6), dp(6), dp(6), dp(6));
            k.setLayoutParams(lp);
            k.setBackgroundResource(R.drawable.bg_input);
            k.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    onKey(((TextView) v).getText().toString());
                }
            });
            keys.addView(k);
        }

        View bio = findViewById(R.id.lockBio);
        if (Build.VERSION.SDK_INT >= 28 && Prefs.biometric()) {
            bio.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { promptBiometric(); }
            });
            promptBiometric();
        } else {
            bio.setVisibility(View.GONE);
        }
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void onKey(String k) {
        if (k.equals("مسح")) {
            entered.setLength(0);
        } else if (k.equals("⌫")) {
            if (entered.length() > 0) entered.setLength(entered.length() - 1);
        } else if (entered.length() < 4) {
            entered.append(k);
        }
        drawDots();
        if (entered.length() == 4) verify();
    }

    private void drawDots() {
        dots.removeAllViews();
        for (int i = 0; i < 4; i++) {
            View d = new View(this);
            int size = dp(14);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(dp(7), 0, dp(7), 0);
            d.setLayoutParams(lp);
            d.setBackgroundResource(R.drawable.bg_icon_circle);
            d.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    getColor(i < entered.length() ? R.color.accent : R.color.surface2)));
            dots.addView(d);
        }
    }

    private void verify() {
        if (Utils.hash(entered.toString()).equals(Prefs.pin())) {
            open();
        } else {
            entered.setLength(0);
            drawDots();
            msg.setText("رمز غير صحيح، حاول مرة أخرى");
            Toast.makeText(this, "رمز غير صحيح", Toast.LENGTH_SHORT).show();
        }
    }

    private void promptBiometric() {
        if (Build.VERSION.SDK_INT < 28) return;
        try {
            BiometricPrompt prompt = new BiometricPrompt.Builder(this)
                    .setTitle("فتح محمّل الفيديوهات")
                    .setSubtitle("استخدم بصمتك")
                    .setNegativeButton("استخدام الرمز", getMainExecutor(), new android.content.DialogInterface.OnClickListener() {
                        @Override public void onClick(android.content.DialogInterface d, int w) { }
                    })
                    .build();
            prompt.authenticate(new CancellationSignal(), getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                            open();
                        }
                    });
        } catch (Exception ignored) {
        }
    }

    private void open() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
