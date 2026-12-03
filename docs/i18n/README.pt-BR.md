# FretPulse

**Redutor de velocidade musical offline, looper de prática A-B, afinador estroboscópico cromático YIN/MPM sub-cent, metrônomo háptico Tap-Tempo e laboratório local de acordes e faixas — zero anúncios, zero rastreamento, código aberto.**

> **Idiomas:** [English](../../README.md) | [Español](README.es.md) | **Português (Brasil)** | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

ID do pacote: `io.appfactory.fretpulse` · Versão: `1.0.0` (`10000`) · SDK mínimo: `26` (Android 8.0) · SDK alvo: `35` (Android 15) · Stack: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, DSP local

---

## Design Luthier Bench e Recursos Nativos Android

O FretPulse foi projetado como um **Instrumento Tátil** (*Bancada de Luthier*) com telemetria acústica de alto contraste feita para estantes de partitura e pedaleiras, sem barreiras de cadastro.

| Dimensão | Implementação no FretPulse |
| :--- | :--- |
| **Luthier Bench Claro** | Fundo Papel Marfim (`#F7F4EC`), tinta Carvão (`#181715`), Âmbar (`#B45309`) e Esmeralda (`#047857`) ao afinar |
| **Matte Bakelite Escuro** | Fundo Baquelite (`#131417`), tinta Marfim (`#F2EFE7`), ponteiro Âmbar (`#F59E0B`) e trava Esmeralda (`#34D399`) |
| **Cor Dinâmica** | Material You desativado por padrão (`dynamicColor = false`) para preservar a paleta Luthier Bench, com opção nas Configurações |
| **Osciloscópio e Háptica** | `TunerOscilloscopeCanvas` trava em Esmeralda dentro de `\|cents\| <= 3.0` com pulso háptico; `WaveformLooperCanvas` possui detentes nos marcadores A-B |
| **Controles MediaSession** | `PracticePlaybackService` oferece controles na tela de bloqueio e notificação: **Ir para A**, **Tocar/Pausar** e **-5% Velocidade** |
| **Compartilhamento de Áudio** | Filtros `ACTION_SEND` e `ACTION_VIEW` para `audio/*` abrem faixas diretamente no Looper A-B |
| **Widget Glance** | `FretPulseWidget` exibe sequência de prática, minutos totais, última nota afinada e atalhos para **Afinador** e **Looper** |
| **Atalhos do App** | `shortcuts.xml` para **Afinador cromático**, **Metrônomo Tap** e **Looper A-B** |

---

## Planos Grátis vs. Pro (100% DSP no Dispositivo)

| Recurso | Grátis | Pro (DSP Local) |
| :--- | :---: | :---: |
| Afinador cromático e estroboscópico YIN/MPM sub-cent (Violão/Guitarra, Baixo, Ukulele, Violino + Drop-D, DADGAD, Open-G e personalizados) | Sim | Sim |
| Metrônomo Tap-Tempo háptico sem deriva (`2/4`–`12/8`, compassos ímpares `5/4`, `7/8`, subdivisões, acentos) | Sim | Sim |
| Looper de prática A-B offline ilimitado e WSOLA (`0.35x`–`1.5x`, transposição `+/-12` semitons) | Sim | Sim |
| Forma de onda interativa com marcadores A-B e presets salvos em Room | Sim | Sim |
| Extrator FFT de cromagrama / Viterbi para acordes, tom e BPM + diagramas Violão/Ukulele/Piano e capotraste | — | Sim |
| Separação harmônica/percussiva (HPSS) e isolador de foco Mid-Side/passa-faixa (voz / solo / graves) | — | Sim |
| Treinador progressivo de velocidade (ex.: `65% -> 100%` em `+5%` a cada N loops) | — | Sim |
| Exportação offline: ChordPro (`.cho`), folha PDF A4 imprimível e clipe WAV A-B | — | Sim |

---

## Privacidade e Arquitetura Dual (`foss` vs `play`)

| Garantia | Variante `foss` (`app/src/foss/`) | Variante `play` (`app/src/play/`) |
| :--- | :--- | :--- |
| **Permissões de rede** | **Zero permissão `INTERNET`** — estritamente offline | `INTERNET` e `ACCESS_NETWORK_STATE` apenas para login e backup opcional |
| **DSP e armazenamento** | **100% offline** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **100% offline** (mesmo motor DSP e persistência local) |
| **SDKs e anúncios** | **Zero GMS, zero Firebase, zero anúncios, zero rastreadores** | **Zero anúncios**; Google OAuth + Firebase Auth/Firestore isolados em `app/src/play/` |

---

## Compilar da Fonte e Licença

Requer **JDK 17** e **Android SDK 35**. Licenciado sob **Apache License 2.0** ([`LICENSE`](../../LICENSE)). Fontes empacotadas sob **SIL OFL 1.1** (`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`).

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
