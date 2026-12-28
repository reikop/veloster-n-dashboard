# 계기판의 휴대폰 연결과 앱 업데이트

[English](#english) · [N Drive](../webapp/README.md) · [권한과 통신 범위](../SECURITY_ko.md)

v1.19.2부터 내비의 계기판 앱에 자동 연결과 앱 업데이트 화면을 넣었습니다. 웹페이지를 열지 않아도 동작합니다.

## 처음 연결할 때

1. 순정 Bluetooth에 휴대폰을 페어링합니다. iPhone에서는 개인용 핫스팟의 다른 사람의 연결 허용을 켜고, Android에서는 블루투스 테더링을 켭니다.
2. 계기판 상단 **휴대폰 아이콘 → 연결 설정**에서 페어링한 기기 하나를 선택합니다. 첫 선택 시 **시동 시 자동 연결**이 켜집니다.
3. 휴대폰 아이콘을 누르면 휴대폰 연결, 인터넷, 웹 계기판 전송 상태와 QR 코드가 표시됩니다. 필요하면 **다시 확인**을 누릅니다.

## 자동 연결과 인터넷 사용량

- **시동 시 자동 연결**을 끄면 연결된 휴대폰은 이번 시동 동안 계속 사용합니다. 다음 시동부터 **지금 연결**을 누르면 선택한 휴대폰에 한 번 연결합니다. 이때도 자동 연결 설정은 꺼진 채로 유지됩니다.
- 자동 연결이 꺼져 있으면 **연결 설정**에서 연결을 끊거나 대기 중인 시도를 취소할 수 있습니다. **기기 선택 해제**는 계기판에 저장한 기기 주소를 지웁니다. 순정 블루투스 페어링은 유지됩니다.
- **인터넷 사용량**은 이번 연결에서 계기판 앱이 보낸 양과 받은 양의 합계입니다. 인터넷 확인과 버전 조회, 다운로드, 이어받기 중 실제로 주고받은 HTTP 헤더와 본문을 기준으로 추정합니다. 응답이 없는 요청, 기기에 이미 저장된 파일, 웹 계기판 전송, DNS·암호화·통신망 부가 데이터, 다른 앱의 사용량은 제외합니다. 통신사 집계와 차이가 날 수 있습니다. 다시 연결하면 0부터 계산합니다.

내비에 블루투스 인터넷 공유 기능이 있어야 합니다. 순정 블루투스는 이 기능이 꺼져 있어서, **연결 설정**에 **블루투스 패치 설치**가 나타납니다. 계기판이 차에 있는 순정 블루투스로 패치를 만들어 설치합니다(`/system`은 바꾸지 않음). 설치하는 2~3분 동안 블루투스가 다시 시작되어 통화와 음악이 끊깁니다. 같은 화면의 **원래대로**로 되돌릴 수 있습니다. 기기 선택을 해제해도 N Drive는 사용 가능한 블루투스 공유 연결에서 대기합니다.

## 앱 업데이트

- **자동 버전 확인과 업데이트 다운로드·이어받기 시 휴대폰 요금제에 따라 데이터 요금이 발생할 수 있습니다.** 다운로드 전에 화면 하단에서 전체 용량이나 남은 용량을 확인하세요.
- 계기판은 휴대폰을 통해 GitHub의 정식 릴리스에서 `vn-usb-update.zip`의 앞 4 KiB를 읽어 서명과 버전을 확인합니다. 새 연결에서 확인하고, 같은 연결에서는 성공 후 6시간, 실패 후 5분을 기준으로 다시 확인합니다. 인터넷 도달 여부는 별도 HTTPS 요청으로 확인합니다.
- v1.20.16부터 **앱 업데이트 → 베타 끔 → 베타 켜기**를 선택하면 정식판과 함께 베타를 확인합니다. 기본은 꺼짐입니다. 켠 경우에만 `https://reikop.io/n-web/ota-beta.bin`의 서명된 목록과 GitHub의 해당 `vX.Y.Z-beta` 목록이 일치하는지 확인합니다. 두 앱의 버전 코드가 모두 정식판 이상이고 하나 이상이 더 높아야 합니다. 베타를 끄면 다운로드와 대기를 취소하고 정식판으로 다시 확인합니다. 설치한 앱은 더 높은 정식판이 나올 때까지 유지합니다.
- 새 버전을 찾으면 **백그라운드에서 자동으로 받습니다**(기본 켬). 설치된 두 앱 중 버전 코드가 더 높은 대상의 APK만 받고, 연결이 끊기거나 시동을 껐다 켜도 같은 버전의 파일은 이어받습니다. 다 받으면 **앱 업데이트** 알림이 뜹니다. **휴대폰 아이콘 → 앱 업데이트**의 **자동 받기**로 끄면 **다운로드**를 눌러 받습니다. 받는 중에는 **일시 정지**할 수 있습니다.
- 서명·해시·패키지·버전을 검증한 후 시동이 켜져 있으면 **지금 설치**를 누를 수 있습니다. 설치는 자동으로 시작하지 않습니다. 받은 파일은 휴대폰 연결이 끊겨도 설치할 수 있습니다. 작업이 끝날 때까지 전원을 유지하세요. 내비 권한에 따라 시스템 설치 확인창이 열릴 수 있습니다. 휴대폰 웹앱에는 설치 기능이 없습니다.
- 새 버전을 찾으면 **업데이트 내용**으로 변경 내용을 읽을 수 있습니다. 다운로드 전에 릴리스의 `vn-release-notes.bin`(몇 KB)을 받아 업데이트 키 서명과 버전을 확인한 뒤 보여 줍니다. 받지 못하면 다 받은 뒤 검증한 새 계기판 APK에 들어 있는 같은 글을 보여 줍니다. 업데이트가 끝난 뒤 완료 알림을 누르면 한 번 자동으로 열립니다. v1.19.7 이하에는 이 화면이 없어서, 그 버전에서 올릴 때는 설치 후에만 보입니다.
- 두 앱이 모두 대상이면 내 앱을 먼저 설치합니다. 계기판이 교체되면 프로세스가 종료되므로 다시 시작할 때 버전과 설치 파일 해시를 확인해 알립니다. 부분 실패 시 이미 적용된 앱은 그대로 남고 다음 검사에서 남은 앱을 확인합니다. [USB 업데이트](../docs/USB_UPDATE.md)도 계속 사용할 수 있습니다.

## 통신과 복구

시동·절전 복귀, 페어링 상태, PAN 장치와 주소 할당을 따로 확인합니다. 연결 요청은 15초, 장치 생성은 6초, DHCP 주소 할당은 18초를 기다립니다. 재시도 간격은 2초부터 30초까지 늘어납니다.

GitHub와 릴리스 CDN 모두에 연결할 수 없는 상태가 별도 검사에서 두 번 확인되면 선택한 PAN만 다시 연결합니다. 실시간 웹 전송, 다운로드, 설치와 겹치면 복구를 미룹니다. 인증서 오류나 서버 한 곳의 오류만으로 연결을 끊지 않습니다. 통화·음악 설정과 휴대폰 음량은 변경하지 않습니다.

내비 펌웨어 빌드와 관계없이 순정 도구(amossu·busybox·iptables)가 있으면 PAN의 임시 통신 규칙을 설정합니다. 차량 모뎀이 있으면 기본 경로와 DNS를 유지하며 두 업데이트 호스트만 휴대폰으로 보냅니다. 이때 쓰는 주소가 바뀌면 접속에 실패할 수 있습니다. PAN 단독 연결에서는 필요한 경로와 DNS를 임시 설정하고 해제 시 복원합니다. 이 도구가 없는 내비에서는 기존 PAN 경로가 직접 동작해야 합니다.

## 빌드와 확인 범위

`python3 webapp/build.py`는 모의 시동, 연결 재시도와 복구, 임시 경로의 정리, 서명된 인덱스와 이어받기를 검사합니다. [APK 빌드](../scripts/build.py)는 `third_party/vnnet`의 ARMv7 HTTPS 모듈, CA 파일, 고지문을 고정 SHA256과 비교합니다. 계기판 안의 DEX와 자산도 확인합니다. 네이티브 모듈은 사전 빌드한 curl·OpenSSL·c-ares 실행 파일입니다. [버전·고지문](../third_party/vnnet/THIRD_PARTY_NOTICES.txt)

정식 태그에서는 USB와 OTA가 공유하는 서명된 묶음이 필요합니다. [배포 검사](tests/BundleCheck.java)는 계기판의 파서로 서명·버전을 검증하고 두 APK의 바이트 범위를 읽어 원본 파일과 SHA256을 대조합니다.

실차에서 시동 후 자동 연결, 인터넷 확인과 업데이트 정보 확인을 확인했습니다. 다운로드와 실제 앱 교체는 실차 확인이 남아 있습니다.

## English

**Mobile data charges may apply to automatic version checks, downloads and resumed downloads.** Check the total or remaining size above the download button.

Starting with v1.19.2, the dashboard integrates ignition-based reconnection, recovery and app updates. The head unit needs Bluetooth PAN, which the factory Bluetooth has switched off: 연결 설정 then offers 블루투스 패치 설치, made on the car from its own factory Bluetooth (`/system` unchanged; takes two to three minutes; Bluetooth restarts, so calls and music stop). 원래대로 removes it. Enable tethering on the phone and use the phone icon → 연결 설정 to select a bonded device once. The web page can stay closed.

Tap the phone icon to see estimated data usage and toggle automatic connection at ignition. Switching it off keeps the current link and remembers the selected phone. Use 지금 연결 for one drive or 기기 선택 해제 to forget the selection. The meter counts HTTP requests that receive a response, headers and downloaded bytes during this connection. Local web traffic, cached files, other apps and lower-layer overhead are excluded. Carrier totals may differ.

The dashboard checks the signed prefix of the official GitHub USB bundle over the selected phone. Open 앱 업데이트 to download, pause or resume. Installation needs a separate tap with the ignition on and a fresh stationary signal. My Apps updates first, then the dashboard. On restart the dashboard verifies installed versions and hashes. The USB workflow remains available. See [network details](../SECURITY.md) for temporary PAN rules, the supported JSN firmware and the separate update key. The integrated build still needs an in-car test.
