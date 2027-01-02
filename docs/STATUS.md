# Compatibility and verification / 호환성·확인 범위

[Documentation](README.md) · [한국어](#한국어)

Reviewed **2026-12-30**. Both car apps, the installers and the USB tools use **2.0.0**. Map timing was measured with an experimental navigation build on a parked JSN. Patch v4 was built from archived navigation data on a host.

## Supported target

| Item | Target |
| --- | --- |
| Vehicle | Korean Veloster N JSN |
| Software shown by the vehicle | `JSN.KOR.SOP.V141.250902.STD_H` |
| Installer identity | `ro.product.name=jsn_kr` |
| Android | 4.2.2 / API 17 |
| Incremental build | `eng.vmadmin.20250902.081552` |
| Platform | Telechips `tcc893x`, factory `automotive` library |

The installer checks the live product and SDK. A different build number triggers a warning and installation continues. A generic firmware `build.prop`, matching Android version, or a Gen5W label does not establish compatibility. Other models/regions/builds are unverified; this project does not install NEMESIS.

## Current release

[N Dashboard 2.0.0 (81) and My Apps 2.0.0 (60)](releases/v2.0.0.md) add 5:5 layouts with the factory map or a second dashboard, N Cockpit, saved designs, the 12V history, drive log and acceleration comparison, 12 synthesized engines and factory volume in Retro Audio. All 27 screens were checked with a simulated drive on a host and an emulator. In-car installation, restart, the live map in 5:5 and sustained load are unverified.

[N Dashboard 1.20.15 (67) and My Apps 1.20.15 (53)](releases/v1.20.15.md) allow the rear window to open and remain visible in motion. The preview no longer reads speed or gear and still yields to the factory cameras. Host checks cover the camera service and UI policy. In-car operation while driving is unverified.

[N Dashboard 1.20.14 (66) and My Apps 1.20.14 (52)](releases/v1.20.14.md) allow the rear preview to open and stay open while stopped in neutral, even if the parking brake is released or its signal is missing. The dashboard still yields to the factory camera. This change has been tested on the host. In-car verification is pending.

[N Dashboard 1.20.13 (65) and My Apps 1.20.13 (51)](releases/v1.20.13.md) add parked rear preview, optional map timing in navigation patch v4, taxi resume under one hour, and audio meter and cassette fixes. The dashboard uses CAMERA for local display. Video is never stored or sent. In-car OTA, restart, sustained load and transitions into reverse remain unverified.

[N Dashboard 1.20.12 (64) and My Apps 1.20.12 (50)](releases/v1.20.12.md) include seven cassette designs, transport sounds, 39 display modes across six [Car Audio decks](CAR_AUDIO.md#english) and RGB565 panels. The dashboard remembers each screen’s deck when you tap its active tab. Host tests covered display modes and tape motion. An API 36 emulator verified selection, restoration, decoded pixels and illumination. In-car audio timing, artwork delivery, installation and restart remain untested.

[N Dashboard 1.20.11 (63) and My Apps 1.20.11 (49)](releases/v1.20.11.md) add six [Car Audio decks](CAR_AUDIO.md#english) on screen 26 and remove the navigation keyboard control. Host and emulator tests covered simulated volume changes and floating-only taxi trips. Actual media volume sync, fuel readings for ECO and startup with only the floating window need in-car testing.

[N Dashboard 1.20.10 (62) and My Apps 1.20.10 (48)](releases/v1.20.10.md) include the setup guide, speed source selection, Retro Audio swipes and a shared EQ, cassette auto-reverse and corrected brightness levels. Host and emulator checks do not establish in-car operation.

[N Dashboard 1.20.8 (61) and My Apps 1.20.8 (47)](releases/v1.20.8.md) share a 10-band editor. Factory AV tone controls are separate. The cassette deck keeps its lighting and uses a revised peak scale. Playback paths and tone changes in the car still need verification.

[N Dashboard 1.20.7 (60) and My Apps 1.20.7 (46)](releases/v1.20.7.md) add cassette meters, album changes and optional system brightness profiles. Host tests used synthetic playback, a simulated display service and an 800×480 emulator. Actual source availability, illumination polarity, panel brightness and startup still need in-car checks.

[N Dashboard 1.20.6 (59) and My Apps 1.20.6 (45)](releases/v1.20.6.md) add five Retro Audio skins and eight scenes. Firmware build numbers no longer limit tyre temperature requests. Drag and circuit boards load independently of sharing and the GitHub connectivity probe. Publishing requires consent. Host tests covered simulated sensor replies and uploads, and anonymous reads of all six circuit boards and the drag board. In-car testing is pending.

## Previous releases

[N Dashboard 1.20.5 (58) and My Apps 1.20.5 (44)](releases/v1.20.5.md) keep the last readings, tyre temperatures, control status and warning lamps visible. Version 1.20.4 was tagged without publishing a release. A held value may differ from the current vehicle state. Live calculations retain the original timestamps. Visible favourites control startup and background work. My Car can finish loading on first launch. N-Amp restores its layout and adds iPod and USB lists. Tyre temperatures default to on for supported Korean JSN units unless explicitly disabled. Verified on the host and emulator. In-car startup, audio and long-running behaviour still need checking.

[N Dashboard 1.20.3 (56) and My Apps 1.20.3 (42)](releases/v1.20.3.md) add N-Amp (beta), opt-in tyre temperatures and door status to the dashboard. Screens share telemetry, defer loading and store opaque backgrounds in 16-bit colour. Artwork stays visible until the home screen takes over. N-Amp uses Android’s audio recording permission for playback visualisation while visible. It does not open the microphone or save or send audio. Host tests and emulator checks do not establish in-car performance, audio and iPod support, wheel order, or door and warning lamp behaviour. My Apps receives a version bump only.

[N Dashboard 1.20.2 (55) and My Apps 1.20.2 (41)](releases/v1.20.2.md) give the circuit screen the winding roads' header and ranking panel (lap and sector tabs, this car's place, the first six) and open circuit standings in N Drive's shared ranking dialog. One opt-in now covers the circuit, winding and drag rankings (and 공유 중지 stops all three); before, a winding or drag claim also posted circuit laps without asking. The head unit fetches a board only while its panel is open, and the app-link route now carries the circuit commands. Host tests and rendered screens only; not yet in the car. My Apps receives a version bump only.

[N Dashboard 1.20.1 (54) and My Apps 1.20.1 (40)](releases/v1.20.1.md) add opt-in circuit rankings (best lap and sectors per track, posted with a server token; the VIN is kept only as a keyed hash), a lap log with per-lap traces for N Drive, recorded custom courses (loop or point-to-point), the optimal lap and an external NMEA GPS over Bluetooth (test); KIC, KIC national, Inje and Taebaek get measured sector lines. ECO values no longer blank for a frame when a record arrives while the screen draws; a screen added by an update gets a header tab once, and 설정 → 화면 shows all 25 rows. Host tests only; not yet in the car. My Apps receives a version bump only.

[N Dashboard 1.20.0 (53) and My Apps 1.20.0 (39)](releases/v1.20.0.md) add six Korean winding roads with sectors, a 200 m view ahead and opt-in pass-count rankings per direction; drag starts from the accelerator, with event rankings and a shift-by-shift run view; an ECO screen with fuel economy against the average since launch and engine graphs; and the taxi meter starting at app launch. The dashboard also rebuilds an app update from the installed APK and fetch only the changed entries over the phone (1.19.8 to 1.19.9 would have been 1.1 MB instead of 32 MB), checked against the signed SHA-256 with a whole download as the fallback. A drag now moves the navigation alert copied to the dashboard instead of closing it, and the place is kept per page. Checked with host tests, a local ranking server and the real 1.18.1, 1.19.8 and 1.19.9 APKs; not yet in the car. The rankings need `laps.php` on the server. My Apps receives a version bump only.

[N Dashboard 1.19.9 (52) and My Apps 1.19.9 (38)](releases/v1.19.9.md) keep the drive mode until the car sends another one, bring the floating window back after an update, put a time limit on the Bluetooth patch backup, clear a navigation patch marked busy by a process that went away, and add Bluetooth diagnostics: sent whole over the phone's internet, or as at most four QR pages. Checked with host tests, a QR decoder and a local server; not yet in the car. My Apps receives a version bump only.

[N Dashboard 1.19.8 (51) and My Apps 1.19.8 (37)](releases/v1.19.8.md) show the signed release notes on the update screen before the download, put the head unit's tethering address into the N Drive QR so a phone on any tethering range finds it, guide Android phones through tethering, Chrome and local network access, and keep the Bluetooth patch going when its data backup fails or stalls. Checked with host tests, an emulator and a QR decoder; not yet in the car. My Apps receives a version bump only.

[N Dashboard 1.19.7 (50) and My Apps 1.19.7 (36)](releases/v1.19.7.md) send the N Drive live gauges on their own unordered channel (a lost sample is skipped instead of holding back the newer ones), set up the PAN firewall rules on any firmware build that has the needed tools, and keep the Bluetooth patch screen from hanging when Bluetooth does not answer. Measured on a Mac with simulated loss; not yet checked in the car. [1.19.6](releases/v1.19.6.md) added the Bluetooth PAN patch, NEMESIS recorded engine sound and N Drive place search through the stock navigation.

[N Dashboard 1.19.5 (48) and My Apps 1.19.5 (34)](releases/v1.19.5.md) add DF Gauge and a compact navigation card to the dashboard. Drivers can check again from the update completion screen when connected. My Apps receives a version bump only. The new layouts were checked on an 800×480 emulator. In-car OTA installation, live DF Gauge readings and a comparison with factory guidance remain unverified.

## Earlier vehicle checks and release history

[N Dashboard 1.19.4 (47) and My Apps 1.19.4 (33)](releases/v1.19.4.md) apply N CUSTOM from N Drive; on a 6MT car the exhaust setting applied within 0.3 s and an unconfirmed ESC OFF was refused. [1.19.3](releases/v1.19.3.md) fixed the OTA install gate of [1.19.2](releases/v1.19.2.md) and add background download; their OTA install is not yet checked in the car. 1.19.2 shares a single installer version; v1.19.0 and v1.19.1 were withdrawn before publication. On the target car, a test build from the same source was installed with settings kept. After an ignition cycle the dashboard alone reconnected to the selected phone and checked for updates. N Drive on iPhone (Safari) and Android (Chrome) connected over WebRTC, including an Android phone on a random tethering range found through `where.php`. Odometer entry, destination input to the factory navigation, the N Drive QR and per-car backup registration, save and restore worked. Still unverified in the car: OTA download, installation and restart (this is the first release it can offer), GPS lap timing, CUSTOM feedback by trim, settings restore and tablet use.

| Artifact | Vehicle evidence | Still unverified |
| --- | --- | --- |
| N Dashboard 1.11.0 (versionCode 26) | v20–v24 installed on 2026-11-24: GPS taxi fare region (Daejeon), drive-mode values N / N CUSTOM / NORMAL (6 / 4 / 0) and their labels, alert-channel sounds, F1 tile change saved, Neon Drive page and exit, neutral marker position. v25 (N CUSTOM purple) installed from the Android installer on a tablet over OTG on 2026-11-25; the owner confirmed the purple N CUSTOM colour. 1.11.0 adds 설정 → 정보 → USB 디버깅 (the same OEM request as My Apps). 설정 → 글꼴 ([font manager](FONTS.md)) is released from 1.11.1; 1.11.4 changes the bundled fonts to ten (Asta Sans, Pretendard, NanumSquare Neo, Busan Dandi Gothic/Myeongjo/Script, LeeSeoyun, Nanum Pen/Brush, Poor Story). Host tests only; the owner confirmed amossu root. | 1.11.0 on the car, the USB debugging switch in the dashboard, the font manager (apply from the app, font after the reboot), floating window, race/lambda/tacho screens, learned downshift target, settings restore, SPORT/ECO values, DCT estimate |
| My Apps 1.11.0 (versionCode 12) | v10 installed 2026-10-27 with readback hash match; owner confirmed HOME edge-button reopening. v11 installed 2026-11-25 (tablet over OTG); the owner confirmed ☆ → dashboard | 1.11.0 on the car (version name only) |
| Vehicle signals | RPM, temperatures, TPMS, NAdd gear/pedal/brake/steering, drive mode | Active ABS/TCS/ESC transitions, exhaust temperature, e-LSD; JSN has no clutch signal |

[1.18.0](releases/v1.18.0.md) refreshed the instruments, navigation card, 3D camera, floating window and launcher.

1.17.1 puts the navigation guidance on one card (turn, lanes always shown, road-ahead map, limit and camera), draws the speed-camera alert from the data instead of the factory image, and keeps the navigation patch after a reboot (versionCode raised; 원래대로 keeps the navigation data). Car: the patch survived a reboot on the owner's car and the old-log prompt worked; the camera alert and the always-on lane row were checked on an emulator only.

1.17.0 adds the navigation on the dashboard: the factory navigation's alerts (OSD) and its next turn (HUD) in each page's look, and 설정 → 내비 → 내비 패치, which patches and installs the car's own factory navigation on the car (no PC; about 3.5 minutes; 원래대로 removes it). Car: the patch installed and was read back on the owner's car, and turn guidance was seen while driving; speed-camera alerts drawn by the dashboard and 원래대로 on the car are not verified yet.

1.16.2 fixes formatting in the Windows USB tool: Clear-Disk leaves a removable stick MBR and Initialize-Disk refused it, so formatting stopped at the partition table; the tool now also shows the real PowerShell error. Checked on Windows 11 with a 128 GB stick (elevated), not in the car; the car apps are unchanged apart from the version.

1.16.1 is 1.16.0 with the car APKs reproducible on Linux as well as macOS (PNGs are no longer re-encoded; the 1.16.0 Linux rebuild of My Apps differed).

1.16.0 brings a new header from the i30 PD build v1.22 (the clock at the left end, 12 / 24 hours on a hold; the favourite screens as tabs, picked with a line in 설정 → 화면; a grouped list of every screen; home as an icon), settings without 완료, navigation alerts and turn guidance on the dashboard (needs a separately patched stock navigation app), Retro stepping back on a left tap, My Apps in the i30 PD look with a USB-folder way back when ☆ is unlinked, the Windows / macOS USB tool and build provenance with reproducible car APKs. Checked on hosts and an emulator, not in the car.

1.15.0 adds USB update: unzip vn-usb-update.zip onto a USB stick, plug it in, and My Apps offers to replace the dashboard and itself (a manifest signed with a separate update key, every APK checked, only newer versions for this head unit, only after a tap; no installer screen where INSTALL_PACKAGES is granted, else the system installer). Checked on an emulator, not in the car; this version itself goes in with an installer once.

1.14.0 adds 레트로, a tab of eight 1980s-style digital dashboards (a tap moves to the next; turn arrows from Neon Drive's hscand feed, only signals this car sends), and on 내 차 the doors, bonnet and hatch open and the mirrors fold (test buttons; no car signal for them is decoded yet), with Korean number plates in five styles whose rear lamps light with the tail lamps. 내 차 draws lighter (the car before the backdrop, cheaper reflections, 80 % render size; emulator 12.8 -> 10.2 ms a frame), the dashboard is not redrawn under 내 차 / Neon Drive, pages let go of their memory when left, and Neon Drive's idle motion (showroom sweep, engine shake) can be turned off. None of it is checked in the car yet.

1.13.0 takes the i30 PD fork's v1.17.8–v1.18.0 updates: shapes are kept and reused instead of rebuilt every frame (the fork measured its overview going from 40 ms to 16–22 ms a frame in the car), the engine sound goes back to the earlier synthesiser with six more four-cylinder voices, optional ducking for navigation prompts and calls, and optional louder-with-speed; and Neon Drive shows the track already playing as soon as it opens. Checked on hosts only (tests and builds); not checked in the car.

1.12.0 adds the 내 차 (My Car) screen: a 3D Veloster N whose lamps, front wheels, wheel roll and body pitch/roll follow the car's turn lamps, light switch, brake, reverse, steering, speed and G sensor. Checked on hosts and an Android 7.0 emulator only; frame rate on the head unit's GPU, the turn-lamp bits and the steering / lateral-G signs on the car are unverified.

The Windows, macOS, Linux and Android installers each include both car APKs. The release also includes the [USB update](USB_UPDATE.md#english), Windows and macOS USB tools, and SHA-256 checksums. Older release metadata (`release.json`, `SHA256SUMS`, `VALIDATION.json`, `SOURCE_SHA256SUMS`) describes the October 2026 snapshots.

## Removed work

The wireless CarPlay receiver preview, USB Wi-Fi, app self-update, HTTPS module, SSH terminal and system-DNS previews, and the AVRCP Cover Art / SystemUI experiments were removed from this repository on 2026-11-24. None of them was ever in a released APK. Their history remains in git.

## 한국어

**2026-12-30 · [2.0.0 변경 내역](releases/v2.0.0.md)**

N 계기판 2.0.0(81)과 내 앱 2.0.0(60)의 전체 설치판입니다. 5:5 화면과 순정 지도, N 콕핏, 디자인 보관함, 12V·운행 일지·가속 비교, 합성 엔진음 12종, 레트로오디오 순정 음량을 반영했습니다. 화면 27종을 호스트와 에뮬레이터의 모의 주행으로 확인했습니다. 실차 설치와 재시동, 5:5 지도 갱신, 장시간 부하는 확인 전입니다.

**2026-12-27 · [1.20.15 변경 내역](releases/v1.20.15.md)**

계기판 1.20.15(67)과 내 앱 1.20.15(53)입니다. 주행 중에도 룸미러로 후방 창을 열 수 있고 출발하거나 전진 기어를 바꿔도 유지합니다. 후진 시 순정 화면을 우선합니다. 호스트에서 확인했으며 실차 주행 중 동작은 확인 전입니다.

**2026-12-27 · [1.20.14 변경 내역](releases/v1.20.14.md)**

계기판 1.20.14(66)과 내 앱 1.20.14(52)입니다. 중립으로 정차 중이면 주차 브레이크 신호가 없거나 해제 상태여도 후방 보기 창을 열고 유지합니다. 후진 시 순정 카메라가 우선합니다. 호스트에서 확인했고 실차 검증은 남아 있습니다.

**2026-12-27 · [1.20.13 변경 내역](releases/v1.20.13.md)**

N 계기판 1.20.13(65)과 내 앱 1.20.13(51)입니다. 정차 후방 보기, 내비 패치 v4의 전체 지도 갱신 개선, 1시간 미만 택시 운행 복원과 오디오 수정을 담았습니다. 카메라 권한은 내비 안에서 미리보기에만 사용합니다. 정차 중 임시 앱의 후방 영상과 시험판의 지도 갱신을 확인했고, v4 생성은 보관 자료로 시험했습니다. 이번 OTA 설치·재시동, 후진 전환과 장시간 부하는 실차 확인 전입니다.

**2026-12-26 · [1.20.12 변경 내역](releases/v1.20.12.md)**

N 계기판 1.20.12(64)와 내 앱 1.20.12(50)입니다. 카세트 7종과 효과음, 카오디오 6종의 표시 39가지, 탭 재터치와 RGB565 전면판을 반영했습니다. 표시와 테이프 동작은 호스트에서, 전환·복원과 픽셀·조명은 API 36 에뮬레이터에서 확인했습니다. 실차 음향 지연과 표지 수신, 설치·재시동은 미확인입니다.

**2026-12-25 · [1.20.11 변경 내역](releases/v1.20.11.md)**

N 계기판 1.20.11(63)에 [26번 카오디오 6종](CAR_AUDIO.md)을 추가하고 내 앱 1.20.11(49)에서 내비 키보드 설정을 삭제했습니다. 모의 음량 조절과 플로팅 창으로 시작한 택시 집계를 호스트와 에뮬레이터에서 확인했습니다. 순정 음량 연동, ECO 연료 수치와 시동 시 플로팅 창 단독 실행은 실차 확인 전입니다. 첫 설치기와 USB 도구는 v1.20.10을 사용합니다.

**2026-12-24 · [1.20.10 변경 내역](releases/v1.20.10.md)**

N 계기판 1.20.10(62)과 내 앱 1.20.10(48)의 전체 설치판입니다. 첫 설치 안내, 차속 선택, 레트로오디오 스와이프·EQ, 카세트 오토리버스와 밝기 보정을 반영했습니다. 호스트와 에뮬레이터에서 확인했으며 실차 확인 전입니다.

**2026-12-23 · [1.20.8 변경 내역](releases/v1.20.8.md)**

N 계기판 1.20.8(61)과 내 앱 1.20.8(47)이 10밴드 설정을 공유합니다. 순정 AV 3밴드는 별도로 조절합니다. 카세트 데크 조명과 피크 눈금을 개선했습니다. 음원별 실제 효과는 실차 확인 전입니다.

**2026-12-23 · [1.20.7 변경 내역](releases/v1.20.7.md)**

N 계기판 1.20.7(60)에 카세트 미터와 앨범별 테이프 교체, 내 앱 1.20.7(46)에 내비 전체 밝기를 추가했습니다. 순정 설정이 기본입니다. 합성 음원과 모의 순정 서비스, 800×480 에뮬레이터에서 확인했습니다. 실제 음원별 파형, 조명 신호 방향, 광량과 재시동 복원은 실차 확인 전입니다. 최초 설치기는 v1.20.5입니다.

**2026-12-22 · [1.20.6 변경 내역](releases/v1.20.6.md)**

N 계기판 1.20.6(59)과 내 앱 1.20.6(45)입니다. 레트로오디오에 스킨 5종과 장면 8종을 넣었습니다. 타이어 온도는 빌드 번호로 조회를 막지 않습니다. 드래그와 서킷 공개 순위를 열면 연결 확인 주기와 관계없이 요청하며 기록 업로드에는 동의가 필요합니다. 호스트에서 모의 온도 응답·공유 중지와 공개 순위 조회를 시험했습니다. 실차는 미확인입니다.

**2026-12-22 · [1.20.5 변경 내역](releases/v1.20.5.md)**

N 계기판 1.20.5(58)와 내 앱 1.20.5(44)입니다. v1.20.4는 태그만 남겼습니다. 일반 수치·타이어 온도·제어 상태·경고등의 마지막 표시를 유지합니다. 실제 상태와 다를 수 있으며 계산에는 원래 수신 시각을 씁니다. 보이는 즐겨찾기에 따라 시작과 백그라운드 동작을 정하고 내 차 첫 실행 멈춤을 수정했습니다. N앰프는 설정을 복원하고 iPod·USB 목록을 보여 줍니다. 지원하는 한국형 JSN에서는 직접 끈 경우를 제외하고 타이어 온도가 기본으로 켜집니다. 호스트와 에뮬레이터에서 확인했으며 실차 재시작·오디오·장시간 동작은 추가 확인이 필요합니다.

**2026-12-22 · [1.20.3 변경 내역](releases/v1.20.3.md)**

N 계기판 1.20.3(56)에 N앰프(beta), 선택형 타이어 온도와 문 열림 표시를 추가했습니다. 여러 화면이 차량 데이터 수신 경로를 공유하고 필요한 시점에 자원을 불러옵니다. 불투명한 고정 배경은 16비트로 보관하며 홈 전환까지 그림을 유지합니다. N앰프는 화면에 보일 때 재생 신호를 시각화하기 위해 Android 오디오 녹음 권한을 사용합니다. 마이크를 열거나 소리를 저장·전송하지 않습니다. 호스트와 에뮬레이터에서 점검했으며 실차 성능, 오디오·iPod, 타이어 온도와 뒷바퀴 좌우 순서, 문·경고등 신호는 미확인입니다. 내 앱 1.20.3(42)은 버전만 변경했습니다.

**2026-12-20 · [1.20.2 변경 내역](releases/v1.20.2.md)**

N 계기판 1.20.2(55)는 서킷 화면에 와인딩과 같은 머리줄과 순위 패널(랩·섹터 탭, 내 순위, 상위 6명)을 넣고, N Drive의 서킷 순위를 와인딩·드래그와 같은 순위 창으로 엽니다. 순위 참여 동의는 한 번으로 서킷·와인딩·드래그에 모두 적용되고 공유 중지도 셋을 함께 멈춥니다. 전에는 와인딩·드래그에 등록하면 서킷 기록도 묻지 않고 보냈습니다. 계기판은 순위 화면을 연 동안에만 순위를 받습니다. 호스트 시험과 화면 렌더링만 확인했고 실차 확인 전입니다. 내 앱 1.20.2(41)는 버전만 변경했습니다.

**2026-12-20 · [1.20.1 변경 내역](releases/v1.20.1.md)**

N 계기판 1.20.1(54)은 서킷 순위(참여 시 서킷별 최고 랩·섹터, 차대번호는 서버 키 해시로만 보관), N Drive 랩 기록과 랩별 주행 기록, 직접 기록하는 내 코스(순환·구간), 옵티멀 랩, 블루투스 외부 GPS(시험)를 더했습니다. KIC 풀코스·상설, 인제, 태백의 섹터 경계를 바꿨습니다. 화면을 그리는 사이 들어온 값 때문에 ECO 숫자가 잠깐 비던 문제를 고쳤고, 업데이트로 생긴 화면은 상단 바에 한 번 추가되며 설정 → 화면에 25줄이 모두 보입니다. 호스트 시험만 했고 실차 확인 전입니다. 내 앱 1.20.1(40)은 버전만 변경했습니다.

**2026-12-20 · [1.20.0 변경 내역](releases/v1.20.0.md)**

N 계기판 1.20.0(53)은 국내 와인딩 코스 6곳(섹터, 전방 200 m 지도, 참여 동의 시 방향별 통과 횟수 순위), 가속 페달 기준 드래그 측정과 종목별 순위·변속 분석, ECO 화면(앱 실행 후 평균 대비 연비, 엔진 그래프), 앱 실행 시 택시 미터 시작을 더했습니다. 앱 업데이트를 받을 때 설치된 APK에서 바뀌지 않은 부분을 복사하고 바뀐 부분만 휴대폰으로 받습니다(1.19.8→1.19.9 기준 32 MB 대신 1.1 MB). 조립한 파일은 서명된 SHA-256으로 확인하고, 다르면 전체를 받습니다. 계기판에 뜨는 내비 알림을 끌면 닫히지 않고 옮겨지며 화면별로 위치를 기억합니다. 호스트 시험, 로컬 순위 서버, 실제 1.18.1·1.19.8·1.19.9 APK로 확인했고 실차 확인 전입니다. 순위는 서버에 `laps.php`가 있어야 합니다. 내 앱 1.20.0(39)은 버전만 변경했습니다.

**2026-12-20 · [1.19.9 변경 내역](releases/v1.19.9.md)**

N 계기판 1.19.9(52)는 주행 모드를 다음 값이 올 때까지 유지하고, 업데이트 뒤 플로팅 창을 다시 띄웁니다. 블루투스 패치 백업에 시간 제한을 두고, 끊긴 내비 패치가 남긴 "작업 중" 표시를 풀었습니다. 블루투스 진단 보내기를 더했습니다. 휴대폰 인터넷으로 전체를 보내거나 QR 최대 4장으로 보냅니다. 호스트 시험·QR 판독기·로컬 서버로 확인했고 실차 확인 전입니다. 내 앱 1.19.9(38)은 버전만 변경했습니다.

**2026-12-19 · [1.19.8 변경 내역](releases/v1.19.8.md)**

N 계기판 1.19.8(51)은 앱 업데이트 화면에서 받기 전에 서명된 업데이트 내용을 보여 주고, N Drive QR에 내비의 테더링 주소를 넣어 어느 대역의 휴대폰도 QR 한 번으로 내비를 찾게 했습니다. 안드로이드에서 테더링·Chrome·로컬 네트워크 허용 순서를 안내하고, 블루투스 패치는 데이터 백업이 실패하거나 멈춰도 계속합니다. 호스트 시험·에뮬레이터·QR 판독기로 확인했고 실차 확인 전입니다. 내 앱 1.19.8(37)은 버전만 변경했습니다.

**2026-12-19 · [1.19.7 변경 내역](releases/v1.19.7.md)**

N 계기판 1.19.7(50)에서 N Drive 실시간 계기 값을 순서를 기다리지 않는 전용 채널로 보내 패킷 손실 때 바늘이 멈췄다 몰아서 움직이던 지연을 없앴습니다(맥 모의 시험, 10% 손실에서 최대 0.94초 → 0.035초). 휴대폰 인터넷의 방화벽 설정을 펌웨어 빌드 번호와 관계없이 순정 도구가 있으면 쓰고, 블루투스 패치가 블루투스 응답을 기다리다 멈추지 않게 했습니다. 진단 기록에 인터넷 연결과 패치 작업 기록을 넣었습니다. 실차 확인 전입니다. 내 앱 1.19.7(36)은 버전만 변경했습니다.

**2026-12-19 · [1.19.6 변경 내역](releases/v1.19.6.md)**

N 계기판 1.19.6(49)에 차 안에서 만드는 블루투스 패치, 음악과 함께 나오는 NEMESIS 녹음 엔진음(음원팩은 요청 시 받기), 새 휴대폰 연결 화면과 N Drive의 순정 내비 검색을 넣었습니다. 시험 차량(250902)에서 순정 상태에서 패치 설치·원래대로·재설치와 재부팅 후 유지, 휴대폰 테더링 연결을 확인했습니다. 휴대폰 N Drive에서 순정 내비 검색(50건, 약 2.6초)을 확인했고, 음원팩 받기와 음악과 함께 나오는 녹음 엔진음은 운전자가 확인했습니다. 1.19.6 OTA 설치, 통화를 포함한 장시간 주행과 다른 펌웨어는 확인 전입니다. 내 앱 1.19.6(35)은 버전만 변경했습니다.

**2026-12-17 · [1.19.5 변경 내역](releases/v1.19.5.md)**

N 계기판 1.19.5(48)에 DF게이지, 길안내 카드와 업데이트 완료 화면의 다시 확인 버튼을 추가했습니다. 내 앱 1.19.5(34)는 버전만 변경했습니다. 화면 배치는 800×480 에뮬레이터에서 확인했으며 OTA 설치와 DF게이지 실주행 표시, 순정 내비와 길안내 대조는 실차 확인 전입니다.

**2026-12-17 · [1.19.4 변경 내역](releases/v1.19.4.md)**

계기판 1.19.4(47)과 내 앱 1.19.4(33). N Drive에서 N CUSTOM을 차에 적용하고, 레이서 게이지와 게이지·서킷 전체 화면을 넣었습니다. 같은 소스의 계기판으로 6MT 실차에서 N CUSTOM 피드백 읽기, 배기음 적용(0.3초 안에 확인), 확인 없는 ESC OFF 거절을 확인했습니다. OTA 설치와 DCT 차량은 실차 확인 전입니다.

**2026-12-17 · [1.19.3 변경 내역](releases/v1.19.3.md)**

계기판 1.19.3(46)과 내 앱 1.19.3(32). 앱 업데이트를 백그라운드에서 받고, 정차 확인 없이 시동만 켜져 있으면 설치합니다. 1.19.2 실차 시험에서 다운로드와 검증은 확인했으나 차가 서 있으면 설치 버튼이 켜지지 않아 고쳤습니다. 백그라운드 다운로드와 OTA 설치는 실차 확인 전입니다.

**2026-12-17 · [1.19.2 변경 내역](releases/v1.19.2.md)**

계기판 1.19.2(45)과 내 앱 1.19.2(31)을 함께 배포합니다. v1.19.0과 v1.19.1은 공개 전에 회수했습니다. 같은 소스의 시험 빌드로 실차에서 다음을 확인했습니다.

- 계기판 교체와 설정 유지, 시동을 껐다 켠 뒤 계기판만으로 선택한 휴대폰에 자동 연결과 업데이트 정보 확인
- iPhone(Safari)과 Android(Chrome) N Drive의 WebRTC 연결. 무작위 테더링 대역의 Android는 `where.php`로 찾음
- 차계부 누적 거리 자동 입력, 순정 내비 목적지 입력
- 계기판 QR로 N Drive 열기, 차량별 데이터 백업 등록·저장·복원

OTA 다운로드와 검증은 확인했고 설치는 정차 판정 문제로 막혔습니다(1.19.3에서 수정). GPS 랩 계측, 사양별 CUSTOM 피드백, 설정 복구, 태블릿 사용은 실차 확인 전입니다. [이전 릴리스](releases/v1.18.1.md)

### 지원 대상과 이전 버전 확인 기록

- 2026-12-10에 이전 빌드에서 내비 패치가 재부팅 후에도 유지되는 것을 실차에서 확인했습니다.

- 대상은 국내 벨로스터 N JSN의 `250902 / STD_H`, Android 4.2.2/API17, `tcc893x`입니다. 설치기는 실차의 `jsn_kr`, API17을 확인하고, 빌드가 `eng.vmadmin.20250902.081552`와 다르면 경고 후 설치합니다(1.11.5).
- **실차 확인:** GPS 택시 요금 지역(대전), 주행 모드 값 N/N CUSTOM/NORMAL(6/4/0)과 글자, 경고 채널 소리, F1 칸 바꾸기 저장, 네온 드라이브 화면과 나가기, 중립 위치. 11/25 태블릿(폰 설치 앱, OTG)으로 v25·v11 설치, ☆ 버튼 → 계기판과 N CUSTOM 보라색 동작 확인(차주). 1.11.0은 계기판 설정 → 정보에 '내 앱'의 USB 디버깅 ON/OFF를 넣었습니다. 설정 → 글꼴([글꼴 관리](FONTS.md))은 1.11.1부터 배포했고, 1.11.4에서 앱 포함 글꼴을 10종(Asta Sans·프리텐다드·나눔스퀘어 네오·부산단디고딕/명조/손글씨·이서윤체·나눔손글씨 펜/붓·서툰이야기)으로 바꿨습니다. 호스트 시험만 했습니다. amossu 루트는 차주가 확인했고 이 화면에서의 적용·재부팅 후 표시는 실차 미확인입니다.
- **미확인:** 1.11.0 실차 설치와 계기판의 USB 디버깅 버튼, 플로팅 창, 레이스·람다·타코 화면, 다운시프트 학습 목표, 백업 복원, SPORT/ECO 값, DCT 추정, ABS/TCS/ESC 실제 개입, 배기온·e-LSD. JSN에는 클러치 신호가 없습니다.
- Windows·맥·리눅스·안드로이드 설치기는 각각 두 앱을 포함합니다. [USB 업데이트](USB_UPDATE.md#한국어) 파일, Windows·맥용 USB 도구와 SHA-256 목록도 제공합니다.
- 무선 CarPlay·USB Wi-Fi·앱 자동 업데이트·HTTPS·SSH 터미널·시스템 DNS 미리보기와 앨범아트·SystemUI 실험은 2026-11-24에 저장소에서 삭제했습니다. 배포 APK에 들어간 적은 없습니다.
