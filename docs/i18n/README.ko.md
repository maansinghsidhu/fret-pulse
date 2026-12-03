# FretPulse (프렛펄스)

**광고 없고 추적기 없는 오픈소스 오프라인 연습 도구: 음악 속도 조절기, A-B 연습 루퍼, 서브센트 YIN/MPM 크로매틱 스트로브 튜너, 햅틱 탭 템포 메트로놈 및 기기 내 코드·스템 포커스 랩.**

> **언어:** [English](../../README.md) | [Español](README.es.md) | [Português (Brasil)](README.pt-BR.md) | [Français](README.fr.md) | [Deutsch](README.de.md) | [Italiano](README.it.md) | [日本語](README.ja.md) | **한국어** | [简体中文](README.zh-CN.md) | [हिन्दी](README.hi.md) | [Bahasa Indonesia](README.id.md) | [Türkçe](README.tr.md) | [العربية](README.ar.md)

[![Google Play](https://img.shields.io/badge/Google%20Play-FretPulse-047857?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=io.appfactory.fretpulse)
[![F-Droid](https://img.shields.io/badge/F--Droid-FOSS%20Build-1976D2?logo=fdroid&logoColor=white)](https://f-droid.org/packages/io.appfactory.fretpulse/)
[![IzzyOnDroid](https://img.shields.io/badge/IzzyOnDroid-FOSS%20APK-B45309?logo=android&logoColor=white)](https://apt.izzysoft.de/fdroid/index/apk/io.appfactory.fretpulse)
[![GitHub Releases](https://img.shields.io/badge/GitHub%20Releases-Signed%20FOSS%20APK-181715?logo=github&logoColor=white)](../../../../releases)
[![License](https://img.shields.io/badge/License-Apache%202.0-D97706.svg)](../../LICENSE)

패키지 ID: `io.appfactory.fretpulse` · 버전: `1.0.0` (`10000`) · 최소 SDK: `26` (Android 8.0) · 타겟 SDK: `35` (Android 15) · 스택: Kotlin, Jetpack Compose, Material 3, Room, DataStore, Glance, MediaSession, 온디바이스 DSP

---

## 루시어 벤치 디자인 및 네이티브 Android 기능

FretPulse는 보면대와 페달보드 환경에서 선명하게 보이도록 설계된 **촉각적 악기(Luthier Bench)** 로, 로그인 장벽 없이 즉시 사용할 수 있습니다.

| 항목 | FretPulse 구현 |
| :--- | :--- |
| **라이트 (페이퍼 아이보리)** | 따뜻한 아이보리 배경(`#F7F4EC`), 차콜 잉크(`#181715`), 앰버(`#B45309`) 및 조율 완료 에메랄드(`#047857`) |
| **다크 (매트 베이클라이트)** | 매트 베이클라이트 배경(`#131417`), 아이보리 잉크(`#F2EFE7`), 발광 앰버 바늘(`#F59E0B`) 및 에메랄드 잠금(`#34D399`) |
| **다이나믹 컬러** | 고유의 팔레트를 유지하기 위해 Material You는 기본 비활성화(`dynamicColor = false`), 설정에서 전환 가능 |
| **오실로스코프 & 햅틱** | `TunerOscilloscopeCanvas`는 `\|cents\| <= 3.0`에서 에메랄드로 고정되며 햅틱 펄스를 울립니다; `WaveformLooperCanvas`는 A-B 마커 촉각 피드백 제공 |
| **MediaSession 제어** | `PracticePlaybackService`가 잠금 화면 및 알림에 **A로 이동**, **재생/일시정지**, **-5% 속도** 버튼 제공 |
| **오디오 공유 대상** | `audio/*`용 `ACTION_SEND` 및 `ACTION_VIEW`로 외부 오디오 파일을 바로 A-B 루퍼로 열기 |
| **Glance 홈 위젯** | `FretPulseWidget`에서 연습 연속 일수, 총 연습 시간, 최근 조율 음 및 원탭 실행 지원 |
| **앱 바로가기** | `shortcuts.xml`로 **크로매틱 튜너**, **탭 메트로놈**, **A-B 루퍼** 즉시 실행 |

---

## 무료 vs. Pro (100% 기기 내 DSP)

| 기능 | 무료 | Pro (온디바이스 DSP) |
| :--- | :---: | :---: |
| 서브센트 YIN/MPM 크로매틱 & 스트로브 튜너 (기타, 베이스, 우쿨렐레, 바이올린 + Drop-D, DADGAD, Open-G & 커스텀) | 지원 | 지원 |
| 무오차 햅틱 탭 템포 메트로놈 (`2/4`–`12/8`, 변박자 `5/4`·`7/8`, 세분화, 음소거 가능 강세 바) | 지원 | 지원 |
| 무제한 오프라인 A-B 루퍼 & WSOLA 타임 스트레처 (`0.35x`–`1.5x`, `+/-12` 반음 이조) | 지원 | 지원 |
| A-B 루프 마커 포함 인터랙티브 파형 & Room 곡 프리셋 저장 | 지원 | 지원 |
| FFT 크로마그램 / 비터비 코드·키·BPM 추출기 + 기타/우쿨렐레/피아노 운지 & 스마트 카포 추천 | — | 지원 |
| 하모닉/퍼커시브(HPSS) & Mid-Side/대역통과 포커스 분리기 (보컬 / 리드 / 베이스 분리) | — | 지원 |
| 점진적 스피드 램프 트레이너 (N회 반복마다 `65% -> 100%`로 `+5%`씩 자동 가속) | — | 지원 |
| 오프라인 내보내기: ChordPro (`.cho`), 인쇄용 A4 PDF 연습 시트, 감속/이조된 A-B WAV 클립 | — | 지원 |

---

## 개인정보 보호 및 이중 플레이버 아키텍처 (`foss` vs `play`)

| 보장 항목 | `foss` 플레이버 (`app/src/foss/`) | `play` 플레이버 (`app/src/play/`) |
| :--- | :--- | :--- |
| **네트워크 권한** | **`INTERNET` 권한 제로** — 완전 오프라인 동작 | 선택적 로그인 및 백업 동기화를 위해서만 `INTERNET` 및 `ACCESS_NETWORK_STATE` 선언 |
| **DSP 및 저장소** | **100% 오프라인** (Room, DataStore, AudioRecord/AudioTrack, MediaCodec) | **100% 오프라인** (동일한 DSP 엔진 및 로컬 저장) |
| **SDK 및 광고** | **GMS 제로, Firebase 제로, 광고 제로, 추적기 제로** | **광고 제로**; Google OAuth + Firebase Auth/Firestore는 `app/src/play/`에 격리 |

---

## 소스 빌드 및 라이선스

**JDK 17** 및 **Android SDK 35**가 필요합니다. **Apache License 2.0** ([`LICENSE`](../../LICENSE)) 적용, 번들 폰트(`Space Grotesk`, `Atkinson Hyperlegible`, `JetBrains Mono`)는 **SIL OFL 1.1**입니다.

```bash
./gradlew assembleFossDebug
./gradlew testFossDebugUnitTest
./gradlew assembleFossRelease
```
