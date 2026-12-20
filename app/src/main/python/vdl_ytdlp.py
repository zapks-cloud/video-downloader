import json, os, sys

_update_dir = None
_qjs_path = None

def set_qjs_path(path):
    """مسار محرك QuickJS المرفق في التطبيق (يُمرَّر من Java)."""
    global _qjs_path
    _qjs_path = path

def set_update_dir(path):
    """مجلد محرك محدَّث يدوياً (يُحمَّل من داخل التطبيق) يُقدَّم على المحرك المدمج."""
    global _update_dir
    _update_dir = path
    if path and os.path.isdir(path) and path not in sys.path:
        sys.path.insert(0, path)

def version():
    try:
        import yt_dlp
        return yt_dlp.version.__version__
    except Exception as e:
        return "ERR " + str(e)

def suitable(url):
    try:
        from yt_dlp.extractor import gen_extractors
        for ie in gen_extractors():
            try:
                if ie.suitable(url) and ie.IE_NAME != 'generic':
                    return ie.IE_NAME
            except Exception:
                pass
        return ""
    except Exception:
        return ""

def probe(url):
    try:
        import yt_dlp
    except Exception as e:
        return json.dumps({"error": "engine: " + str(e)})
    opts = {
        'quiet': True, 'no_warnings': True, 'skip_download': True,
        'noplaylist': True, 'socket_timeout': 25, 'retries': 2,
        'extractor_retries': 1, 'nocheckcertificate': True,
    }
    if _qjs_path and os.path.exists(_qjs_path):
        try:
            os.chmod(_qjs_path, 0o755)
        except Exception:
            pass
        opts['js_runtimes'] = {'quickjs': {'path': _qjs_path}}
    try:
        with yt_dlp.YoutubeDL(opts) as ydl:
            info = ydl.extract_info(url, download=False)
        if info and 'entries' in info:
            entries = [e for e in info['entries'] if e]
            info = entries[0] if entries else {}
        formats = []
        for f in (info.get('formats') or []):
            if f.get('ext') in ('mhtml',): continue
            if f.get('protocol') in ('m3u8_native','m3u8','http_dash_segments') and not f.get('url'):
                continue
            v = f.get('vcodec') or 'none'
            a = f.get('acodec') or 'none'
            if v == 'none' and a == 'none': continue
            formats.append({
                'id': str(f.get('format_id') or ''),
                'ext': f.get('ext') or '',
                'height': int(f.get('height') or 0),
                'vcodec': v, 'acodec': a,
                'size': int(f.get('filesize') or f.get('filesize_approx') or 0),
                'url': f.get('url') or '',
                'proto': f.get('protocol') or '',
            })
        return json.dumps({
            'title': info.get('title') or '',
            'duration': int(info.get('duration') or 0),
            'thumb': info.get('thumbnail') or '',
            'extractor': info.get('extractor_key') or info.get('extractor') or '',
            'webpage': info.get('webpage_url') or url,
            'direct': info.get('url') or '',
            'proto': info.get('protocol') or '',
            'formats': formats,
        })
    except Exception as e:
        msg = str(e)
        low = msg.lower()
        if 'sign in' in low or 'login' in low or 'private' in low or 'cookies' in low:
            return json.dumps({"error": "private", "detail": msg[:400]})
        if 'drm' in low:
            return json.dumps({"error": "drm", "detail": msg[:400]})
        return json.dumps({"error": "extract", "detail": msg[:400]})


def download(url, outtmpl, format_id=None, progress_path=None, cancel_path=None):
    """ينزّل الملف بمحرك yt-dlp نفسه (يتولى الترويسات والكوكيز وHLS)."""
    try:
        import yt_dlp
    except Exception as e:
        return json.dumps({"error": "engine: " + str(e)})

    def hook(d):
        try:
            if cancel_path and os.path.exists(cancel_path):
                raise Exception('cancelled')
            if not progress_path:
                return
            st = d.get('status')
            if st == 'downloading':
                total = d.get('total_bytes') or d.get('total_bytes_estimate') or 0
                done = d.get('downloaded_bytes') or 0
                with open(progress_path, 'w') as f:
                    f.write(json.dumps({'done': int(done), 'total': int(total), 'speed': int(d.get('speed') or 0)}))
            elif st == 'finished':
                with open(progress_path, 'w') as f:
                    f.write(json.dumps({'done': 1, 'total': 1, 'finished': 1}))
        except Exception:
            pass

    opts = {
        'quiet': True, 'no_warnings': True, 'noplaylist': True,
        'outtmpl': outtmpl, 'progress_hooks': [hook],
        'socket_timeout': 25, 'retries': 3, 'nocheckcertificate': True,
        'concurrent_fragment_downloads': 4,
    }
    if format_id:
        opts['format'] = format_id
    if _qjs_path and os.path.exists(_qjs_path):
        opts['js_runtimes'] = {'quickjs': {'path': _qjs_path}}
    try:
        with yt_dlp.YoutubeDL(opts) as ydl:
            info = ydl.extract_info(url, download=True)
            path = ydl.prepare_filename(info)
        return json.dumps({"ok": True, "path": path, "title": info.get('title') or ''})
    except Exception as e:
        msg = str(e)
        low = msg.lower()
        code = 'download'
        if 'sign in' in low or 'login' in low or 'private' in low or 'cookies' in low: code = 'private'
        elif 'drm' in low: code = 'drm'
        elif '429' in low or 'too many requests' in low: code = 'limit'
        return json.dumps({"error": code, "detail": msg[:400]})
