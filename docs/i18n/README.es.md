# FretPulse

**Ralentizador musical sin conexión, bucle de práctica A-B, afinador estroboscópico cromático YIN/MPM sub-cent, metrónomo háptico Tap-Tempo y laboratorio local de acordes y pistas — cero anuncios, cero rastreo, código abierto.**

> **Idiomas:** [English](../../README.md) | **Español** | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

ID de paquete: `io.appfactory.fretpulse` · Versión: `1.0.0` (`10000`) · SDK mínimo: `26` (Android 8.0) · SDK objetivo: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, DSP local

---

## Diseño Luthier Bench y Funciones Nativas de Android

FretPulse está diseñado como un **Instrumento Táctil** (*Analog Atelier y Banco de Luthier*) con telemetría acústica de alto contraste pensada para atriles y pedaleras, sin muros de registro.

| Dimensión | Implementación en FretPulse |
| :--- | :--- |
| **Luthier Bench Claro** | Lienzo Papel Marfil (`#F7F4EC`), tinta Carbón (`#181715`), Ámbar intenso (`#B45309`) y Esmeralda (`#047857`) al afinar |
| **Matte Bakelite Oscuro** | Lienzo Baquelita mate (`#131417`), tinta Marfil (`#F2EFE7`), aguja Ámbar luminosa (`#F59E0B`) y bloqueo Esmeralda (`#34D399`) |
| **Color Dinámico** | Material You desactivado por defecto (`dynamicColor = false`) para conservar la paleta Luthier Bench, con interruptor opcional en Ajustes |
| **Osciloscopio y Háptica** | `TunerOscilloscopeCanvas` se fija en Esmeralda dentro de `\|cents\| <= 3.0` con pulso háptico; `WaveformLooperCanvas` ofrece detentes táctiles en marcadores A-B |
| **Controles MediaSession** | `PracticePlaybackService` expone controles manos libres en pantalla de bloqueo y notificación: **Ir a A**, **Reproducir/Pausar** y **-5% Velocidad** |
| **Destino Compartir Audio** | Filtros `ACTION_SEND` y `ACTION_VIEW` para `audio/*` abren pistas directamente en el Bucle A-B y Lab de Acordes |
| **Widget Glance** | `FretPulseWidget` muestra racha, minutos totales, última nota afinada y accesos directos a **Afinador** y **Bucle** |
| **Atajos de App** | `shortcuts.xml` con accesos rápidos a **Afinador cromático**, **Metrónomo Tap** y **Bucle A-B** |

---

## Niveles Gratis vs. Pro (100 % DSP en el Dispositivo)

FretPulse usa una arquitectura de dos niveles sin cobro activo (`AppTier.FREE` / `AppTier.PRO` con `BuildConfig.BILLING_ENABLED = false`). Ambos niveles funcionan 100 % sin conexión y pueden probarse en **Ajustes**.

| Capacidad | Nivel Gratis | Nivel Pro (DSP Local) |
| :--- | :---: | :---: |
| Afinador cromático y estroboscópico YIN/MPM sub-cent (Guitarra, Bajo, Ukelele, Violín + Drop-D, DADGAD, Open-G y propios) | Sí | Sí |
| Metrónomo Tap-Tempo háptico sin deriva (`2/4`–`12/8`, compases irregulares `5/4`, `7/8`, subdivisiones, barras mutables) | Sí | Sí |
| Bucle de práctica A-B offline ilimitado y estiramiento WSOLA (`0.35x`–`1.5x`, transposición `+/-12` semitonos) | Sí | Sí |
| Forma de onda interactiva con marcadores A-B y preajustes guardados en Room | Sí | Sí |
| Extractor FFT de cromagrama / Viterbi para acordes, tonalidad y BPM + diagramas Guitarra/Ukelele/Piano y sugeridor de cejilla | — | Sí |
| Separación armónica/percusiva (HPSS) y aislador de enfoque Mid-Side/pasabanda (voz / solista / bajo) | — | Sí |
| Entrenador progresivo de velocidad (ej. `65% -> 100%` en pasos de `+5%` cada N bucles) | — | Sí |
| Estudio de exportación sin conexión: ChordPro (`.cho`), hoja PDF A4 imprimible y clip WAV A-B | — | Sí |

---

## Privacidad y Arquitectura Dual (`foss` vs `play`)

| Garantía | Variante `foss` (`app/src/foss/`) | Variante `play` (`app/src/play/`) |
| :--- | :--- | :--- |
| **Permisos de red** | **Cero permiso `INTERNET`** — estrictamente sin conexión | `INTERNET` y `ACCESS_NETWORK_STATE` solo para inicio de sesión y copia opcional |
| **DSP y almacenamiento** | **100 % sin conexión** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **100 % sin conexión** (mismo motor DSP y persistencia local) |
| **SDKs y anuncios** | **Cero GMS, cero Firebase, cero anuncios, cero rastreadores** | **Cero anuncios**; Google OAuth + Firebase Auth/Firestore aislados en `app/src/play/` |

---

## Compilar desde el Código Fuente y Licencia

Requiere **JDK 17** y **Android SDK 35** (`compileSdk = 35`, `minSdk = 26`). Licenciado bajo **Apache License 2.0** ([`LICENSE`](../../LICENSE)). Fuentes incluidas bajo **SIL OFL 1.1** (`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`).

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
