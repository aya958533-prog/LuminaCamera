# Lumina Camera

تطبيق كاميرا أندرويد متطور مستوحى من تجربة كاميرا الآيفون (مبني بـ Kotlin + Jetpack Compose + CameraX 1.4 + Camera2 Interop).

## التحميل المباشر على أندرويد (Direct APK Download)

اضغط هنا لتحميل التطبيق مباشرة على موبايلك (**Android 8.0 فأحدث** — حجم `18 MB`):

**[⬇️ تحميل LuminaCamera-v1.0.apk](https://github.com/aya958533-prog/LuminaCamera/raw/main/downloads/LuminaCamera-v1.0.apk)**

## أبرز المميزات
- **واجهة مستوحاة من كاميرا الآيفون:** زوم سريع (`0.5×` / `1×` / `2×` / `3×` / `5×` حسب عدسات جهازك)، تقريب بالإصبعين، `Tap-to-Focus` مع شريط إضاءة الشمس `Exposure` وقفل `AE/AF LOCK`، شبكة توازن `3×3 Grid`، وميزان أفق ذكي.
- **لايف فوتو (Live Photo / Motion Photo v2):** تسجيل حركة متزامنة مع صوت اختياري وتغليف بصيغة **Google Motion Photo v2** عشان تشتغل في Google Photos وجوه استوديو التطبيق بالضغط المطوّل مع أوضاع `LIVE` و `LOOP` و `0.6×`.
- **أنماط تصوير (Photographic Styles) + Smart HDR:** 7 ستايلات جاهزة (`Natural`, `Rich`, `Vibrant`, `Warm Gold`, `Cool Editorial`, `Mono`, `Original`) مع معاينة مباشرة وشريطَي `Tone` و `Warmth`.
- **أوضاع متعددة:** صورة، بورتريه (`BOKEH` الهاردوير أو عزل ناعم)، ليلي (`NIGHT`)، فيديو (`1080p`/`4K` مع `Pause/Resume` والتقاط صور أثناء التصوير)، ووضع **PRO** يدوي (`EV`, `ISO`, `Shutter`, `WB`, `Manual Focus`).
- **استوديو ومحرر مدمج:** مقارنة قبل/بعد، إعادة تلوين الصور وحفظ نسخة، عرض `EXIF`، مشاركة وحذف.
- **دعم العربية والإنجليزية** مع التبديل من الإعدادات.

## خطوات التثبيت على أندرويد
1. اضغط على رابط التحميل فوق لحفظ ملف `LuminaCamera-v1.0.apk`.
2. افتح الملف وفعّل **السماح بتثبيت التطبيقات غير المعروفة** (Install unknown apps).
3. عند فتح التطبيق، اسمح بأذونات **الكاميرا** و**الميكروفون**.

## البناء من الكود
```bash
gradle assembleDebug
```
