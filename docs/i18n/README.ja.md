# FretPulse（フレットパルス）

**広告なし・トラッキングゼロ・オープンソースの完全オフライン練習ツール：速度変更 A-B ルーパー、サブセント精度 YIN/MPM クロマチック＆ストロボチューナー、触覚タップテンポ・メトロノーム、端末内コード＆パート分離ラボ。**

> **言語:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | **日本語** | [한국어](README.ko.md) | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

パッケージ ID: `io.appfactory.fretpulse` · バージョン: `1.0.0` (`10000`) · 最小 SDK: `26` (Android 8.0) · ターゲット SDK: `35` (Android 15) · 技術構成: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, 端末内 DSP

---

## ルシアー・ベンチデザインと Android ネイティブ機能

FretPulse は譜面台やペダルボード上での視認性に特化した **触覚的楽器（Luthier Bench）** として設計されており、ログイン不要で即座に演奏練習に入れます。

| 項目 | FretPulse の実装 |
| :--- | :--- |
| **ライト（ペーパーアイボリー）** | 温かみのある紙面調 (`#F7F4EC`)、チャコール文字 (`#181715`)、アンバー (`#B45309`) と合致時エメラルド (`#047857`) |
| **ダーク（マットベークライト）** | 落ち着きのあるベークライト黒 (`#131417`)、アイボリー文字 (`#F2EFE7`)、発光アンバー針 (`#F59E0B`) とエメラルド (`#34D399`) |
| **ダイナミックカラー** | 初回起動時の統一感を保つため Material You は既定でオフ (`dynamicColor = false`)、設定で切替可能 |
| **オシロスコープ＆触覚** | `TunerOscilloscopeCanvas` は `\|cents\| <= 3.0` でエメラルド点灯＋触覚フィードバック。`WaveformLooperCanvas` は A-B マーカーでクリック感触を発生 |
| **MediaSession 連携** | `PracticePlaybackService` がロック画面と通知欄に **Aへ戻る**、**再生/一時停止**、**-5% 速度** 操作を提供 |
| **音声共有ターゲット** | `audio/*` の `ACTION_SEND` / `ACTION_VIEW` で他アプリから直接 A-B ルーパーへ取り込み |
| **Glance ウィジェット** | `FretPulseWidget` が練習連続日数、累計時間、最終音程とワンタップ起動を表示 |
| **アプリショートカット** | `shortcuts.xml` でチューナー、メトロノーム、A-B ルーパーを直起動 |

---

## 無料プラン vs. Pro（100% 端末内 DSP）

| 機能 | 無料プラン | Pro（端末内 DSP） |
| :--- | :---: | :---: |
| サブセント YIN/MPM クロマチック＆ストロボチューナー（ギター/ベース/ウクレレ/バイオリン＋Drop-D・DADGAD・Open-G・カスタム） | 対応 | 対応 |
| ドリフトゼロ触覚タップテンポ・メトロノーム（`2/4`–`12/8`、変拍子 `5/4`・`7/8`、細分化、強拍切替） | 対応 | 対応 |
| 無制限オフライン A-B ルーパー＆WSOLA 速度変更（`0.35x`–`1.5x`、音程維持、`+/-12` 半音移調） | 対応 | 対応 |
| A-B マーカー付きインタラクティブ波形＆Room プリセット保存 | 対応 | 対応 |
| FFT クロマグラム / ビタビによるコード・キー・BPM 自動抽出＋ギター/ウクレレ/ピアノ図・カポ提案 | — | 対応 |
| 調和音／打楽器音（HPSS）分離＆Mid-Side／バンドパス・フォーカス分離（ボーカル/リード/ベース） | — | 対応 |
| 段階的スピードランプ・トレーナー（N ループごとに `65% -> 100%` へ `+5%` ずつ自動加速） | — | 対応 |
| オフライン書出：ChordPro (`.cho`)、印刷用 A4 PDF 譜面、減速/移調済み A-B WAV クリップ | — | 対応 |

---

## プライバシーとデュアルフレーバー構成（`foss` vs `play`）

| 保証項目 | `foss` 版 (`app/src/foss/`) | `play` 版 (`app/src/play/`) |
| :--- | :--- | :--- |
| **ネットワーク権限** | **`INTERNET` 権限ゼロ** — 完全オフライン動作 | 任意のログイン・クラウド同期用にのみ `INTERNET` と `ACCESS_NETWORK_STATE` を宣言 |
| **DSP と保存** | **100% オフライン** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **100% オフライン**（同一の DSP エンジンとローカル保存） |
| **SDK と広告** | **GMS ゼロ・Firebase ゼロ・広告ゼロ・トラッカーゼロ** | **広告ゼロ**。Google OAuth と Firebase Auth/Firestore は `app/src/play/` に厳格分離 |

---

## ソースからのビルドとライセンス

**JDK 17** および **Android SDK 35** が必要です。ライセンスは **Apache License 2.0** ([`LICENSE`](../../LICENSE))、同梱フォント（`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`）は **SIL OFL 1.1** です。

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
