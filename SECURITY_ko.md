# 보안과 검증

[English](SECURITY.md) | **한국어**

이 저장소는 누구나 직접 확인할 수 있는 근거를 공개합니다. 릴리스 파일이 공개 소스에서 빌드됐다는 증명, 차량용 APK를 다시 빌드해 바이트까지 같게 만드는 방법, 앱이 쓰는 권한과 통신 대상이 그것입니다.

## 1. 출처 확인
v1.16.0부터 모든 릴리스 파일에 GitHub 빌드 출처 증명이 붙습니다.

```sh
gh attestation verify vn-installer-windows.zip -R reikop/veloster-n-dashboard
```

`Verification succeeded`가 나오면 이 저장소의 공개 소스에서 GitHub Actions가 빌드한 파일입니다. 해시만 보려면 릴리스의 `SHA256SUMS.txt`를 쓰세요.

## 2. 다시 빌드해서 비교 (차량용 APK)
```sh
git checkout v1.16.0
python3 scripts/reproduce.py --aapt2 "$ANDROID_HOME/build-tools/34.0.0/aapt2" --release v1.16.0
```

`IDENTICAL`이 나오면 릴리스 설치기에 든 APK와 바이트까지 같습니다. 필요한 것은 JDK 17, Python 3, openssl, build-tools 34.0.0입니다. 릴리스 때마다 Linux에서도 다시 빌드해 비교한 결과를 릴리스 설명에 적습니다. v1.15.0 이전 릴리스는 재현되지 않습니다.

## 3. 앱이 하는 일

| 앱 | 인터넷 권한 | 통신 |
|---|---|---|
| N 계기판 | 있음 (1.19.0부터) | Bluetooth PAN 웹 서비스, 로컬 이름 검색, 선택한 휴대폰을 통한 GitHub 앱 업데이트 |
| 내 앱 | 없음 (1.16.0부터) | 없음 |
| 폰 설치 앱 | 있음 | GitHub만 (새 버전 확인, 자기 업데이트) |
| PC 설치기 | — | GitHub 릴리스, adb가 없을 때 Google 공식 platform-tools |

N 계기판은 웹 서비스와 앱 업데이트에 `INTERNET` 권한을 사용합니다. 부팅·업데이트·실행 후 서비스가 자동으로 대기합니다. 웹 서버는 Bluetooth PAN의 사설 IPv4에만 바인딩하고, 해당 테더링 게이트웨이 주소에서 온 요청만 받습니다. mDNS는 PAN 인터페이스에서 veloster.local을 알립니다. 세션마다 새 난수를 쓰고 Host와 Origin을 검사합니다. 브라우저 통신은 HTTP와 WebSocket이며 별도 비밀번호나 TLS가 없습니다. 테더링 기기에서 접속한 사람은 웹앱에 접근할 수 있습니다. 신뢰하는 기기만 연결하세요.

**휴대폰 인터넷과 앱 업데이트**는 내비에서 페어링한 기기를 선택해야 시작합니다. 계기판은 해당 블루투스 주소를 앱 내부에 저장합니다. 자동 연결을 꺼도 주소는 유지되며 **기기 선택 해제**를 누르면 삭제됩니다. 인터넷 사용량 추정치는 연결 중 메모리에서만 집계합니다. 휴대폰과 주고받는 웹 계기판 데이터는 제외합니다. 시동 중 휴대폰 데이터로 `github.com`과 `release-assets.githubusercontent.com`에 접속해 HTTPS 응답과 정식 배포 파일의 서명된 버전 정보를 확인합니다. 서버는 접속 IP를 볼 수 있습니다. 차량 정보·휴대폰 주소·웹 세션은 보내지 않습니다. APK 다운로드와 설치는 내비에서 각각 직접 선택합니다. 업데이트에는 USB와 같은 별도 공개키로 검증한 서명, 파일 해시 및 앱 서명 확인이 필요합니다. 웹 요청으로 설치를 시작하거나 임의 주소를 지정할 수 없습니다. [동작과 한계](pan/README.md)

휴대폰과 태블릿의 서킷 화면에서는 코스 번호와 중심선 진행률, 진행 중인 랩과 최근 5랩의 구간별 시간, 세션 베스트랩과 구간별 최고 기록, 최고 속도와 이번 랩 및 직전 두 완료 랩의 코너별 최대 횡G를 테더링 기기와 공유합니다. 해당 코스에서 차량의 대략적인 위치를 알 수 있습니다. 원본 GPS 좌표와 코스 이탈 지점은 전송하지 않습니다.

브라우저에 차량 신호와 CUSTOM 피드백을 표시하고 정차 시 누적 km를 조회합니다. 정차 시 목적지 전송과 설정 백업을 요청할 수 있습니다. 복구는 내비에서 확인해야 합니다. 외부 파일을 올릴 수 없으며 차량 주행 설정을 쓰지 않습니다. 검색어는 브라우저에서 Photon으로 전송되며 음성 처리는 브라우저 제공자에 따라 달라집니다. 차계부·사진은 해당 브라우저에 남습니다. 주유 영수증을 읽을 때 내비에서 인식 도구와 한국어 모델을 휴대폰 브라우저로 제공합니다. 브라우저가 인식 도구를 캐시할 수 있습니다. 인식 작업의 외부 연결을 콘텐츠 보안 정책으로 차단하며 내비는 영수증이나 인식 결과를 전송받는 경로를 제공하지 않습니다. [서버와 저장 범위](webapp/README.md)

N 계기판 (`com.veloster.dashboard`)

| 권한 | 용도 |
|---|---|
| `INTERNET` | N Web과 앱 업데이트 |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | 페어링한 기기 조회와 선택한 PAN 연결·재시도 |
| `INSTALL_PACKAGES` | 정차 확인 후 내비에서 설치를 누른 경우 검증한 계기판·내 앱 업데이트 |
| `ACCESS_FINE_LOCATION` | 택시 지역 요금, 서킷 랩 타이머, 주야간 |
| `SYSTEM_ALERT_WINDOW` | 플로팅 창 |
| `RECEIVE_BOOT_COMPLETED` | 부팅 뒤 N Web 시작과 선택한 PAN·플로팅 창 복원 |
| `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE` | 설정 백업, 기록, 글꼴 |
| `REBOOT` | 글꼴 변경 뒤 재시작 |

내 앱 (`com.veloster.carplayhub`)

| 권한 | 용도 |
|---|---|
| `INSTALL_PACKAGES` | [USB 업데이트](docs/USB_UPDATE.md): 서명과 해시가 맞을 때 [설치]를 누른 뒤 두 앱만 설치 |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | 블루투스 페어링 |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE` | Android 도구의 Wi-Fi |
| `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE` | 바로가기 버튼 |
| `RECEIVE_BOOT_COMPLETED` | 켜 둔 경우 부팅 뒤 바로가기 복원 |
| `WRITE_EXTERNAL_STORAGE` | USB 업데이트, 진단 파일 |
| `REBOOT` | 재시작 |

폰 설치 앱 (`com.veloster.installer`): `INTERNET`, `REQUEST_INSTALL_PACKAGES`(자기 업데이트).

CI는 권한 목록과 웹 서버 코드의 위치, 금지된 네트워크·코드 로딩 API 사용을 검사합니다. [검사 범위](tests/test_security_policy.py)

**서명**: 차량 앱은 헤드유닛이 받는 공개 AOSP 플랫폼 시험 키로 서명합니다. 누구나 구할 수 있는 키라 서명만으로는 이 저장소의 파일인지 알 수 없습니다. 이 저장소의 릴리스에서 받고 위 방법으로 확인하세요.

**루트**: 설정 → 글꼴에서 [적용]을 누르거나 설정 → 내비에서 [내비 패치 설치]·[원래대로]를 확인하면 `FontManager.root`가 순정 `amossu`를 실행합니다. 내비 패치는 내비 데이터를 백업하고, 차에 있는 순정 내비로 만든 패치를 `pm install -r`로 설치합니다(`/system`은 바꾸지 않음). 되돌릴 때는 `pm uninstall`을 씁니다. 지원하는 JSN 펌웨어에서 PAN 자동 연결을 사용하면 `NetGuard`도 이 도구로 임시 통신 규칙과 경로를 관리합니다. PAN 단독 경로이면 DNS도 임시 설정할 수 있습니다. 차량 모뎀 경로는 유지합니다. 업데이트 HTTPS 통신은 해시를 확인한 ARMv7 모듈이 담당합니다. [구성 요소](third_party/vnnet/THIRD_PARTY_NOTICES.txt)

**내비 패치 서명**: 계기판에는 위 공개 플랫폼 시험 키가 들어 있습니다. 순정 내비가 같은 키로 서명되어 있어서, 차 안에서 만든 패치에 서명할 때 씁니다. 원래 공개된 키라 비밀이 아닙니다.

## 4. 보장하지 않는 것
- PC 설치기는 유료 코드서명을 하지 않아 Windows SmartScreen과 macOS Gatekeeper가 경고합니다.
- 대상 헤드유닛(`jsn_kr`, API 17) 밖의 호환성과 실차 동작은 [확인 범위](docs/STATUS.md)를 보세요.

## 취약점 신고
공개 이슈 대신 **Security → Report a vulnerability**로 알려 주세요.
