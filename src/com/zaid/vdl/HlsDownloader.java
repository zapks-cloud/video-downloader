package com.zaid.vdl;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

public class HlsDownloader {

    public interface Sink {
        void onProgress(long done, long total);
        void check() throws Exception;
    }

    public static void download(DownloadItem it, File part, Sink sink) throws Exception {
        String base = it.url;
        String referer = it.src;
        String playlist = Resolver.fetch(base, referer);
        if (playlist.contains("#EXT-X-STREAM-INF")) {
            String variant = Resolver.pickHls(base, it.quality);
            if (!variant.equals(base)) {
                base = variant;
                playlist = Resolver.fetch(base, referer);
            }
        }
        List<String> segments = new ArrayList<>();
        String keyUri = null;
        byte[] key = null;
        String ivHex = null;
        for (String raw : playlist.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("#EXT-X-KEY")) {
                if (line.contains("METHOD=AES-128")) {
                    keyUri = attr(line, "URI");
                    ivHex = attr(line, "IV");
                }
            } else if (!line.startsWith("#")) {
                segments.add(Resolver.absolute(base, line));
            }
        }
        if (segments.isEmpty()) throw new java.io.IOException("ملف البث لا يحتوي على مقاطع قابلة للتحميل");
        if (keyUri != null) {
            key = Resolver.fetch(Resolver.absolute(base, keyUri), referer).getBytes("ISO-8859-1");
        }
        it.total = segments.size();
        it.done = 0;
        FileOutputStream out = new FileOutputStream(part, false);
        try {
            for (int i = 0; i < segments.size(); i++) {
                sink.check();
                byte[] data = fetchBytes(segments.get(i), referer);
                if (key != null && data.length > 16) {
                    byte[] iv = ivHex != null ? hexToBytes(ivHex.replace("0x", "")) : sequenceIv(i);
                    data = Aes.decrypt(data, key, iv);
                }
                out.write(data);
                it.done = i + 1;
                sink.onProgress(it.done, it.total);
            }
            out.flush();
        } finally {
            out.close();
        }
    }

    private static byte[] sequenceIv(int index) {
        byte[] iv = new byte[16];
        iv[12] = (byte) ((index >> 24) & 0xff);
        iv[13] = (byte) ((index >> 16) & 0xff);
        iv[14] = (byte) ((index >> 8) & 0xff);
        iv[15] = (byte) (index & 0xff);
        return iv;
    }

    private static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] out = new byte[len / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private static String attr(String line, String name) {
        int i = line.indexOf(name + "=\"");
        if (i < 0) return null;
        int s = i + name.length() + 2;
        int e = line.indexOf('"', s);
        return e > s ? line.substring(s, e) : null;
    }

    private static byte[] fetchBytes(String url, String referer) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        Http.apply(c, referer);
        java.io.InputStream in = c.getInputStream();
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[32768];
        int r;
        while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
        in.close();
        c.disconnect();
        return bos.toByteArray();
    }
}
