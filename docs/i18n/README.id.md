# FretPulse

**Pemutar lambat musik offline, looper latihan A-B, tuner strobo kromatik YIN/MPM sub-cent, metronom tap-tempo haptik, dan lab akor & fokus stem di perangkat — bebas iklan, bebas pelacakan, open source.**

> **Bahasa:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | **Bahasa Indonesia** | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

ID Paket: `io.appfactory.fretpulse` · Versi: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, On-Device DSP

---

## Desain Meja Luthier & Fitur Native Android

FretPulse dirancang sebagai **Instrumen Taktil** (*Luthier Bench*)—telemetri akustik kontras tinggi untuk standar musik dan pedalboard tanpa dinding login.

| Dimensi | Implementasi FretPulse |
| :--- | :--- |
| **Luthier Bench Terang** | Kanvas Paper-Ivory (`#F7F4EC`), tinta Arang (`#181715`), Amber (`#B45309`), dan Zamrud (`#047857`) saat pas |
| **Matte Bakelite Gelap** | Kanvas Bakelite (`#131417`), tinta Gading (`#F2EFE7`), jarum Amber (`#F59E0B`), dan kunci Zamrud (`#34D399`) |
| **Warna Dinamis** | Material You nonaktif secara default (`dynamicColor = false`) untuk menjaga palet asli, dapat diaktifkan di Pengaturan |
| **Osiloskop & Haptik** | `TunerOscilloscopeCanvas` mengunci Zamrud dalam `\|cents\| <= 3.0`; `WaveformLooperCanvas` memberi detent haptik pada marker A-B |
| **Kontrol MediaSession** | `PracticePlaybackService` menyediakan kontrol layar kunci & notifikasi: **Lompat ke A**, **Putar/Jeda**, dan **-5% Kecepatan** |
| **Target Berbagi Audio** | Filter `ACTION_SEND` dan `ACTION_VIEW` untuk `audio/*` membuka trek langsung ke Looper A-B |
| **Widget Glance** | `FretPulseWidget` menampilkan streak latihan, total menit, nada terakhir, dan pintasan cepat ke **Tuner** & **Looper** |
| **Pintasan Aplikasi** | `shortcuts.xml` untuk **Tuner Kromatik**, **Metronom Ketuk**, dan **Looper A-B** |

---

## Paket Gratis vs. Pro (100% DSP di Perangkat)

| Kemampuan | Paket Gratis | Paket Pro (DSP Lokal) |
| :--- | :---: | :---: |
| Tuner Kromatik & Strobo YIN/MPM Sub-Cent (Gitar, Bas, Ukulele, Biola + Drop-D, DADGAD, Open-G & kustom) | Ya | Ya |
| Metronom Tap-Tempo Haptik Bebas-Geser (`2/4`–`12/8`, birama ganjil `5/4`, `7/8`, subdivisi, bilah aksen) | Ya | Ya |
| Looper Praktik A-B Offline Tanpa Batas & WSOLA (`0.35x`–`1.5x`, transposisi `+/-12` seminada) | Ya | Ya |
| Gelombang interaktif dengan marker A-B & preset lagu tersimpan di Room | Ya | Ya |
| Ekstraktor Akor, Kunci & BPM FFT Kromagram / Viterbi + diagram Gitar/Ukulele/Piano & saran kapo | — | Ya |
| Pemisahan Harmonik/Perkusi (HPSS) & Isolator Fokus Mid-Side/Bandpass (vokal / lead / bas) | — | Ya |
| Pelatih Speed-Ramp Progresif (naikkan tempo otomatis mis. `65% -> 100%` tiap N loop) | — | Ya |
| Studio Ekspor Offline: ChordPro (`.cho`), lembar latihan PDF A4 siap cetak, dan klip WAV A-B | — | Ya |

---

## Privasi & Arsitektur Dual-Flavor (`foss` vs `play`)

| Jaminan | Varian `foss` (`app/src/foss/`) | Varian `play` (`app/src/play/`) |
| :--- | :--- | :--- |
| **Izin Jaringan** | **Nol izin `INTERNET`** — offline sepenuhnya | `INTERNET` & `ACCESS_NETWORK_STATE` hanya untuk login & cadangan opsional |
| **DSP & Penyimpanan** | **100% offline** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **100% offline** (mesin DSP dan penyimpanan lokal yang identik) |
| **SDK & Iklan** | **Nol GMS, nol Firebase, nol iklan, nol pelacak** | **Nol iklan**; Google OAuth + Firebase Auth/Firestore terisolasi di `app/src/play/` |

---

## Bangun dari Kode Sumber & Lisensi

Memerlukan **JDK 17** dan **Android SDK 35**. Berlisensi **Apache License 2.0** ([`LICENSE`](../../LICENSE)). Font bawaan (`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`) berlisensi **SIL OFL 1.1**.

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
