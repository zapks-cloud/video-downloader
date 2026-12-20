"""
Video extraction backend for «محمّل الفيديوهات».

Endpoints the Android app calls:
  POST /info      {"url": "..."}  -> {"title","duration","thumbnail","formats":[...]}
  GET  /download  ?url=...&format=... -> streams the media file

Run:  uvicorn app:app --host 0.0.0.0 --port 8000
Deps: fastapi, uvicorn[standard], yt-dlp  (+ ffmpeg installed on the host)
"""
import os
import shutil
import tempfile

from fastapi import FastAPI, HTTPException, Query
from fastapi.responses import FileResponse, JSONResponse
from pydantic import BaseModel
import yt_dlp

API_KEY = os.environ.get("VDL_API_KEY", "")  # optional shared secret
MAX_HEIGHT = int(os.environ.get("VDL_MAX_HEIGHT", "1080"))

app = FastAPI(title="Video Downloader backend", version="1.0.0")


class InfoRequest(BaseModel):
    url: str


def _opts():
    return {
        "quiet": True,
        "no_warnings": True,
        "noplaylist": True,
        "socket_timeout": 20,
        # Cloud/datacenter IPs are often blocked by YouTube; a WARP/proxy
        # sidecar is the usual workaround (see README).
        "proxy": os.environ.get("VDL_PROXY", "") or None,
    }


def _check_key(key: str):
    if API_KEY and key != API_KEY:
        raise HTTPException(status_code=401, detail="invalid api key")


@app.get("/health")
def health():
    return {"ok": True, "yt_dlp": yt_dlp.version.__version__}


@app.post("/info")
def info(req: InfoRequest, key: str = ""):
    _check_key(key)
    if not req.url.startswith(("http://", "https://")):
        raise HTTPException(status_code=400, detail="invalid url")
    try:
        with yt_dlp.YoutubeDL(_opts()) as ydl:
            data = ydl.extract_info(req.url, download=False)
    except Exception as exc:  # private video, unsupported site, bot check...
        raise HTTPException(status_code=422, detail=str(exc)[:300])

    formats = []
    for f in data.get("formats") or []:
        if f.get("vcodec") == "none" and f.get("acodec") == "none":
            continue
        height = f.get("height") or 0
        if height and height > MAX_HEIGHT:
            continue
        audio_only = f.get("vcodec") == "none" and f.get("acodec") != "none"
        label = "صوت فقط" if audio_only else (f"{height}p" if height else (f.get("format_note") or "جودة متاحة"))
        formats.append({
            "id": str(f.get("format_id")),
            "label": label,
            "height": height,
            "filesize": f.get("filesize") or f.get("filesize_approx") or 0,
            "ext": f.get("ext") or "mp4",
            "audio_only": audio_only,
        })
    formats.sort(key=lambda x: (x["audio_only"], -(x["height"] or 0)))
    return {
        "title": data.get("title") or "فيديو",
        "duration": int(data.get("duration") or 0),
        "thumbnail": data.get("thumbnail") or "",
        "extractor": data.get("extractor_key") or "generic",
        "formats": formats,
    }


@app.get("/download")
def download(url: str = Query(...), format: str = "best", key: str = ""):
    _check_key(key)
    if not url.startswith(("http://", "https://")):
        raise HTTPException(status_code=400, detail="invalid url")

    tmpdir = tempfile.mkdtemp(prefix="vdl-")
    opts = _opts()
    opts.update({
        "format": format if format not in ("best", "orig") else "bv*+ba/b",
        "outtmpl": os.path.join(tmpdir, "%(title).80s.%(ext)s"),
        "merge_output_format": "mp4",
    })
    try:
        with yt_dlp.YoutubeDL(opts) as ydl:
            ydl.extract_info(url, download=True)
    except Exception as exc:
        shutil.rmtree(tmpdir, ignore_errors=True)
        raise HTTPException(status_code=422, detail=str(exc)[:300])

    files = [os.path.join(tmpdir, f) for f in os.listdir(tmpdir)]
    if not files:
        shutil.rmtree(tmpdir, ignore_errors=True)
        raise HTTPException(status_code=500, detail="download produced no file")
    path = max(files, key=os.path.getsize)
    return FileResponse(path, filename=os.path.basename(path),
                        media_type="application/octet-stream",
                        background=None)


@app.exception_handler(404)
def not_found(request, exc):
    return JSONResponse({"detail": "not found"}, status_code=404)
