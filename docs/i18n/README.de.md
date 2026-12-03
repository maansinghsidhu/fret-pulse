# FretPulse

**Offline-Slow-Downer, A-B-Übungslooper, Sub-Cent YIN/MPM Chromatik- & Strobe-Tuner, haptisches Tap-Tempo-Metronom und lokales Akkord- & Stem-Fokus-Labor — werbefrei, trackerfrei, Open Source.**

> **Sprachen:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | **Deutsch** | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

Paket-ID: `io.appfactory.fretpulse` · Version: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, On-Device DSP

---

## Gitarrenbau-Werkbank-Design & Native Android-Features

FretPulse ist als **Taktiles Instrument** (*Luthier Bench*) gestaltet — kontraststarke Akustik-Telemetrie für Notenständer und Pedalboards ohne Login-Zwang.

| Aspekt | Umsetzung in FretPulse |
| :--- | :--- |
| **Werkbank Hell** | Warmes Elfenbeinpapier (`#F7F4EC`), Tinte (`#181715`), Bernstein (`#B45309`) und Smaragd (`#047857`) beim Einrasten |
| **Bakelit Dunkel** | Mattes Bakelit (`#131417`), Elfenbein-Tinte (`#F2EFE7`), leuchtender Bernstein (`#F59E0B`) und Smaragd (`#34D399`) |
| **Dynamische Farben** | Material You standardmäßig aus (`dynamicColor = false`), optional in den Einstellungen aktivierbar |
| **Oszilloskop & Haptik** | `TunerOscilloscopeCanvas` rastet bei `\|cents\| <= 3.0` smaragdgrün mit Haptik-Impuls ein; `WaveformLooperCanvas` liefert Haptik-Raster für A-B-Marker |
| **MediaSession-Steuerung** | `PracticePlaybackService` bietet auf Sperrbildschirm & Benachrichtigung: **Zu A**, **Start/Pause** und **-5% Tempo** |
| **Audio-Share-Target** | `ACTION_SEND` & `ACTION_VIEW` für `audio/*` öffnen Tracks direkt im A-B-Looper |
| **Glance Home-Widget** | `FretPulseWidget` zeigt Übungsserie, Gesamtminuten, letzten Ton und Direktstarts zu **Tuner** & **Looper** |
| **App-Shortcuts** | `shortcuts.xml` für **Chromatischer Tuner**, **Tap-Metronom** und **A-B-Looper** |

---

## Gratis vs. Pro (100 % On-Device DSP)

| Funktion | Gratis | Pro (On-Device DSP) |
| :--- | :---: | :---: |
| Sub-Cent YIN/MPM Chromatik- & Strobe-Tuner (Gitarre, Bass, Ukulele, Violine + Drop-D, DADGAD, Open-G & eigene) | Ja | Ja |
| Driftfreies Haptik-Tap-Metronom (`2/4`–`12/8`, ungerade Takte `5/4`, `7/8`, Unterteilungen, stummschaltbare Balken) | Ja | Ja |
| Unbegrenzter Offline-A-B-Looper & WSOLA (`0.35x`–`1.5x`, `+/-12` Halbtöne Transposition) | Ja | Ja |
| Interaktive Wellenform mit A-B-Markern & Room-Song-Presets | Ja | Ja |
| FFT-Chromagramm / Viterbi Akkord-, Tonart- & BPM-Extraktor + Gitarren-/Ukulele-/Klavierdiagramme & Kapo-Vorschlag | — | Ja |
| Harmonisch/Perkussive Trennung (HPSS) & Mid-Side/Bandpass-Fokus-Isolator (Gesang / Lead / Bass) | — | Ja |
| Progressiver Tempo-Rampen-Trainer (z. B. `65% -> 100%` in `+5%`-Schritten alle N Loops) | — | Ja |
| Offline-Export: ChordPro (`.cho`), druckbares A4-PDF-Übungsblatt und verlangsamter/transponierter WAV-Clip | — | Ja |

---

## Datenschutz & Dual-Flavor-Architektur (`foss` vs `play`)

| Garantie | `foss`-Variante (`app/src/foss/`) | `play`-Variante (`app/src/play/`) |
| :--- | :--- | :--- |
| **Netzwerkberechtigung** | **Keine `INTERNET`-Berechtigung** — strikt offline | `INTERNET` & `ACCESS_NETWORK_STATE` nur für optionale Anmeldung & Cloud-Backup |
| **DSP & Speicherung** | **100 % offline** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **100 % offline** (identische DSP-Engine und lokale Speicherung) |
| **SDKs & Werbung** | **Kein GMS, kein Firebase, keine Werbung, keine Tracker** | **Keine Werbung**; Google OAuth + Firebase Auth/Firestore strikt unter `app/src/play/` |

---

## Aus dem Quellcode bauen & Lizenz

Erfordert **JDK 17** und **Android SDK 35**. Lizenziert unter **Apache License 2.0** ([`LICENSE`](../../LICENSE)). Gebündelte Schriften unter **SIL OFL 1.1** (`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`).

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
