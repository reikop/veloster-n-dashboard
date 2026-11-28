# 보안과 검증

[English](SECURITY.md) | **한국어**

"이 앱이 안전하다"를 문서 한 장으로 증명할 수는 없습니다. 대신 이 저장소는 누구나 직접 확인할 수 있는 근거를 공개합니다.

1. **출처**: 릴리스 파일은 사람이 올린 것이 아니라 GitHub Actions가 공개된 소스에서 빌드했습니다. 서명된 증명서가 함께 남습니다.
2. **재현**: 차에 들어가는 APK 두 개는 누구나 같은 소스로 다시 빌드해 **바이트까지 같은 파일**을 얻을 수 있습니다. 공개 소스 말고 다른 것이 들어 있지 않다는 뜻입니다.
3. **하는 일**: 앱이 받는 권한, 통신 대상, 루트 사용처를 아래에 모두 적었습니다. 이 목록이 바뀌면 자동 시험이 실패합니다.

## 1. 릴리스 파일의 출처 확인

릴리스 파일(`vn-installer-*.zip`, `vn-installer-android.apk`, `vn-usb-update.zip`)과 그 안의 차량용 APK는 태그를 푸시하면 [`release.yml`](.github/workflows/release.yml)이 GitHub 서버에서 빌드합니다. **v1.16.0부터** 각 파일에 [GitHub 빌드 출처 증명](https://docs.github.com/actions/security-for-github-actions/using-artifact-attestations)(Sigstore 서명, SLSA provenance)이 붙습니다. 어느 커밋에서 어느 워크플로가 만들었는지 확인하는 방법은 다음과 같습니다.

```sh
gh attestation verify vn-installer-windows.zip -R reikop/veloster-n-dashboard
```

`Verification succeeded`가 나오고 표시된 커밋·워크플로가 이 저장소의 것이면, 그 파일은 공개된 소스에서 GitHub가 빌드한 그대로입니다. [GitHub CLI](https://cli.github.com/)가 필요합니다. 설치기 ZIP 안의 `N-Dashboard-API17.apk`, `My-Apps-API17.apk`도 같은 명령으로 확인할 수 있습니다. 해시만 맞춰 보려면 릴리스의 `SHA256SUMS.txt`를 사용하세요.

v1.15.0 이전 릴리스에는 이 증명서가 없습니다. 그 릴리스들도 같은 워크플로로 빌드했지만, 지금 소급해서 증명할 수는 없습니다.

## 2. 직접 다시 빌드해서 비교하기 (차량용 APK)

차량용 APK는 고정된 도구(다운로드마다 SHA-256 확인, [`scripts/ci_tools.sh`](scripts/ci_tools.sh))로 빌드합니다. 서명은 **공개된** AOSP 플랫폼 시험 키로 합니다. 그래서 비밀 키 없이도 누구나 같은 파일을 만들 수 있습니다.

```sh
git clone https://github.com/reikop/veloster-n-dashboard && cd veloster-n-dashboard
git checkout v1.16.0                       # 확인할 릴리스 태그
python3 scripts/reproduce.py --aapt2 "$ANDROID_HOME/build-tools/34.0.0/aapt2" --release v1.16.0
```

`IDENTICAL`이 두 번 나오면 릴리스 설치기에 든 APK와 방금 빌드한 APK가 바이트까지 같습니다. 필요한 것은 JDK 17, Python 3, openssl, Android SDK build-tools 34.0.0입니다. 시간대와 빌드 시각이 달라도 결과가 같습니다(KST·UTC에서 확인).

- 릴리스 때마다 워크플로가 **다른 운영체제(Linux)에서** 한 번 더 빌드해 비교하고, 결과를 릴리스 설명에 적습니다.
- PR과 푸시마다 CI가 다른 시간대에서 두 번 빌드해 같은지 확인합니다.
- **v1.15.0 이전 릴리스는 재현되지 않습니다.** 빌드 시각이 APK에 들어갔기 때문입니다. 압축을 풀어 비교하면 내용(코드·리소스·서명)은 같지만 파일 해시는 다릅니다.
- 설치기 ZIP과 폰 설치 앱은 재현 대상이 아닙니다. 맥 앱 코드서명과 설치 앱 전용 비밀 키가 들어가기 때문입니다. 이 파일들은 1번의 출처 증명으로 확인하세요.

## 3. 앱이 하는 일

### 통신

| 앱 | 인터넷 권한 | 통신 |
|---|---|---|
| N 계기판 | **없음** | 없음. 차량 데이터는 헤드유닛 안의 순정 `hscand` 로컬 소켓으로만 받습니다. |
| 내 앱 | **없음** (1.16.0부터, 그 전에는 쓰지 않는 권한이 남아 있었음) | 없음. 진단 화면은 헤드유닛 자신의 네트워크 주소만 표시합니다. |
| 폰 설치 앱 | 있음 | `github.com`, `raw.githubusercontent.com`만 사용합니다. 새 버전 확인과 자기 자신의 업데이트 APK를 받는 데 씁니다. 받은 APK는 Android가 같은 서명 키인지 확인한 뒤에만 설치합니다. |
| PC 설치기 | — | GitHub 릴리스: 새 설치기 ZIP을 `SHA256SUMS.txt`로 확인한 뒤 엽니다. `dl.google.com`: 컴퓨터에 adb가 없을 때 Google 공식 platform-tools(Windows는 USB 드라이버 포함)를 HTTPS로 받습니다. 항상 최신판이라 해시를 고정하지 않습니다. |

차량 앱에는 광고, 분석, 계정, 원격 서버가 없습니다. 기록·설정·진단 로그는 헤드유닛, 또는 사용자가 꽂은 USB에만 저장됩니다. 설치기 진단 기록은 기기 번호를 가립니다.

### 권한

N 계기판 (`com.veloster.dashboard`)

| 권한 | 용도 |
|---|---|
| `ACCESS_FINE_LOCATION` | 택시 미터기 지역 요금, 서킷 랩 타이머, 주야간 판정 |
| `SYSTEM_ALERT_WINDOW` | 다른 앱 위에 뜨는 플로팅 창 |
| `RECEIVE_BOOT_COMPLETED` | 사용자가 켠 경우에만 부팅 뒤 플로팅 창 복원 |
| `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE` | 설정 백업·복원, 기록, 글꼴 준비 파일 |
| `REBOOT` | 글꼴을 바꾼 뒤 사용자가 누르는 재시작 |

내 앱 (`com.veloster.carplayhub`)

| 권한 | 용도 |
|---|---|
| `INSTALL_PACKAGES` | [USB 업데이트](docs/USB_UPDATE.md): 업데이트 키 서명과 각 APK의 해시·서명자·패키지·버전이 모두 맞을 때, 사용자가 [설치]를 누른 뒤에만 계기판과 내 앱 두 개만 설치 |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | 블루투스 페어링 화면 |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE` | Android 도구의 Wi-Fi 상태 표시와 명시적 실행 시험(실행 전 설정 백업) |
| `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE` | 사용자가 켠 경우의 가장자리 바로가기 버튼 |
| `RECEIVE_BOOT_COMPLETED` | 사용자가 켠 경우에만 부팅 뒤 바로가기 복원 |
| `WRITE_EXTERNAL_STORAGE` | USB 업데이트·진단 파일 |
| `REBOOT` | 재시작 확인 화면 |

네온 드라이브 단독 앱 소스 (`com.veloster.neondrive`, 릴리스에는 없음, 계기판 화면으로 합쳐짐): `ACCESS_FINE_LOCATION`(주야간).

폰 설치 앱 (`com.veloster.installer`): `INTERNET`(위 통신 표), `REQUEST_INSTALL_PACKAGES`(자기 자신의 업데이트 설치 화면 열기).

[`tests/test_security_policy.py`](tests/test_security_policy.py)는 푸시마다 다음을 확인합니다. 하나라도 어긋나면 CI가 실패합니다.
- 각 앱의 권한이 위 표와 정확히 같다.
- 차량 앱 소스에 네트워크 접속·다운로드·WebView·동적 코드 로딩·네이티브 라이브러리 로딩이 없다.
- 외부 프로세스를 실행하는 곳이 글꼴 변경 한 곳뿐이다.
- 폰 설치 앱의 접속 주소가 GitHub뿐이다.

### 플랫폼 키와 루트

- **서명**: 두 차량 앱은 공개된 AOSP 플랫폼 시험 키로 서명되어 있습니다. 헤드유닛이 그 서명만 받기 때문입니다. 그래서 `REBOOT`, `INSTALL_PACKAGES` 같은 시스템 권한이 주어집니다. 이 키는 누구나 구할 수 있으므로 **서명만으로는 이 저장소의 파일인지 알 수 없습니다.** 이 저장소의 릴리스에서만 받고, 위 1·2번 방법으로 확인하세요. 설치기는 `bundle.txt`의 SHA-256과 다른 APK를 설치하지 않습니다.
- **루트**: 설정 → [글꼴](docs/FONTS.md)만 순정 `/system/bin/amossu`(setuid root)로 루트 명령을 실행합니다. 사용자가 글꼴을 골라 [적용]을 누를 때만 실행되고, 앱에 든 글꼴은 SHA-256을 확인한 뒤 복사합니다. 그 밖의 코드는 루트를 쓰지 않습니다.
- **차량 데이터**: 헤드유닛이 이미 받고 있는 순정 경로에서 읽기만 합니다. ECU 진단 요청을 보내거나 차량 설정을 바꾸지 않습니다.

## 4. 자동 검사

- [CI](.github/workflows/ci.yml): 호스트 시험 전체, 보안 정책 시험, 재현 빌드 확인, Windows 설치기 시험
- [CodeQL](.github/workflows/codeql.yml): GitHub 정적 보안 분석(Java). 결과는 저장소 Security 탭에 표시됩니다.
- 바이러스 검사: 저장소에 `VT_API_KEY` 비밀값이 등록되어 있으면 릴리스마다 파일을 [VirusTotal](https://www.virustotal.com/)에 올리고 결과 링크를 릴리스 설명에 붙입니다. 플랫폼 키 서명 앱과 PowerShell 설치기는 일부 백신이 이유 없이 경고할 수 있습니다. 탐지 이름과 엔진 수를 함께 보세요.

## 5. 이 문서가 보장하지 않는 것

- **운영체제 경고**: Windows SmartScreen과 macOS Gatekeeper가 경고할 수 있습니다. PC 설치기는 유료 코드서명 인증서(Apple 공증, Windows 코드서명)로 서명하지 않았기 때문입니다. 경고가 뜬다고 파일이 바뀐 것은 아닙니다. 위 방법으로 확인하세요.
- **차량 호환성·동작**: 대상 헤드유닛(`jsn_kr`, API 17) 밖의 호환성이나 실차 동작은 이 문서의 범위가 아닙니다. [확인 범위](docs/STATUS.md)와 [제한 사항](docs/LIMITATIONS.md)을 보세요.
- **사용자 자신의 수정**: 소스를 고쳐 직접 빌드한 파일은 해시가 달라지고, 이 검증이 적용되지 않습니다.

## 취약점 신고

보안 문제는 공개 이슈보다 저장소 **Security → Report a vulnerability**(비공개 신고)로 알려 주세요. 그 기능이 보이지 않으면 재현 방법은 빼고 이슈로 연락만 남겨 주세요.
