package com.zaid.vdl;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LinkParser {
    public static final int DIRECT = 0;
    public static final int HLS = 1;
    public static final int PLATFORM = 2;
    public static final int UNKNOWN = 3;

    private static final Pattern URL = Pattern.compile("https?://[^\\s\"'<>\\\\]+", Pattern.CASE_INSENSITIVE);

    public static List<String> extract(String text) {
        Set<String> out = new LinkedHashSet<>();
        if (text == null) return new ArrayList<>();
        Matcher m = URL.matcher(text);
        while (m.find()) {
            String u = m.group().trim();
            while (u.length() > 8 && ",.;)]}\"'".indexOf(u.charAt(u.length() - 1)) >= 0) {
                u = u.substring(0, u.length() - 1);
            }
            out.add(u);
        }
        return new ArrayList<>(out);
    }

    public static String firstUrl(String text) {
        List<String> l = extract(text);
        return l.isEmpty() ? "" : l.get(0);
    }

    public static boolean looksLikeUrl(String s) {
        return s != null && s.trim().toLowerCase(Locale.US).matches("^https?://\\S+$");
    }

    public static int kind(String url) {
        String u = url.toLowerCase(Locale.US);
        if (u.contains(".m3u8")) return HLS;
        String[] platforms = {"youtube.com", "youtu.be", "facebook.com", "fb.watch", "instagram.com",
                "tiktok.com", "twitter.com", "x.com", "vimeo.com", "dailymotion.com", "twitch.tv",
                "snapchat.com", "pinterest.", "reddit.com", "soundcloud.com", "threads.net"};
        for (String p : platforms) if (u.contains(p)) return PLATFORM;
        String[] exts = {".mp4", ".webm", ".mkv", ".mov", ".m4v", ".avi", ".flv", ".ts", ".3gp",
                ".mp3", ".m4a", ".aac", ".ogg", ".wav", ".opus"};
        for (String e : exts) if (u.contains(e)) return DIRECT;
        return UNKNOWN;
    }

    public static String titleFromUrl(String url) {
        try {
            String path = url;
            int q = path.indexOf('?');
            if (q > 0) path = path.substring(0, q);
            int hash = path.indexOf('#');
            if (hash > 0) path = path.substring(0, hash);
            while (path.endsWith("/") && path.length() > 8) path = path.substring(0, path.length() - 1);
            String name = path.substring(path.lastIndexOf('/') + 1);
            int dot = name.lastIndexOf('.');
            if (dot > 0) name = name.substring(0, dot);
            name = name.replace('_', ' ').replace('+', ' ').trim();
            try {
                name = java.net.URLDecoder.decode(name, "UTF-8");
            } catch (Exception ignored) {
            }
            if (name.isEmpty()) name = "فيديو";
            return name;
        } catch (Exception e) {
            return "فيديو";
        }
    }

    public static String extFromUrl(String url) {
        String u = url.toLowerCase(Locale.US);
        int q = u.indexOf('?');
        if (q > 0) u = u.substring(0, q);
        int dot = u.lastIndexOf('.');
        if (dot > 0 && u.length() - dot <= 6) return u.substring(dot);
        return ".mp4";
    }
}
