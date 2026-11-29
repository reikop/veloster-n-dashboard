# USB 업데이트 / USB update

## 한국어

컴퓨터나 폰 없이 USB 메모리로 N 계기판과 '내 앱'을 업데이트합니다. **이 기능이 들어간 버전을 처음 한 번은 설치기(ADB)로 설치해야** 하고, 그다음 버전부터 USB로 됩니다.

1. USB 메모리를 준비합니다. 둘 중 하나로 하면 됩니다.
   - **[USB 도구](../installer/usb-tool/README.md)(권장)**: 실행해서 USB를 고르고 **[최신 버전 USB에 넣기]**를 누릅니다.
   - **직접**: [릴리스](https://github.com/reikop/veloster-n-dashboard/releases/latest)의 `vn-usb-update.zip`을 풀어 **`vn-update` 폴더를 USB 맨 위**에 넣습니다(FAT32).
2. USB를 안전하게 꺼냅니다.
3. 시동을 켠 차에 USB 메모리를 꽂습니다. 설치된 것보다 새 버전이면 **USB 업데이트** 창이 뜹니다. 뜨지 않으면 **'내 앱' → USB 업데이트**를 누릅니다.
4. **[설치]** → **[지금 설치]**. 계기판이 먼저, '내 앱'이 나중에 바뀝니다. 그동안 두 앱이 잠시 닫히고, 앱별 진행 상태와 진행 바가 나온 뒤 "업데이트 완료" 화면에서 계기판이나 '내 앱'을 엽니다.

같은 번들은 꽂을 때 한 번만 저절로 뜹니다(꽂아 둔 채 시동을 걸 때마다 뜨지 않게). 다시 보려면 '내 앱' → USB 업데이트.

**'내 앱' 열기용 메모리:** 맨 위에 빈 `vn-myapps` 폴더가 있는 메모리를 꽂으면 '내 앱'이 열립니다. ☆ 연결이 풀렸는데 바로가기 버튼도 꺼 둔 경우의 복구 경로입니다.

안전장치
- 두 앱은 누구나 구할 수 있는 AOSP 플랫폼 시험 키로 서명되어 있어, APK 서명만으로는 우리 파일인지 알 수 없습니다. 그래서 `manifest.txt`는 별도의 **업데이트 키**(RSA 2048)로 서명하고, '내 앱'은 이 서명과 각 APK의 크기·SHA-256·서명자·패키지·버전을 모두 확인한 뒤에만 설치합니다. 하나라도 다르면 설치하지 않습니다.
- 벨로스터 N 헤드유닛(`jsn_kr`, API 17)용 번들만, 이미 설치된 앱보다 **새 버전**일 때만 받습니다. 다른 앱은 설치할 수 없습니다.
- 화면에서 [설치]를 누르기 전에는 아무것도 설치하지 않습니다. USB를 꽂기만 해서 설치되는 일은 없습니다.
- '내 앱'이 설치 권한(`INSTALL_PACKAGES`, 플랫폼 서명 앱에 주어짐)을 받지 못하는 헤드유닛에서는 순정 설치 화면이 앱마다 한 번씩 열립니다. 거기서 [설치]를 누르세요.

확인 범위: 호스트 시험(번들 생성·서명·거부 경우), 안드로이드 에뮬레이터(API 24)에서 USB 장착 신호 → 창 → 설치 화면 없이 두 앱 교체 → 완료 알림 → 같은 버전 다시 꽂으면 창 안 뜸. **벨로스터 N 실차에서는 아직 확인하지 않았습니다**(USB 장착 신호를 앱이 받는지, 설치 권한이 주어지는지).

## English

Update the N Dashboard and My Apps from a USB stick, without a computer or phone. **The first version with this feature goes in with an installer (ADB) once**; later versions can come by USB.

1. Prepare the stick with the [USB tool](../installer/usb-tool/README.md) (pick the stick, **최신 버전 USB에 넣기**), or unzip `vn-usb-update.zip` from the [release](https://github.com/reikop/veloster-n-dashboard/releases/latest) and put the **`vn-update` folder at the top of the stick** (FAT32).
2. Eject the stick safely.
3. Plug the stick into the car with the ignition on. When it holds newer versions than installed, **USB update** opens; otherwise use **My Apps → USB update**.
4. **Install** → **Install now**. The dashboard is replaced first, My Apps last; both close for a moment, each app's step and a progress bar show, and the done screen opens the dashboard or My Apps.

A bundle opens the screen by itself once per stick contents. A stick with an empty `vn-myapps` folder at its top level opens My Apps (the way back when ☆ was unlinked and the shortcut button is off).

Safeguards: `manifest.txt` is signed with a separate **update key** (the APKs carry the public AOSP platform test key, which proves nothing); My Apps checks that signature and every APK's size, SHA-256, signer, package and version, only for this head unit (`jsn_kr`, API 17), only newer versions of the two apps, and only after the tap. Without `INSTALL_PACKAGES` it falls back to the system installer screen, one per app.

Checked: host tests and an Android emulator (API 24). **Not yet checked in the car.**

For developers: `scripts/usb_update.py` makes the bundle; the release workflow adds it when the `USB_UPDATE_KEY` secret holds the update key's private half. Format: `apps/hub/src/com/veloster/carplayhub/usb/UsbBundle.java`.
