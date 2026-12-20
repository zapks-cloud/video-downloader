package com.zaid.vdl;

import android.content.Context;
import android.content.res.Configuration;

public class ThemeHelper {

    public static Context wrap(Context base) {
        int mode = Prefs.getInt("theme", 0); // 0 = system, 1 = light, 2 = dark
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        int current = cfg.uiMode & Configuration.UI_MODE_NIGHT_MASK;
        int target = current;
        if (mode == 1) target = Configuration.UI_MODE_NIGHT_NO;
        else if (mode == 2) target = Configuration.UI_MODE_NIGHT_YES;
        if (target == current) return base;
        cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK) | target;
        return base.createConfigurationContext(cfg);
    }

    public static boolean isDark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }
}
