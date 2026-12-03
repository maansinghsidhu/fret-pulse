# FretPulse — 개인정보 처리방침

**최종 업데이트:** 2026-12-03 · **패키지 ID:** `io.appfactory.fretpulse`

> **언어:** [English](../../PRIVACY_POLICY.md) | [Español](PRIVACY_POLICY.es.md) | [Português (Brasil)](PRIVACY_POLICY.pt-BR.md) | [Français](PRIVACY_POLICY.fr.md) | [Deutsch](PRIVACY_POLICY.de.md) | [Italiano](PRIVACY_POLICY.it.md) | [日本語](PRIVACY_POLICY.ja.md) | **한국어** | [简体中文](PRIVACY_POLICY.zh-CN.md) | [हिन्दी](PRIVACY_POLICY.hi.md) | [Bahasa Indonesia](PRIVACY_POLICY.id.md) | [Türkçe](PRIVACY_POLICY.tr.md) | [العربية](PRIVACY_POLICY.ar.md)

## 1. 100% 기기 내 오디오 및 DSP 처리
튜너 음정 감지(YIN/MPM), 메트로놈 합성, WSOLA 타임 스트레치 및 이조, FFT 크로마그램 코드/키/BPM 추출, HPSS 스템 분리는 **100% 기기 내에서 실행**됩니다. 마이크 입력과 가져온 연습 트랙은 절대 외부로 전송되지 않습니다.

## 2. 광고 및 추적기 제로
FretPulse에는 **광고 SDK**, **행동 분석 도구**, **제3자 추적 라이브러리**가 전혀 포함되어 있지 않습니다.

## 3. 오픈소스 오프라인 모드 (`foss` 빌드)
F-Droid, IzzyOnDroid 및 GitHub Releases를 통해 배포되는 오픈소스 `foss` 빌드는 **`INTERNET` 권한을 전혀 선언하지 않습니다**. 저장된 곡 프리셋, 사용자 지정 튜닝, 연습 연속 기록 및 JSON 백업은 기기 내부 저장소에만 보관됩니다.

## 4. 선택적 클라우드 백업 (`play` 빌드)
계정 로그인은 전적으로 선택 사항입니다. Google Play 빌드에서 Google 로그인을 선택하면 곡 프리셋, 사용자 지정 튜닝 및 연습 통계 메타데이터만 격리된 클라우드 공간(`tenants/fret-pulse/users/{uid}/...`)에 동기화됩니다. 오디오 파일은 기기에 그대로 남습니다. **벤치 설정**에서 언제든지 로그아웃할 수 있습니다.

## 5. 로컬 저장소 제어 및 데이터 이동성
언제든 데이터를 직접 관리할 수 있습니다:
- **벤치 설정**에서 곡 프리셋, 사용자 지정 튜닝 및 연습 통계를 JSON으로 내보내고 복원할 수 있습니다.
- ChordPro(`.cho`), 인쇄용 PDF 연습 시트 및 A-B WAV 루프 클립을 로컬로 내보낼 수 있습니다.
- 탭 한 번으로 개별 트랙이나 사용자 지정 튜닝을 언제든 삭제할 수 있습니다.
