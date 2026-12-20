# خادم استخراج روابط المنصات — yt-dlp backend

خادم صغير يعطي التطبيق نقطتين فقط:

```
POST /info      {"url": "..."}   →  {"title","duration","thumbnail","formats":[…]}
GET  /download  ?url=…&format=…  →  تدفّق ملف الفيديو
```

## التشغيل محلياً

```bash
cd server
pip install -r requirements.txt
# يلزم ffmpeg على الجهاز
uvicorn app:app --host 0.0.0.0 --port 8000
```

أو عبر Docker:

```bash
cd server
docker compose up -d --build
```

## النشر على Oracle Always Free (0 دولار)

1. أنشئ حساب Oracle Cloud Free Tier (بطاقة للتحقق فقط، لا خصم).
2. أنشئ VM من نوع **Ampere A1 (ARM)** بنظام Ubuntu 24.04.
3. افتح المنفذ 8000 في Security List (أو استخدم Caddy/nginx لشهادة HTTPS).
4. على الـVM:
   ```bash
   sudo apt update && sudo apt install -y docker.io docker-compose-v2
   git clone https://github.com/zapks-cloud/video-downloader.git
   cd video-downloader/server && sudo docker compose up -d --build
   ```
5. ضع في التطبيق: الإعدادات ← خادم استخراج روابط المنصات ← `http://<VM-IP>:8000`

**مهم:** يوتيوب يحجب عناوين مراكز البيانات. إن ظهر «Sign in to confirm you're not a bot» فعّل حاوية WARP في `docker-compose.yml` واضبط `VDL_PROXY=socks5://warp:1080`، أو استخدم VPS عادياً (Hetzner من 5.49 يورو شهرياً).

## النشر على Hetzner (مدفوع، أوثق)

```bash
ssh root@<ip>
apt update && apt install -y docker.io docker-compose-v2 git
git clone https://github.com/zapks-cloud/video-downloader.git
cd video-downloader/server && docker compose up -d --build
```

ثم اضبط عنوان الخادم في التطبيق. للـHTTPS استخدم Caddy:

```
vdl.example.com {
    reverse_proxy localhost:8000
}
```

## متغيّرات البيئة

| المتغيّر | الوصف |
|---|---|
| `VDL_API_KEY` | مفتاح اختياري؛ عند ضبطه يجب إرساله كـ`?key=` (التطبيق يرسله تلقائياً إن أُضيف للعنوان) |
| `VDL_MAX_HEIGHT` | أقصى ارتفاع للجودات المعروضة (افتراضي 1080) |
| `VDL_PROXY` | بروكسي لطلبات yt-dlp، مثل `socks5://warp:1080` |

## تنبيه

استخدام الخادم لتحميل محتوى محمي بحقوق النشر أو مخالف لشروط المنصات مسؤولية من يشغّله.
