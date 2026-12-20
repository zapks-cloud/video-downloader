package com.zaid.vdl;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    private static SharedPreferences sp;

    public static void init(Context c) {
        sp = c.getSharedPreferences("vdl", Context.MODE_PRIVATE);
    }

    public static int getInt(String k, int def) { return sp.getInt(k, def); }
    public static void setInt(String k, int v) { sp.edit().putInt(k, v).apply(); }
    public static boolean getBool(String k, boolean def) { return sp.getBoolean(k, def); }
    public static void setBool(String k, boolean v) { sp.edit().putBoolean(k, v).apply(); }
    public static String get(String k, String def) { return sp.getString(k, def); }
    public static void set(String k, String v) { sp.edit().putString(k, v).apply(); }

    public static int parallel() { return Math.max(1, Math.min(5, getInt("parallel", 3))); }
    public static boolean wifiOnly() { return getBool("wifiOnly", false); }
    public static String quality() { return get("quality", "720p"); }
    public static String server() { return get("server", ""); }
    public static boolean lockEnabled() { return getBool("lock", false); }
    public static String pin() { return get("pin", ""); }
    public static boolean biometric() { return getBool("bio", true); }
    public static int sort() { return getInt("sort", 0); }
    public static int theme() { return getInt("theme", 0); }
}
