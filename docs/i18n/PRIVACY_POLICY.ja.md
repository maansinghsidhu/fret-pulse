# FretPulse — プライバシーポリシー

**最終更新日:** 2026-12-03 · **パッケージ ID:** `io.appfactory.fretpulse`

> **言語:** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | **日本語** | [한국어](PRIVACY_POLICY.ko.md) | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. 100% 端末内オーディオ & DSP 処理
チューナーのピッチ検出（YIN/MPM）、メトロノーム合成、WSOLA タイムストレッチと移調、FFT クロマグラムによるコード/キー/BPM 抽出、HPSS ステム分離はすべて **100% 端末内で実行** されます。マイク入力や取り込んだ練習トラックが端末外へ送信されることはありません。

## 2. 広告ゼロ・トラッカーゼロ
FretPulse には **広告 SDK**、**行動解析**、**サードパーティ製トラッキングライブラリ** は一切含まれていません。

## 3. オープンソース・オフラインモード（`foss` 版）
F-Droid、IzzyOnDroid、GitHub Releases で配布されるオープンソース `foss` ビルドは **`INTERNET` 権限を一切要求しません**。曲プリセット、カスタムチューニング、練習連続記録、JSON バックアップは端末内のローカルストレージのみに保存されます。

## 4. 任意のクラウドバックアップ（`play` 版）
アカウントログインは完全に任意です。Google Play 版で Google ログインを選択した場合、曲プリセット・カスタムチューニング・練習統計のメタデータのみが分離されたクラウド領域（`tenants/fret-pulse/users/{uid}/...`）へ同期されます。音声ファイル自体は端末内に留まります。**ベンチ設定** からいつでもログアウトできます。

## 5. ローカルストレージ管理とデータポータビリティ
いつでもご自身のデータを完全に管理できます：
- **ベンチ設定** から曲プリセット、カスタムチューニング、練習統計を JSON 形式で直接エクスポート／復元できます。
- ChordPro (`.cho`)、印刷用 PDF 練習シート、A-B WAV ループクリップをローカルに出力できます。
- 登録したトラックやカスタムチューニングはワンタップでいつでも削除できます。
