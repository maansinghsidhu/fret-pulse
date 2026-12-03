# FretPulse — Politique de Confidentialité

**Dernière mise à jour :** 2026-12-03 · **ID du paquet :** `io.appfactory.fretpulse`

> **Langues :** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | **Français** | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | [한국어](PRIVACY_POLICY.ko.md) | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. Traitement Audio & DSP 100 % sur l'Appareil
La détection de hauteur (YIN/MPM), la synthèse du métronome, l'étirement temporel WSOLA, l'extraction FFT d'accords/tonalité/BPM et la séparation HPSS s'exécutent **100 % sur votre appareil**. Le signal du microphone et vos pistes importées ne quittent jamais votre téléphone.

## 2. Zéro Publicité et Zéro Traceur
FretPulse ne contient **aucun SDK publicitaire**, **aucune analyse comportementale** et **aucune bibliothèque de suivi tierce**.

## 3. Mode Hors Ligne Open Source (Variante `foss`)
La version open source `foss` (distribuée sur F-Droid, IzzyOnDroid et GitHub Releases) ne déclare **aucune permission `INTERNET`**. Vos préréglages, accordages personnalisés, séries de pratique et sauvegardes JSON restent exclusivement en stockage local.

## 4. Sauvegarde Cloud Optionnelle (Variante `play`)
La connexion à un compte est strictement facultative. Si vous choisissez de vous connecter avec Google dans la version Google Play, seules les métadonnées de vos préréglages, accordages personnalisés et statistiques sont synchronisées dans votre espace isolé (`tenants/fret-pulse/users/{uid}/...`). Vos fichiers audio restent locaux. Vous pouvez vous déconnecter à tout moment depuis **Paramètres de l'établi**.

## 5. Contrôle du Stockage Local et Portabilité
Vous gardez le contrôle total sur vos données à tout moment :
- Exportez et restaurez vos préréglages, accordages et statistiques au format JSON depuis **Paramètres de l'établi**.
- Exportez localement vos grilles ChordPro (`.cho`), fiches PDF imprimables et boucles WAV A-B.
- Supprimez vos pistes ou accordages personnalisés en un geste à tout moment.
