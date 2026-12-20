package com.zaid.vdl;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * يلتقط روابط الوسائط التي تمر في متصفح التطبيق: طلبات الشبكة + عناصر video/source + JSON-LD.
 * لا خادم ولا استخراج خارجي: كل شيء داخل الجهاز.
 */
public class MediaCapture {

    public static final String JS_HOOK =
            "(function(){if(window.__vdlHook)return;window.__vdlHook=true;window.__vdlMedia=[];"
            + "function add(u,t){try{if(!u)return;u=String(u);if(u.indexOf('blob:')===0)return;"
            + "if(!/^https?:/i.test(u))return;"
            + "if(!/\\.mp4|\\.m3u8|\\.webm|videoplayback|\\/video\\/|mime=video|fbcdn|cdninstagram|tiktokcdn|googlevideo/i.test(u))return;"
            + "if(/\\.ts(\\?|$)|\\.m4s(\\?|$)/i.test(u))return;"
            + "for(var i=0;i<window.__vdlMedia.length;i++){if(window.__vdlMedia[i].u===u)return;}"
            + "window.__vdlMedia.push({u:u,t:t||''});}catch(e){}}"
            + "var oO=XMLHttpRequest.prototype.open;XMLHttpRequest.prototype.open=function(m,u){add(u,'xhr');return oO.apply(this,arguments);};"
            + "if(window.fetch){var of=window.fetch;window.fetch=function(r){try{add(typeof r==='string'?r:(r&&r.url),'fetch');}catch(e){}return of.apply(this,arguments);};}"
            + "var p=HTMLMediaElement.prototype;var sp=p.setAttribute;"
            + "p.setAttribute=function(n,v){try{if(n==='src')add(v,'attr');}catch(e){}return sp.apply(this,arguments);};"
            + "var oa=HTMLMediaElement.prototype.play;HTMLMediaElement.prototype.play=function(){try{scan();}catch(e){}return oa.apply(this,arguments);};"
            + "function scan(){try{var v=document.querySelectorAll('video,source');"
            + "for(var i=0;i<v.length;i++){add(v[i].currentSrc||v[i].src,'dom');"
            + "var s=v[i].querySelectorAll?v[i].querySelectorAll('source'):[];"
            + "for(var j=0;j<s.length;j++)add(s[j].src,'dom');}}catch(e){}}"
            + "window.__vdlScan=scan;setTimeout(scan,1500);setTimeout(scan,4000);})();";

    public static final String JS_COLLECT =
            "(function(){try{var out=[];var seen={};"
            + "if(window.__vdlMedia){for(var i=0;i<window.__vdlMedia.length;i++){var x=window.__vdlMedia[i];if(!seen[x.u]){seen[x.u]=1;out.push(x);}}}"
            + "try{if(window.__vdlScan)window.__vdlScan();}catch(e){}"
            + "if(window.__vdlMedia){for(var k=0;k<window.__vdlMedia.length;k++){var y=window.__vdlMedia[k];if(!seen[y.u]){seen[y.u]=1;out.push(y);}}}"
            + "var v=document.querySelectorAll('video,source');"
            + "for(var j=0;j<v.length;j++){var u=v[j].currentSrc||v[j].src;if(u&&!seen[u]){seen[u]=1;out.push({u:u,t:'dom'});}}"
            + "var ld=document.querySelectorAll('script[type=\"application/ld+json\"]');"
            + "for(var m=0;m<ld.length;m++){try{var j2=JSON.parse(ld[m].textContent);var arr=Array.isArray(j2)?j2:[j2];"
            + "for(var n=0;n<arr.length;n++){var c=arr[n]&&arr[n].contentUrl;if(c&&!seen[c]){seen[c]=1;out.push({u:c,t:'ld'});}}}catch(e){}}"
            + "return JSON.stringify(out.slice(0,40));}catch(e){return '[]';}})();";

    public static class Candidate {
        public final String url;
        public final String how;
        public Candidate(String url, String how) {
            this.url = url;
            this.how = how;
        }
        public String label() {
            String u = url.toLowerCase(Locale.US);
            if (u.contains(".m3u8")) return "بث HLS (m3u8)";
            if (u.contains("googlevideo")) return "يوتيوب (رابط موقّع)";
            if (u.contains("fbcdn")) return "فيديو فيسبوك";
            if (u.contains("cdninstagram")) return "فيديو انستغرام";
            if (u.contains("tiktokcdn")) return "فيديو تيك توك";
            if (u.contains(".webm")) return "فيديو WebM";
            if (u.contains(".mp4")) return "فيديو MP4";
            return "وسائط";
        }
    }

    /** هل يبدو الرابط ملف وسائط يمكن تنزيله؟ */
    public static boolean looksLikeMedia(String url) {
        if (url == null) return false;
        String u = url.toLowerCase(Locale.US);
        if (u.startsWith("blob:") || u.startsWith("data:")) return false;
        if (!u.startsWith("http")) return false;
        if (u.matches(".*\\.ts(\\?|$).*") || u.matches(".*\\.m4s(\\?|$).*")) return false;
        return u.contains(".mp4") || u.contains(".m3u8") || u.contains(".webm")
                || u.contains("videoplayback") || u.contains("/video/") || u.contains("mime=video")
                || u.contains("fbcdn") || u.contains("cdninstagram") || u.contains("tiktokcdn")
                || u.contains("googlevideo");
    }

    public static List<Candidate> parse(String json) {
        List<Candidate> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        try {
            org.json.JSONArray arr = new org.json.JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.getJSONObject(i);
                String u = o.optString("u", "");
                if (!looksLikeMedia(u)) continue;
                if (seen.add(u)) out.add(new Candidate(u, o.optString("t", "")));
            }
        } catch (Exception ignored) {
        }
        return out;
    }
}
