# FretPulse (فريت بالس)

**مبطئ موسيقي دون إنترنت، ومكرر تمرين A-B، وموالف كروماتيكي وستروب YIN/MPM فائق الدقة، ومترونوم لمسي لنقر الإيقاع، ومختبر كوردات وفصل مسارات على الجهاز — بلا إعلانات، بلا تتبع، ومفتوح المصدر.**

> **اللغات:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | **العربية**

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

معرف الحزمة: `io.appfactory.fretpulse` · الإصدار: `1.0.0` (`10000`) · الحد الأدنى SDK: `26` (Android 8.0) · المستهدف SDK: `35` (Android 15) · التقنيات: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, معالجة DSP على الجهاز

---

## تصميم طاولة صانع الأعواد وميزات أندرويد الأصلية

صُمم FretPulse بوصفه **آلة موسيقية لمسية** (*Luthier Bench*) بقياس صوتي عالي التباين يناسب حوامل النوتة ولوحات المؤثرات، دون أي جدار تسجيل دخول.

| البُعد | التنفيذ في FretPulse |
| :--- | :--- |
| **الطاولة الفاتحة** | خلفية ورق عاجي (`#F7F4EC`)، وحبر فحمي (`#181715`)، وكهرمان (`#B45309`)، وزمردي (`#047857`) عند ثبات النغمة |
| **الباكليت الداكن** | خلفية باكليت مطفي (`#131417`)، وحبر عاجي (`#F2EFE7`)، ومؤشر كهرماني (`#F59E0B`)، وقفل زمردي (`#34D399`) |
| **الألوان الديناميكية** | خيار Material You معطّل افتراضياً (`dynamicColor = false`) للحفاظ على لوحة الألوان، مع مفتاح تفعيل في الإعدادات |
| **الأوسيلوسكوب والاهتزاز** | يثبت `TunerOscilloscopeCanvas` بالزمردي ضمن `\|cents\| <= 3.0` مع نبضة لمسية؛ ويوفر `WaveformLooperCanvas` استجابة لمسية لعلامات A-B |
| **تحكم MediaSession** | يوفر `PracticePlaybackService` أزرار شاشة القفل والإشعارات: **الانتقال إلى A**، **تشغيل/إيقاف**، و**-5% سرعة** |
| **هدف مشاركة الصوت** | مرشحات `ACTION_SEND` و`ACTION_VIEW` لملفات `audio/*` تفتح المقاطع مباشرة في مكرر A-B |
| **أداة Glance** | تعرض `FretPulseWidget` سلسلة التمرين وإجمالي الدقائق وآخر نغمة مضبوطة واختصارات **الموالف** و**المكرر** |
| **اختصارات التطبيق** | `shortcuts.xml` للانتقال الفوري إلى **الموالف الكروماتيكي** و**مترونوم النقر** و**مكرر A-B** |

---

## الفئة المجانية مقابل Pro (معالجة DSP 100% على الجهاز)

| الميزة | الفئة المجانية | فئة Pro (DSP محلي) |
| :--- | :---: | :---: |
| موالف كروماتيكي وستروب YIN/MPM فائق الدقة (غيتار، باص، يوكوليلي، كمان + Drop-D وDADGAD وOpen-G ومخصص) | نعم | نعم |
| مترونوم لمسي لنقر الإيقاع بلا انحراف (`2/4`–`12/8`، أوزان فردية `5/4` و`7/8`، تقسيمات، نبرات قابلة للكتم) | نعم | نعم |
| مكرر A-B غير محدود دون إنترنت ومحرك WSOLA (`0.35x`–`1.5x`، نقل طبقة `+/-12` نصف درجة) | نعم | نعم |
| موجة صوتية تفاعلية مع علامات A-B وإعدادات مسبقة محفوظة في Room | نعم | نعم |
| مستخرج FFT / Viterbi للكوردات والمقام وBPM + مخططات الغيتار واليوكوليلي والبيانو واقتراح الكابو | — | نعم |
| فصل الهارموني/الإيقاع (HPSS) وعازل التركيز Mid-Side/Bandpass (الغناء / العزف المنفرد / الباص) | — | نعم |
| مدرب التسريع التدريجي (رفع السرعة تلقائياً مثلاً `65% -> 100%` بمقدار `+5%` كل N دورات) | — | نعم |
| التصدير دون إنترنت: ملفات ChordPro (`.cho`)، وورقة تمرين PDF A4 قابلة للطباعة، ومقطع WAV | — | نعم |

---

## الخصوصية والبنية الثنائية (`foss` مقابل `play`)

| الضمان | نسخة `foss` (`app/src/foss/`) | نسخة `play` (`app/src/play/`) |
| :--- | :--- | :--- |
| **أذونات الشبكة** | **صفر أذونات `INTERNET`** — تعمل دون إنترنت بالكامل | يُطلب `INTERNET` و`ACCESS_NETWORK_STATE` فقط لتسجيل الدخول والمزامنة الاختيارية |
| **المعالجة والتخزين** | **100% دون إنترنت** (Room، DataStore، AudioRecord/AudioTrack، MediaCodec) | **100% دون إنترنت** (نفس محرك DSP والتخزين المحلي) |
| **الحزم والإعلانات** | **بلا GMS، بلا Firebase، بلا إعلانات، بلا تتبع** | **بلا إعلانات**؛ Google OAuth وFirebase Auth/Firestore معزولان في `app/src/play/` |

---

## البناء من المصدر والترخيص

يتطلب **JDK 17** و**Android SDK 35**. مرخص بموجب **Apache License 2.0** ([`LICENSE`](../../LICENSE)). الخطوط المضمنة (`Space Grotesk` و`Atkinson Hyperlegible` و`JetBrains Mono`) مرخصة بموجب **SIL OFL 1.1**.

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
