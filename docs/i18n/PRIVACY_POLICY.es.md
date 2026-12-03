# FretPulse — Política de Privacidad

**Última actualización:** 2026-12-03 · **ID de paquete:** `io.appfactory.fretpulse`

> **Idiomas:** [English](../../PRIVACY_POLICY.md) | **Español** | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | [한국어](PRIVACY_POLICY.ko.md) | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. Procesamiento de Audio y DSP 100 % en el Dispositivo
La detección de tono del afinador (YIN/MPM), la síntesis del metrónomo, el estiramiento temporal y transposición WSOLA, el extractor FFT de acordes/tono/BPM y la separación HPSS se ejecutan **100 % en tu dispositivo**. El audio del micrófono y tus pistas nunca salen del teléfono.

## 2. Cero Anuncios y Cero Rastreadores
FretPulse no contiene **ningún SDK publicitario**, **ninguna analítica de comportamiento** ni **ninguna biblioteca de rastreo de terceros**.

## 3. Modo Sin Conexión de Código Abierto (Variante `foss`)
La compilación de código abierto `foss` (distribuida en F-Droid, IzzyOnDroid y GitHub Releases) declara **cero permiso `INTERNET`**. Los preajustes de canciones, afinaciones personalizadas, rachas de práctica y copias JSON permanecen exclusivamente en el almacenamiento local.

## 4. Copia en la Nube Opcional (Variante `play`)
El inicio de sesión es estrictamente opcional. Si eliges iniciar sesión con Google en la versión de Google Play, solo se sincronizan tus metadatos de preajustes, afinaciones personalizadas y estadísticas con tu espacio aislado (`tenants/fret-pulse/users/{uid}/...`). Tus archivos de audio permanecen locales en tu dispositivo. Puedes cerrar sesión en cualquier momento desde **Ajustes del banco**.

## 5. Control Local y Portabilidad de Datos
Tienes control total sobre tus datos en todo momento:
- Exporta y restaura tus preajustes, afinaciones personalizadas y estadísticas en JSON directamente desde **Ajustes del banco**.
- Exporta gráficos ChordPro (`.cho`), hojas de práctica PDF imprimibles y clips WAV A-B localmente.
- Elimina pistas o afinaciones personalizadas en cualquier momento con un toque.
