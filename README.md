# FretPulse

![FretPulse Feature Graphic](fastlane/metadata/android/en-US/images/featureGraphic.png)

<!-- SCREENSHOTS:START -->
## Screenshots

| Screen 1 | Screen 2 | Screen 3 | Screen 4 |
| :---: | :---: | :---: | :---: |
| <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="210" alt="fret-pulse screenshot 1" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="210" alt="fret-pulse screenshot 2" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="210" alt="fret-pulse screenshot 3" /> | <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="210" alt="fret-pulse screenshot 4" /> |
<!-- SCREENSHOTS:END -->

**Offline music slow-downer, A-B practice looper, sub-cent YIN/MPM chromatic strobe tuner, haptic tap-tempo metronome, and on-device chord & stem focus lab — zero ads, zero tracking, open source.**

> **Languages:** English | [Español](docs/i18n/README.es.md) | [Português (Brasil)](docs/i18n/README.pt-BR.md) | [Français](docs/i18n/README.fr.md) | [Deutsch](docs/i18n/README.de.md) | [Italiano](docs/i18n/README.it.md) | [日本語](docs/i18n/README.ja.md) | [한국어](docs/i18n/README.ko.md) | [简体中文](docs/i18n/README.zh-CN.md) | [हिन्दी](docs/i18n/README.hi.md) | [Bahasa Indonesia](docs/i18n/README.id.md) | [Türkçe](docs/i18n/README.tr.md) | [العربية](docs/i18n/README.ar.md)

[![Product Page](https://img.shields.io/badge/Product%20Page-Northfield%20Software-B45309?style=flat)](https://maansinghsidhu.github.io/northfield-software-ltd/apps/fret-pulse.html)
[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](https://github.com/maansinghsidhu/fret-pulse/releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](LICENSE)

- **Official App Page & Privacy Policy**: [maansinghsidhu.github.io/northfield-software-ltd/apps/fret-pulse.html](https://maansinghsidhu.github.io/northfield-software-ltd/apps/fret-pulse.html)
- **Direct FOSS APK Downloads**: [GitHub Releases](https://github.com/maansinghsidhu/fret-pulse/releases)

Package ID: `io.appfactory.fretpulse` · Version: `1.0.0` (`10000`) · Min SDK: `26` (Android 8.0) · Target SDK: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, On-Device DSP

---

## Luthier Bench Design & Native Android Features

FretPulse is crafted as a **Tactile Instrument** (*Analog Atelier & Teenage-Engineering-Inspired Luthier Bench*)—focused, high-contrast acoustic telemetry built for music stands and pedalboards with zero login walls or neon slop.

| Dimension | FretPulse Implementation |
| :--- | :--- |
| **Luthier Bench Light** | Warm Paper-Ivory (`#F7F4EC`) canvas, Machined Charcoal Ink (`#181715`), High-Contrast Deep Amber (`#B45309`) primary, Deep Anodized Emerald (`#047857`) in-tune lock |
| **Matte Bakelite Dark** | Matte Bakelite (`#131417`) canvas, Warm Ivory Ink (`#F2EFE7`), Luminous Amber (`#F59E0B`) oscilloscope needle, Luminous Signal Emerald (`#34D399` / `#10B981`) lock |
| **Dynamic Color** | Material You dynamic tinting is **off by default** (`dynamicColor = false`) to preserve the Luthier Bench palette on first launch, with an optional toggle in Settings |
| **Oscilloscope & Haptics** | `TunerOscilloscopeCanvas` snaps dead-still in Signal Emerald within `\|cents\| <= 3.0` with a `LongPress` lock pulse; `WaveformLooperCanvas` fires `TextHandleMove` detents on A-B markers |
| **MediaSession Controls** | `PracticePlaybackService` exposes hands-free lock-screen & ongoing notification actions: **Jump to A**, **Play/Pause**, and **-5% Speed** |
| **Audio Share Target** | `ACTION_SEND` and `ACTION_VIEW` intent filters for `audio/*` open backing tracks and recordings directly in the A-B Looper & Chord Lab |
| **Glance Home Widget** | `FretPulseWidget` displays practice streak, total minutes, last tuned note, and 1-tap shortcuts to **Tuner** and **Looper** |
| **Static App Shortcuts** | `shortcuts.xml` launcher shortcuts for **Chromatic Tuner**, **Tap Metronome**, and **A-B Looper** |

---

## Free vs. Pro Tiers (100% On-Device DSP)

FretPulse uses a zero-billing two-tier architecture (`AppTier.FREE` / `AppTier.PRO` via `EntitlementRepository` and `LocalPreviewEntitlementRepository`, with `BuildConfig.BILLING_ENABLED = false`). Both tiers are 100% offline and can be switched anytime in **Settings** via the runtime **Free ↔ Pro Preview** toggle.

| Capability | Free Tier | Pro Tier (On-Device DSP) |
| :--- | :---: | :---: |
| Sub-cent YIN/MPM Chromatic & Strobe Tuner (Guitar, Bass, Ukulele, Violin + Drop-D, DADGAD, Open-G & custom tunings) | Yes | Yes |
| Zero-drift haptic Tap-Tempo Metronome (`2/4`–`12/8`, odd meters `5/4`, `7/8`, subdivisions, mutable accent bars) | Yes | Yes |
| Unlimited offline A-B Practice Looper & WSOLA Time-Stretcher (`0.35x`–`1.5x`, `+/-12` semitone transpose, zero 25% cutoffs) | Yes | Yes |
| Interactive scrubbable waveform with tactile A-B loop markers & saved Room song presets | Yes | Yes |
| On-device FFT Chromagram / Viterbi Chord, Key & BPM Timeline Extractor + Guitar/Ukulele/Piano voicings & Capo suggester | — | Yes |
| On-device Harmonic/Percussive (HPSS) & Mid-Side/Bandpass Focus Isolator (vocals / lead / bass focus) | — | Yes |
| Progressive Speed-Ramp Trainer (auto-steps tempo e.g. `65% -> 100%` by `+5%` every N clean loops) | — | Yes |
| Offline Export Studio: ChordPro (`.cho`), printable A4 PDF practice sheet, and slowed/transposed/isolated A-B WAV clip | — | Yes |

---

## Privacy & Dual-Flavor Architecture (`foss` vs `play`)

FretPulse cleanly separates distribution channels along the `distribution` Gradle product flavor dimension in `app/build.gradle.kts`:

| Guarantee | `foss` Flavor (`app/src/foss/`) | `play` Flavor (`app/src/play/`) |
| :--- | :--- | :--- |
| **Network Permissions** | **Zero `INTERNET` permission** — strictly offline and air-gapped | `INTERNET` & `ACCESS_NETWORK_STATE` declared only for optional user-triggered sign-in & backup sync |
| **Core DSP & Storage** | **100% offline** (Room, DataStore, AudioRecord/AudioTrack, MediaExtractor/MediaCodec) | **100% offline** (identical DSP engine and local Room/DataStore persistence) |
| **Proprietary SDKs & Ads** | **Zero GMS, zero Firebase, zero ads, zero trackers** | **Zero ads**; Credential Manager Google OAuth + Firebase Auth & Firestore strictly isolated under `app/src/play/` |
| **Account & Cloud Sync** | No sign-up wall; local JSON backup codec only | Optional sign-in only; tenant-isolated Firestore path `tenants/fret-pulse/users/{uid}/...` with automatic Local Preview snapshot fallback when unprovisioned or offline |
| **F-Droid Hygiene** | `dependenciesInfo { includeInApk = false; includeInBundle = false }`; `com.google.gms.google-services` plugin skipped for standalone FOSS tasks | Play-only plugin application gated on `src/play/google-services.json` and Play tasks |

---

## Build From Source

Requires **JDK 17** and **Android SDK Platform 35** (`compileSdk = 35`, `minSdk = 26`).

```bash
# Build the open-source FOSS debug APK (zero GMS/Firebase/INTERNET)
./gradlew assembleFossDebug

# Run JVM unit & Robolectric Compose UI tests for the FOSS flavor
./gradlew testFossDebugUnitTest

# Build the Google Play debug APK
./gradlew assemblePlayDebug

# Build the reproducible FOSS release APK
./gradlew assembleFossRelease
```

---

## License & Credits

- **Source License**: Licensed under the **Apache License, Version 2.0** — see [LICENSE](LICENSE).
- **Bundled Typography (SIL OFL 1.1)**: All 6 font files in `app/src/main/res/font/` are bundled locally under the **SIL Open Font License 1.1** with zero network font requests:
  - **Space Grotesk** (`space_grotesk_bold.ttf`, `space_grotesk_medium.ttf`) — display & headline hierarchy, chord labels, note names
  - **Atkinson Hyperlegible** (`atkinson_hyperlegible_regular.ttf`, `atkinson_hyperlegible_bold.ttf`) — accessible UI body and labels
  - **JetBrains Mono** (`jetbrains_mono_regular.ttf`, `jetbrains_mono_medium.ttf`) — tabular (`tnum`) Hz, cent offset, BPM, speed %, and A-B timestamp readouts
