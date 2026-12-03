# FretPulse — Política de Privacidade

**Última atualização:** 2026-12-03 · **ID do pacote:** `io.appfactory.fretpulse`

> **Idiomas:** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | **Português (Brasil)** | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | [한국어](PRIVACY_POLICY.ko.md) | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. Processamento de Áudio e DSP 100% no Dispositivo
A detecção de afinação (YIN/MPM), síntese de metrônomo, time-stretching e transposição WSOLA, extração FFT de acordes/tom/BPM e separação HPSS rodam **100% no seu dispositivo**. O áudio do microfone e suas faixas nunca saem do aparelho.

## 2. Zero Anúncios e Zero Rastreadores
O FretPulse não contém **SDKs de publicidade**, **analítica comportamental** ou **bibliotecas de rastreamento de terceiros**.

## 3. Modo Offline de Código Aberto (Variante `foss`)
A versão de código aberto `foss` (distribuída no F-Droid, IzzyOnDroid e GitHub Releases) declara **zero permissão `INTERNET`**. Presets de estudo, afinações personalizadas, sequências de prática e backups JSON permanecem exclusivamente no armazenamento local.

## 4. Backup Opcional na Nuvem (Variante `play`)
O login é estritamente opcional. Se você optar por entrar com o Google na versão do Google Play, apenas os metadados de seus presets, afinações personalizadas e estatísticas serão sincronizados no seu espaço isolado (`tenants/fret-pulse/users/{uid}/...`). Seus arquivos de áudio continuam locais no dispositivo. Você pode sair a qualquer momento em **Configurações da bancada**.

## 5. Controle Local e Portabilidade de Dados
Você tem controle total sobre seus dados o tempo todo:
- Exporte e restaure presets, afinações personalizadas e estatísticas em JSON diretamente em **Configurações da bancada**.
- Exporte cifras ChordPro (`.cho`), folhas PDF imprimíveis e clipes WAV A-B localmente.
- Exclua faixas ou afinações personalizadas com um toque quando quiser.
