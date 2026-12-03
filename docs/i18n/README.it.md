# FretPulse

**Rallentatore musicale offline, looper di pratica A-B, accordatore stroboscopico cromatico YIN/MPM sub-cent, metronomo aptico Tap-Tempo e laboratorio locale di accordi e tracce — zero pubblicità, zero tracciamento, open source.**

> **Lingue:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | **Italiano** | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

ID pacchetto: `io.appfactory.fretpulse` · Versione: `1.0.0` (`10000`) · SDK min: `26` (Android 8.0) · SDK target: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, DSP locale

---

## Design Banco da Liutaio e Funzioni Native Android

FretPulse è progettato come uno **Strumento Tattile** (*Banco da Liutaio*) con telemetria acustica ad alto contrasto pensata per leggii e pedaliere, senza obblighi di registrazione.

| Aspetto | Implementazione in FretPulse |
| :--- | :--- |
| **Banco Chiaro** | Sfondo Carta Avorio (`#F7F4EC`), inchiostro Carbone (`#181715`), Ambra (`#B45309`) e Smeraldo (`#047857`) all'accordatura |
| **Bachelite Scura** | Sfondo Bachelite opaco (`#131417`), inchiostro Avorio (`#F2EFE7`), ago Ambra (`#F59E0B`) e blocco Smeraldo (`#34D399`) |
| **Colore Dinamico** | Material You disattivato di default (`dynamicColor = false`) per preservare la palette, attivabile nelle Impostazioni |
| **Oscilloscopio e Aptica** | `TunerOscilloscopeCanvas` si blocca in Smeraldo entro `\|cents\| <= 3.0` con impulso aptico; `WaveformLooperCanvas` offre scatti tattili sui marker A-B |
| **Controlli MediaSession** | `PracticePlaybackService` offre controlli su schermata di blocco e notifica: **Vai ad A**, **Riproduci/Pausa** e **-5% Velocità** |
| **Condivisione Audio** | I filtri `ACTION_SEND` e `ACTION_VIEW` per `audio/*` aprono i brani direttamente nel Looper A-B |
| **Widget Glance** | `FretPulseWidget` mostra serie, minuti totali, ultima nota accordata e scorciatoie per **Accordatore** e **Looper** |
| **Scorciatoie App** | `shortcuts.xml` per **Accordatore cromatico**, **Metronomo Tap** e **Looper A-B** |

---

## Livelli Gratis vs. Pro (100% DSP sul Dispositivo)

| Funzionalità | Gratis | Pro (DSP Locale) |
| :--- | :---: | :---: |
| Accordatore cromatico e stroboscopico YIN/MPM sub-cent (Chitarra, Basso, Ukulele, Violino + Drop-D, DADGAD, Open-G e personalizzate) | Sì | Sì |
| Metronomo Tap-Tempo aptico senza deriva (`2/4`–`12/8`, tempi dispari `5/4`, `7/8`, suddivisioni, accenti) | Sì | Sì |
| Looper A-B offline illimitato e WSOLA (`0.35x`–`1.5x`, trasposizione `+/-12` semitoni) | Sì | Sì |
| Forma d'onda interattiva con marcatori A-B e preset salvati in Room | Sì | Sì |
| Estrattore FFT cromagramma / Viterbi di accordi, tonalità e BPM + diagrammi Chitarra/Ukulele/Pianoforte e capotasto | — | Sì |
| Separazione armonica/percussiva (HPSS) e isolatore Mid-Side/passabanda (voce / solista / basso) | — | Sì |
| Trainer progressivo di velocità (es. `65% -> 100%` a passi di `+5%` ogni N loop) | — | Sì |
| Studio di esportazione offline: ChordPro (`.cho`), foglio PDF A4 stampabile e clip WAV A-B | — | Sì |

---

## Privacy e Architettura Duale (`foss` vs `play`)

| Garanzia | Variante `foss` (`app/src/foss/`) | Variante `play` (`app/src/play/`) |
| :--- | :--- | :--- |
| **Permessi di rete** | **Zero permessi `INTERNET`** — strettamente offline | `INTERNET` e `ACCESS_NETWORK_STATE` solo per accesso e backup cloud opzionale |
| **DSP e archiviazione** | **100% offline** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **100% offline** (identico motore DSP e persistenza locale) |
| **SDK e pubblicità** | **Zero GMS, zero Firebase, zero annunci, zero tracker** | **Zero annunci**; Google OAuth + Firebase Auth/Firestore isolati in `app/src/play/` |

---

## Compilazione da Sorgente e Licenza

Richiede **JDK 17** e **Android SDK 35**. Rilasciato sotto **Apache License 2.0** ([`LICENSE`](../../LICENSE)). Font inclusi sotto **SIL OFL 1.1** (`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`).

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
