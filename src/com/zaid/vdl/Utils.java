package com.zaid.vdl;

import java.util.Locale;

public class Utils {

    public static String bytes(long b) {
        if (b <= 0) return "0 م.ب";
        double kb = b / 1024.0;
        if (kb < 1024) return String.format(Locale.US, "%.0f ك.ب", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.US, "%.1f م.ب", mb);
        return String.format(Locale.US, "%.2f ج.ب", mb / 1024.0);
    }

    public static String duration(long ms) {
        if (ms <= 0) return "00:00";
        long total = ms / 1000;
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    public static String speed(long bytesPerSec) {
        if (bytesPerSec <= 0) return "";
        return bytes(bytesPerSec) + "/ث";
    }

    public static String eta(long remaining, long perSec) {
        if (perSec <= 0 || remaining <= 0) return "";
        long sec = remaining / perSec;
        if (sec < 60) return "باقي " + sec + " ثانية";
        if (sec < 3600) return "باقي " + (sec / 60) + " دقيقة";
        return "باقي " + (sec / 3600) + " ساعة";
    }

    public static String cleanName(String name) {
        if (name == null) name = "video";
        name = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
        if (name.length() > 80) name = name.substring(0, 80);
        return name.isEmpty() ? "video" : name;
    }

    public static String hash(String s) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(s.hashCode());
        }
    }
}
