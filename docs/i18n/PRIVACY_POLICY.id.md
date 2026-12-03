# FretPulse — Kebijakan Privasi

**Terakhir Diperbarui:** 2026-12-03 · **ID Paket:** `io.appfactory.fretpulse`

> **Bahasa:** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | [한국어](PRIVACY_POLICY.ko.md) | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | **Bahasa Indonesia** | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. Pemrosesan Audio & DSP 100% di Perangkat
Deteksi nada tuner (YIN/MPM), sintesis metronom, time-stretching dan transposisi WSOLA, ekstraksi akor/kunci/BPM kromagram FFT, serta pemisahan stem HPSS berjalan **100% di perangkat Anda**. Audio mikrofon dan trek latihan yang diimpor tidak pernah meninggalkan ponsel Anda.

## 2. Tanpa Iklan & Tanpa Pelacak
FretPulse tidak mengandung **SDK periklanan**, **analitik perilaku**, atau **pustaka pelacakan pihak ketiga**.

## 3. Mode Offline Open-Source (Varian `foss`)
Build open-source `foss` (didistribusikan di F-Droid, IzzyOnDroid, dan GitHub Releases) mendeklarasikan **nol izin `INTERNET`**. Preset lagu tersimpan, setelan kustom, streak latihan, dan cadangan JSON tetap tersimpan secara eksklusif di penyimpanan lokal perangkat.

## 4. Cadangan Cloud Opsional (Varian `play`)
Masuk akun sepenuhnya bersifat opsional. Jika Anda memilih masuk dengan Google di build Google Play, hanya metadata preset lagu, setelan kustom, dan statistik latihan Anda yang disinkronkan ke ruang kerja cloud terisolasi (`tenants/fret-pulse/users/{uid}/...`). File audio Anda tetap berada secara lokal di perangkat. Anda dapat keluar kapan saja dari **Pengaturan Meja**.

## 5. Kontrol Penyimpanan Lokal & Portabilitas Data
Anda memegang kendali penuh atas data Anda setiap saat:
- Ekspor dan pulihkan preset lagu, setelan kustom, dan statistik latihan sebagai JSON langsung dari **Pengaturan Meja**.
- Ekspor bagan ChordPro (`.cho`), lembar latihan PDF siap cetak, dan klip loop WAV A-B secara lokal.
- Hapus trek atau setelan kustom satu per satu kapan saja dengan satu ketukan.
