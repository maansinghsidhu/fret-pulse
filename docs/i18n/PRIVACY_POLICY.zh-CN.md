# FretPulse — 隐私政策

**最后更新：** 2026-12-03 · **包名：** `io.appfactory.fretpulse`

> **语言：** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | [한국어](PRIVACY_POLICY.ko.md) | **简体中文** | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. 100% 设备端音频与 DSP 处理
调音器音高检测（YIN/MPM）、节拍器音频合成、WSOLA 变速与移调、FFT 色度图和弦/调性/BPM 提取以及 HPSS 分轨分离均 **100% 在您的设备上运行**。麦克风音频与导入的练琴音轨绝不会离开您的手机。

## 2. 零广告、零追踪
FretPulse 不包含 **任何广告 SDK**、**任何行为分析** 或 **任何第三方追踪库**。

## 3. 开源离线模式（`foss` 构建版本）
在 F-Droid、IzzyOnDroid 和 GitHub Releases 发布的开源 `foss` 构建版 **完全不声明 `INTERNET` 网络权限**。保存的曲目预设、自定义调弦、练习连击统计与 JSON 备份仅保存在设备本地存储中。

## 4. 可选云端备份（`play` 构建版本）
账户登录完全可选。如果您在 Google Play 版本中选择使用 Google 登录，系统仅会将您的曲目预设、自定义调弦和练习统计元数据同步至租户隔离的云端工作区（`tenants/fret-pulse/users/{uid}/...`）。您的音频文件始终保留在设备本地。您可以随时在 **工作台设置** 中退出登录。

## 5. 本地存储控制与数据可移植性
您始终对自己的数据拥有完全控制权：
- 直接在 **工作台设置** 中以 JSON 格式导出并恢复曲目预设、自定义调弦与练习统计。
- 在本地导出 ChordPro（`.cho`）、可打印 PDF 练习单以及 A-B WAV 循环片段。
- 随时轻点即可删除单个曲目或自定义调弦。
