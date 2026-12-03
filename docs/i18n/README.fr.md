# FretPulse

**Ralentisseur musical hors ligne, boucleur d'entraînement A-B, accordeur stroboscopique chromatique YIN/MPM sub-cent, métronome haptique Tap-Tempo et laboratoire d'accords embarqué — zéro pub, zéro traceur, open source.**

> **Langues :** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | **Français** | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

ID du paquet : `io.appfactory.fretpulse` · Version : `1.0.0` (`10000`) · SDK min : `26` (Android 8.0) · SDK cible : `35` (Android 15) · Stack : Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, DSP local

---

## Design Établi de Luthier & Fonctions Natives Android

FretPulse est conçu comme un **Instrument Tactile** (*Établi de Luthier*) offrant une télémétrie acoustique à contraste élevé pour pupitres et pedalboards, sans mur de connexion.

| Dimension | Implémentation FretPulse |
| :--- | :--- |
| **Établi Clair** | Fond Papier Ivoire (`#F7F4EC`), encre Charbon (`#181715`), Ambre (`#B45309`) et Émeraude (`#047857`) à l'accordage |
| **Bakélite Sombre** | Fond Bakélite mat (`#131417`), encre Ivoire (`#F2EFE7`), aiguille Ambre (`#F59E0B`) et verrou Émeraude (`#34D399`) |
| **Couleur Dynamique** | Material You désactivé par défaut (`dynamicColor = false`) pour préserver la palette Établi, activable dans Paramètres |
| **Oscilloscope & Haptique** | `TunerOscilloscopeCanvas` se verrouille en Émeraude à `\|cents\| <= 3.0` avec impulsion haptique ; `WaveformLooperCanvas` gère les crans tactiles A-B |
| **Contrôles MediaSession** | `PracticePlaybackService` expose sur écran verrouillé et notification : **Aller à A**, **Lire/Pause** et **-5% Vitesse** |
| **Partage Audio** | `ACTION_SEND` et `ACTION_VIEW` pour `audio/*` ouvrent les pistes directement dans le Boucleur A-B |
| **Widget Glance** | `FretPulseWidget` affiche série, minutes totales, dernière note accordée et raccourcis vers **Accordeur** et **Boucleur** |
| **Raccourcis d'App** | `shortcuts.xml` vers **Accordeur chromatique**, **Métronome Tap** et **Boucle A-B** |

---

## Formules Gratuit vs. Pro (100 % DSP sur l'Appareil)

| Capacité | Gratuit | Pro (DSP Local) |
| :--- | :---: | :---: |
| Accordeur chromatique & stroboscopique YIN/MPM sub-cent (Guitare, Basse, Ukulélé, Violon + Drop-D, DADGAD, Open-G & perso) | Oui | Oui |
| Métronome Tap-Tempo haptique sans dérive (`2/4`–`12/8`, mesures asymétriques `5/4`, `7/8`, subdivisions, accents) | Oui | Oui |
| Boucleur A-B hors ligne illimité & WSOLA (`0.35x`–`1.5x`, transposition `+/-12` demi-tons) | Oui | Oui |
| Forme d'onde interactive avec marqueurs A-B & préréglages Room | Oui | Oui |
| Extracteur FFT chromagramme / Viterbi accords, tonalité & BPM + diagrammes Guitare/Ukulélé/Piano et capodastre | — | Oui |
| Séparation harmonique/percussive (HPSS) & isolateur Mid-Side/passe-bande (voix / solo / basse) | — | Oui |
| Entraîneur progressif de vitesse (ex. `65% -> 100%` par paliers de `+5%` toutes les N boucles) | — | Oui |
| Studio d'export hors ligne : ChordPro (`.cho`), fiche PDF A4 imprimable et boucle WAV A-B | — | Oui |

---

## Confidentialité & Architecture Duale (`foss` vs `play`)

| Garantie | Variante `foss` (`app/src/foss/`) | Variante `play` (`app/src/play/`) |
| :--- | :--- | :--- |
| **Permissions réseau** | **Zéro permission `INTERNET`** — strictement hors ligne | `INTERNET` et `ACCESS_NETWORK_STATE` uniquement pour connexion & synchro optionnelle |
| **DSP & stockage** | **100 % hors ligne** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **100 % hors ligne** (moteur DSP et stockage local identiques) |
| **SDKs & pubs** | **Zéro GMS, zéro Firebase, zéro pub, zéro traceur** | **Zéro pub** ; Google OAuth + Firebase Auth/Firestore isolés dans `app/src/play/` |

---

## Compiler depuis les Sources & Licence

Requiert **JDK 17** et **Android SDK 35**. Sous licence **Apache License 2.0** ([`LICENSE`](../../LICENSE)). Polices intégrées sous **SIL OFL 1.1** (`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`).

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
