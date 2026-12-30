# صدى كابشن — SadaCaption 🎬

تطبيق أندرويد مفتوح المصدر لصناعة **كابشن وترجمة تلقائية (Auto Caption)** للفيديوهات بسرعة عالية وباعتماد **ذكاء اصطناعي مجاني بالكامل**، مع واجهة عربية كاملة (`RTL`) ودعم التصدير المباشر لفيديو `MP4` وملفات `SRT / VTT`.

---

## 📥 تحميل التطبيق (APK)

- **تحميل مباشر (v1.0.0 — 17 MB):** [SadaCaption-v1.0.0.apk](https://github.com/mansourcod-rgb/SadaCaption/raw/main/releases/SadaCaption-v1.0.0.apk)
- **صفحة الإصدار:** [Releases v1.0.0](https://github.com/mansourcod-rgb/SadaCaption/releases/tag/v1.0.0)
- **المتطلبات:** أندرويد 7.0+ (`arm64-v8a`)

---

## ✨ أبرز المزايا

- **محركان مجانيان للذكاء الاصطناعي:**
  1. **السحابي فائق السرعة — Groq Whisper (`whisper-large-v3-turbo` / `v3`)**: يحوّل دقيقة فيديو خلال ثوانٍ معدودة بدقة ممتازة للعربية والفرنسية والإنجليزية وأكثر من 99 لغة، مع توقيت دقيق لكل كلمة (يحتاج مفتاح API مجاني من `console.groq.com/keys`).
  2. **المحلي بدون إنترنت — `whisper.cpp`**: يعمل 100% داخل الهاتف **بدون أي مفتاح API أو حساب أو إنترنت** بعد تنزيل النموذج مرة واحدة داخل التطبيق (`Tiny 75MB` / `Base 142MB` / `Small 466MB`).
- **استخراج صوت فائق السرعة**: يعيد تغليف مسار `AAC` مباشرة بدون إعادة ترميز عند استخدام الوضع السحابي لتصغير الحجم وتسريع المعالجة.
- **استوديو تعديل متكامل**: معاينة حية عبر Media3 ExoPlayer، تعديل النص، إزاحة التوقيت `±0.1s`، إضافة/حذف الأسطر، وتقسيم ذكي لعدد الكلمات في كل سطر.
- **تصاميم كابشن احترافية (Reels / TikTok / Shorts)**: 5 قوالب جاهزة، تحكم في الحجم والموضع العمودي وشفافية الخلفية، خط **Tajawal** المدمج لدعم العربية واللاتينية، وتمييز الكلمة النشطة أثناء النطق.
- **تصدير جاهز**: دمج الكابشن مباشرة داخل فيديو **MP4** (عبر Media3 Transformer) وحفظه في `Movies/SadaCaption`، أو تصدير/مشاركة ملفات **SRT** و **VTT** ونسخ النص الكامل.

---

## 🛠️ التقنيات المستخدمة

- **Kotlin** + **Jetpack Compose** + **Material 3** (تصميم داكن + دعم RTL كامل)
- **AndroidX Media3** (`ExoPlayer` للمعاينة + `Transformer` لدمج الكابشن في MP4)
- **Whisper Android (`dev.ffmpegkit-maintained:whisper-android`)** — مكتبة `whisper.cpp` جاهزة لـ `arm64-v8a`
- **Groq Whisper API** عبر **OkHttp** + **Kotlinx Serialization**
- خط **Tajawal** (`Regular` / `Bold` / `ExtraBold`)

---

## 🏗️ البناء من المصدر

المتطلبات: JDK 17+، Android SDK (API 35)، و Gradle 8.8+ (أو فتح المشروع مباشرة في Android Studio).

```bash
gradle assembleRelease
```

سيتم إنشاء ملف الـ APK في:
`app/build/outputs/apk/release/app-release.apk`

> **ملاحظة**: نسخة `release` موقّعة بمفتاح التطوير للتثبيت المباشر على الهاتف؛ للنشر على متجر Google Play أضف keystore خاصاً بك في `app/build.gradle.kts`.
