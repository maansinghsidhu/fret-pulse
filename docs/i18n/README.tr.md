# FretPulse

**Çevrimdışı müzik yavaşlatıcı, A-B çalışma döngüleyicisi, sent-altı YIN/MPM kromatik strob akort cihazı, dokunsal tap-tempo metronomu ve cihaz içi akor & kanal odak laboratuvarı — sıfır reklam, sıfır izleme, açık kaynak.**

> **Diller:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | **Türkçe** | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

Paket Kimliği: `io.appfactory.fretpulse` · Sürüm: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Hedef SDK: `35` (Android 15) · Yığın: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, Cihaz İçi DSP

---

## Lutiye Tezgâhı Tasarımı ve Yerel Android Özellikleri

FretPulse, nota sehpaları ve pedalboard\'lar için yüksek kontrastlı akustik telemetri sunan, kayıt duvarı olmayan bir **Dokunsal Enstrüman** (*Luthier Bench*) olarak tasarlanmıştır.

| Boyut | FretPulse Uygulaması |
| :--- | :--- |
| **Açık Fildişi Kâğıt** | Sıcak fildişi tuval (`#F7F4EC`), kömür mürekkep (`#181715`), kehribar (`#B45309`) ve tam akortta zümrüt (`#047857`) |
| **Koyu Mat Bakalit** | Mat bakalit tuval (`#131417`), sıcak fildişi yazı (`#F2EFE7`), parlak kehribar ibre (`#F59E0B`) ve zümrüt kilit (`#34D399`) |
| **Dinamik Renk** | Özgün paleti korumak için Material You varsayılan olarak kapalıdır (`dynamicColor = false`), Ayarlardan açılabilir |
| **Osiloskop ve Dokunsal** | `TunerOscilloscopeCanvas` `\|cents\| <= 3.0` içinde zümrüt renginde kilitlenir; `WaveformLooperCanvas` A-B işaretçilerinde dokunsal tepki verir |
| **MediaSession Kontrolleri** | `PracticePlaybackService` kilit ekranında ve bildirimde **A\'ya Atla**, **Oynat/Duraklat** ve **-%5 Hız** sunar |
| **Ses Paylaşım Hedefi** | `audio/*` için `ACTION_SEND` ve `ACTION_VIEW` dosyaları doğrudan A-B Döngüleyicide açar |
| **Glance Widget** | `FretPulseWidget` çalışma serisini, toplam dakikayı, son akort edilen notayı ve hızlı kısayolları gösterir |
| **Uygulama Kısayolları** | `shortcuts.xml` ile **Kromatik Akort**, **Dokun Metronom** ve **A-B Döngüleyici** başlatma |

---

## Ücretsiz vs. Pro Sürümler (%100 Cihaz İçi DSP)

| Yetenek | Ücretsiz | Pro (Cihaz İçi DSP) |
| :--- | :---: | :---: |
| Sent-Altı YIN/MPM Kromatik ve Strob Akort (Gitar, Bas, Ukulele, Keman + Drop-D, DADGAD, Open-G ve özel) | Evet | Evet |
| Kaymasız dokunsal Tap-Tempo Metronomu (`2/4`–`12/8`, aksak ölçüler `5/4`, `7/8`, alt bölümler, vurgular) | Evet | Evet |
| Sınırsız çevrimdışı A-B Döngüleyici ve WSOLA (`0.35x`–`1.5x`, `+/-12` yarım ton transpoz) | Evet | Evet |
| Dokunsal A-B işaretçili etkileşimli dalga formu ve Room şarkı ön ayarları | Evet | Evet |
| Cihaz içi FFT Kromagram / Viterbi Akor, Ton ve BPM Çıkarıcı + Gitar/Ukulele/Piyano diyagramları ve Kapo önerisi | — | Evet |
| Cihaz içi Harmonik/Vurmalı (HPSS) ve Mid-Side/Bant Geçiren Odak İzolatörü (vokal / solo / bas) | — | Evet |
| Aşamalı Hız Rampası Eğitmeni (ör. her N döngüde `%65 -> %100` arası `+%5` otomatik hız artışı) | — | Evet |
| Çevrimdışı Dışa Aktarım: ChordPro (`.cho`), yazdırılabilir A4 PDF çalışma sayfası ve yavaşlatılmış/transpoze A-B WAV klip | — | Evet |

---

## Gizlilik ve Çift Varyant Mimarisi (`foss` vs `play`)

| Güvence | `foss` Varyantı (`app/src/foss/`) | `play` Varyantı (`app/src/play/`) |
| :--- | :--- | :--- |
| **Ağ İzinleri** | **Sıfır `INTERNET` izni** — tamamen çevrimdışı | `INTERNET` ve `ACCESS_NETWORK_STATE` yalnızca isteğe bağlı giriş ve yedekleme için |
| **DSP ve Depolama** | **%100 çevrimdışı** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **%100 çevrimdışı** (aynı DSP motoru ve yerel depolama) |
| **SDK\'lar ve Reklamlar** | **Sıfır GMS, sıfır Firebase, sıfır reklam, sıfır izleyici** | **Sıfır reklam**; Google OAuth + Firebase Auth/Firestore `app/src/play/` altında izole |

---

## Kaynaktan Derleme ve Lisans

**JDK 17** ve **Android SDK 35** gerektirir. **Apache License 2.0** ([`LICENSE`](../../LICENSE)) ile lisanslanmıştır. Dahili yazı tipleri (`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`) **SIL OFL 1.1** lisanslıdır.

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
