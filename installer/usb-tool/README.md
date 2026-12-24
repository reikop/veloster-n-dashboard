# N 계기판 USB 도구

[USB 업데이트](../../docs/USB_UPDATE.md)용 USB 메모리를 준비하는 Windows·맥 프로그램입니다.

## 기능
- 꽂힌 USB 메모리 목록 (내장 디스크는 나오지 않음)
- USB에 든 업데이트 파일의 버전 확인, 최신 릴리스와 비교
- 검사: FAT32·MBR·남은 공간·쓰기, 디스크 오류 검사
- FAT32 포맷: `포맷`을 입력해야 진행됩니다. 256 GB보다 큰 디스크는 포맷하지 않습니다. Windows에서 32 GB보다 큰 USB는 32 GB만 씁니다.
- 최신 버전 넣기: 서명·해시를 확인한 뒤에만 USB에 씁니다. USB의 다른 파일은 그대로 둡니다.
- 꺼내기, 자동 업데이트(시작할 때 새 버전 확인)

## 실행
[v1.20.10 USB 도구](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10)에서 받습니다.
- **Windows**: `vn-usb-tool-windows.zip` → `N계기판USB.exe`. 관리자 권한을 묻습니다. SmartScreen 경고가 뜨면 **추가 정보 → 실행**을 누르세요.
- **맥**: `vn-usb-tool-mac.zip` → `N 계기판 USB.app`. 처음에는 **우클릭 → 열기**로 엽니다.

포맷이나 쓰기 중에는 창이 닫히지 않습니다.

## 명령줄
```
vn-usb-tool list                      USB 목록
vn-usb-tool check ID                  검사
vn-usb-tool write ID [--zip FILE]     최신 버전 넣기
vn-usb-tool format ID --size N --yes  FAT32 포맷 (N: list의 size=)
vn-usb-tool eject ID                  꺼내기
```

## 개발
Go 1.24 이상. `go test ./...`, 실제 포맷 시험은 `test/mac.sh`(디스크 이미지)·`test/windows.ps1`(VHD), 릴리스 빌드는 `scripts/build_usb_tool.sh`.
