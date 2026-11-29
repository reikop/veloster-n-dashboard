# N 계기판 USB 도구

[USB 업데이트](../../docs/USB_UPDATE.md)용 USB 메모리를 준비하는 Windows·맥 프로그램입니다. 실행하면 자기 창이 열립니다(맥 WKWebView, Windows WebView2). 브라우저는 열지 않습니다. Windows에 WebView2 런타임이 없으면(Windows 10/11에는 보통 들어 있음) 기본 브라우저로 대신 엽니다.

## 하는 일
- **USB 찾기**: 꽂힌 USB 메모리만 보여 줍니다. 내장 디스크와 외장 SSD 같은 USB가 아닌 디스크는 목록에 나오지 않습니다.
- **버전 비교**: USB에 든 `vn-update` 파일을 읽어 서명과 APK 해시를 확인하고, 그 버전(계기판·내 앱 versionCode)을 GitHub 최신 릴리스와 비교합니다.
- **검사**: 헤드유닛에 맞는지 봅니다.
  - FAT32인지, MBR 파티션인지(Android 4.2는 GPT를 못 읽음), 파티션이 하나인지
  - 남은 공간, 실제 쓰기·읽기 시험
  - [디스크 오류 검사]: 맥은 `fsck_msdos`(diskutil verifyVolume), Windows는 `chkdsk`. 둘 다 읽기만 합니다.
- **FAT32 포맷**: USB 전체를 MBR + FAT32 하나(이름 `VNUPDATE`)로 만듭니다. `포맷`을 직접 입력해야 진행되고, 포맷 직전에 같은 USB(같은 크기)인지 다시 확인합니다. 외장 하드·SSD도 USB로 연결되면 목록에는 나오지만, 256 GB보다 큰 디스크는 포맷하지 않습니다. Windows 기본 도구는 32 GB를 넘는 FAT32를 만들지 못하므로, 큰 USB는 앞쪽 32000 MB만 씁니다. 업데이트에는 충분합니다.
- **최신 버전 넣기**: 릴리스의 `vn-usb-update.zip`을 받아 순서대로 확인한 뒤 USB에 넣습니다.
  1. `SHA256SUMS.txt`로 다운로드를 확인합니다.
  2. 업데이트 키 서명과 APK 해시를 확인합니다. 내 앱이 차에서 하는 것과 같은 검사입니다.
  3. `vn-update.part/`에 쓴 뒤 기존 `vn-update/`와 바꿉니다.
  4. USB에서 다시 읽어 확인합니다.

  확인에 실패하면 USB를 건드리지 않습니다. 맥이 FAT에 남기는 `._` 파일은 지웁니다. 다른 파일(음악 등)은 그대로 둡니다.
- **꺼내기**: 안전하게 분리합니다.
- **자기 업데이트**: 시작할 때 GitHub 최신 릴리스를 확인합니다. 이 도구보다 새 버전이 있으면 받아서 `SHA256SUMS.txt`로 확인한 뒤 실행 파일을 바꾸고 다시 시작합니다. 인터넷이 없으면 건너뜁니다.

## 실행
릴리스에서 받습니다.
- **Windows**: `vn-usb-tool-windows.zip` → `N계기판USB.exe`. 디스크를 다뤄야 해서 관리자 권한(UAC)을 묻습니다. 코드서명 인증서가 없어 SmartScreen이 "Windows의 PC 보호" 창을 띄우면 **추가 정보 → 실행**을 누르세요.
- **맥**: `vn-usb-tool-mac.zip` → `N 계기판 USB.app`. 처음 한 번은 Gatekeeper가 막습니다. 앱을 **우클릭 → 열기**, 또는 시스템 설정 → 개인정보 보호 및 보안 → **그래도 열기**를 누르세요.

창을 닫거나 [종료]를 누르면 끝납니다. 포맷이나 쓰기 도중에는 창이 닫히지 않고 "작업 중입니다"라고 알려 줍니다. 받은 파일이 정말 이 저장소에서 빌드된 것인지는 `gh attestation verify`나 `SHA256SUMS.txt`로 확인할 수 있습니다.

## 명령줄
```
vn-usb-tool list                     USB 목록 (ID, 마운트, 파일 시스템, 크기, USB의 업데이트 상태)
vn-usb-tool check ID                 검사
vn-usb-tool write ID [--zip FILE]    최신 릴리스(또는 받아 둔 ZIP)를 USB에 넣기
vn-usb-tool format ID --size N --yes FAT32 포맷 (모든 파일 삭제; N은 list의 size=, 다른 USB면 거부)
vn-usb-tool eject ID                 꺼내기
vn-usb-tool [--no-update]            자체 창 열기 (--browser: 기본 브라우저로, --no-browser: 주소만 출력)
```

## 개발
Go 1.24 이상. 의존성은 Windows 창용 `github.com/jchv/go-webview2`(MIT, cgo 없음) 하나입니다. 맥 창은 cgo + Objective-C(`window_darwin.m`)이고, cgo 없이 빌드하면 브라우저로 엽니다. Windows exe의 아이콘·매니페스트(관리자 권한, 고해상도 화면 대응)는 `winres/winres.json`을 빌드 때 go-winres로 넣습니다.
- `go test ./...`: 번들 규칙(내 앱 `UsbBundle.java`와 같음, 공개키 일치 시험 포함), 쓰기·교체, 다운로드 해시, 자기 업데이트, 화면 서버(토큰·Host·JSON 확인, 포맷 확인 문구·크기 재확인)
- 실제 시험(CI): 진짜 디스크는 쓰지 않습니다. `VN_USB_TOOL_ALLOW_IMAGE`로 지정한 디스크 이미지 하나만 목록에 넣어 v1.15.0 실제 번들로 포맷부터 검사까지 합니다.
  - 맥: `test/mac.sh`(hdiutil 디스크 이미지)
  - Windows: `test/windows.ps1`(diskpart VHD)
- 릴리스 ZIP: `scripts/build_usb_tool.sh`(버전은 `-X main.version`, 재현 가능한 빌드)

창 안의 화면은 이 프로그램이 `127.0.0.1`에서 띄우는 페이지입니다. 이 페이지는 주소에 든 임의 토큰이 있어야 하며, Host 헤더와 JSON 요청만 받습니다. 다른 웹페이지가 이 도구에 포맷을 시킬 수 없게 하려는 장치입니다.

확인 범위(2026-11-29):
- 맥: 디스크 이미지로 목록·FAT16 거부·포맷·실제 v1.15.0 릴리스 받기·쓰기·검사·fsck·꺼내기·종료를 화면(브라우저)과 명령줄로 확인했습니다. 자체 창(WKWebView)이 뜨고 페이지가 서버에 붙는 것도 확인했습니다.
- Windows: 명령줄 기능은 CI의 VHD 시험으로 확인했습니다. 자체 창(WebView2)·아이콘·UAC는 컴파일만 확인했고 실제로 띄워 보지는 않았습니다.
- 실제 USB 메모리와 실차에서는 아직 확인하지 않았습니다.
