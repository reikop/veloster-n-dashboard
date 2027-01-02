# Documentation / 문서 안내

[한국어 홈](../README.md) · [English home](../README_en.md)

Start with compatibility, connect ADB, install, then verify a visible shortcut. 개발·실험 내용은 아래 별도 항목에서 찾을 수 있습니다. 기존 문서 주소는 유지합니다.

## Install and use / 설치·사용

| Step | English | 한국어 |
| --- | --- | --- |
| 01 · Supported target and verified behavior | [Status](STATUS.md) | [확인 범위](STATUS.md#한국어) |
| 02 · ADB, engineering mode and USB | [Connection](ADB_EN.md) | [연결](ADB.md) |
| 03 · Install, update, uninstall and recover | [Installation](INSTALL_EN.md) | [설치·복귀](INSTALL.md) |
| 04 · Open apps and configure shortcuts | [My Apps](MY_APPS.md), [Quick entry](QUICK_ENTRY.md) | [내 앱](MY_APPS_ko.md), [바로가기](QUICK_ENTRY_ko.md) |
| 05 · Choose a display language | [Languages](LANGUAGES.md) | [언어](LANGUAGES.md#한국어) |
| Optional · Exact-build OEM menu entry | [Menu entry](MENU_ENTRY.md) | [OEM 메뉴](MENU_ENTRY_ko.md) |

[Detailed limitations / 상세 한계](LIMITATIONS.md) · [Security & verification / 보안·검증](../SECURITY.md) · [Release history / 배포 기록](RELEASE.md) · [Signing and dependencies / 서명·의존성](../NOTICE.md)

## Development and research

| Document | Purpose / 용도 |
| --- | --- |
| [Build and test](BUILD.md) | Build unsigned release apps and run host tests / 공개 앱 빌드·테스트 |
| [Research walkthrough](RESEARCH.md) · [한국어](RESEARCH_ko.md) | Firmware research and the standalone-app approach / 분석 과정 |
| [Performance dashboard](PERFORMANCE.md) | Unreleased optional page and actual-code previews / 새 선택형 화면·미리보기 |
| [Private error records](DIAGNOSTICS.md) | Bounded app diagnostics and read-only retrieval / 오류 기록·읽기 |
| [Additional telemetry](TELEMETRY.md) | Added display fields and offline reception tests / 추가 표시·수신 시험 준비 |
| [Micom update](MICOM_UPDATE.md) | Micom-only USB/SD format, staging and recovery reboot / 마이컴 전용 매체·업데이트 |
| [Installer](../installer/README.md) | Owner installers for Windows, macOS and Linux / 차주용 설치기 |
| [Installation audit, 2026-10-26](INSTALL_AUDIT.md) | Historical v9 entry-point findings / 당시 진입점 개선 기록 |
| [Release metadata](../release.json) · [Validation history](../VALIDATION.json) | Artifact identities and recorded check scope / 산출물·검사 이력 |

Current verification is maintained in [STATUS.md](STATUS.md). Dated release/audit records describe their original versions and are not evidence that newer work passed vehicle checks.

현재 확인 범위는 [STATUS.md](STATUS.md#한국어)를 기준으로 합니다. 날짜가 붙은 배포·감사 기록은 당시 버전의 이력입니다. 준비·호스트 검사·실차 설치·재부팅 검증을 구분합니다.

