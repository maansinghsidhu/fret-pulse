# FretPulse（弦脉冲）

**完全离线、零广告、零追踪的开源音乐练琴工具：离线变速慢放与 A-B 循环器、亚音分 YIN/MPM 半音频闪调音器、无漂移触觉点按节拍器，以及端侧和弦与分轨聚焦实验室。**

> **语言：** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **简体中文** | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

包名：`io.appfactory.fretpulse` · 版本：`1.0.0` (`10000`) · 最低 SDK：`26` (Android 8.0) · 目标 SDK：`35` (Android 15) · 技术栈：Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, 端侧 DSP

---

## 制琴工作台设计 & 原生 Android 特性

FretPulse 作为一件**触觉乐器**（*Luthier Bench*）而设计——面向谱架与效果器板的高对比度声学遥测界面，无需登录即可开箱即用。

| 维度 | FretPulse 实现 |
| :--- | :--- |
| **浅色象牙纸** | 暖象牙纸底色 (`#F7F4EC`)、碳黑墨色 (`#181715`)、深琥珀主色 (`#B45309`) 与音准锁定祖母绿 (`#047857`) |
| **深色哑光胶木** | 哑光胶木底色 (`#131417`)、暖象牙文字 (`#F2EFE7`)、发光琥珀指针 (`#F59E0B`) 与荧光祖母绿锁定 (`#34D399`) |
| **动态取色** | Material You 默认关闭 (`dynamicColor = false`) 以保持高对比工作台配色，可在设置中开启 |
| **示波器与触觉** | `TunerOscilloscopeCanvas` 在 `\|cents\| <= 3.0` 内以祖母绿锁定并触发长按触觉脉冲；`WaveformLooperCanvas` 在 A-B 标记处提供触觉刻度反馈 |
| **MediaSession 播控** | `PracticePlaybackService` 在锁屏与通知栏提供免提按钮：**跳至 A 点**、**播放/暂停** 与 **-5% 速度** |
| **音频分享接收** | 通过 `audio/*` 的 `ACTION_SEND` 与 `ACTION_VIEW` 直接将文件打开至 A-B 循环器 |
| **Glance 桌面微件** | `FretPulseWidget` 显示练习连击、累计时长、上次调音音名及一键跳转按钮 |
| **应用快捷方式** | `shortcuts.xml` 直达**半音调音器**、**点按节拍器**与 **A-B 循环器** |

---

## 免费版 vs. Pro 版（100% 端侧 DSP）

| 功能能力 | 免费版 | Pro 版（端侧 DSP） |
| :--- | :---: | :---: |
| 亚音分 YIN/MPM 半音与频闪调音器（吉他、贝斯、尤克里里、小提琴 + Drop-D、DADGAD、Open-G 与自定义调弦） | 支持 | 支持 |
| 无漂移触觉点按节拍器（`2/4`–`12/8`、奇数拍 `5/4`、`7/8`、细分节奏、可静音重音柱） | 支持 | 支持 |
| 无限时长离线 A-B 循环器与 WSOLA 保调变速（`0.35x`–`1.5x`、`+/-12` 半音移调） | 支持 | 支持 |
| 带触觉 A-B 循环标记的交互式波形与本地 Room 曲目预设 | 支持 | 支持 |
| 端侧 FFT 色度图 / 维特比和弦、调性与 BPM 提取器 + 吉他/尤克里里/钢琴指型图及变调夹推荐 | — | 支持 |
| 端侧谐波/打击分离 (HPSS) 与中侧/带通焦点分离（独奏或弱化人声/主音/贝斯） | — | 支持 |
| 渐进提速训练器（例如每 N 次循环从 `65% -> 100%` 自动提升 `+5%`） | — | 支持 |
| 离线导出工作室：ChordPro (`.cho`)、可打印 A4 PDF 练习单及变速/变调后的 A-B WAV 片段 | — | 支持 |

---

## 隐私与双风味架构 (`foss` vs `play`)

| 承诺项 | `foss` 风味 (`app/src/foss/`) | `play` 风味 (`app/src/play/`) |
| :--- | :--- | :--- |
| **网络权限** | **零 `INTERNET` 权限** — 严格离线气隙隔离 | 仅在用户主动登录或云端备份时声明 `INTERNET` 与 `ACCESS_NETWORK_STATE` |
| **DSP 与存储** | **100% 离线**（Room、DataStore、AudioRecord/AudioTrack、MediaCodec） | **100% 离线**（相同的端侧 DSP 引擎与本地存储） |
| **SDK 与广告** | **零 GMS、零 Firebase、零广告、零追踪** | **零广告**；Google OAuth 与 Firebase Auth/Firestore 严格隔离在 `app/src/play/` |

---

## 从源码构建与开源许可

需要 **JDK 17** 与 **Android SDK 35**。代码采用 **Apache License 2.0** ([`LICENSE`](../../LICENSE)) 许可；内置字体（`Space Grotesk`、`Atkinson Hyperlegible`、`JetBrains Mono`）遵循 **SIL OFL 1.1**。

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
