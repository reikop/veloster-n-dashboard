# My Apps — launcher and head-unit shortcuts

[Documentation / 문서 안내](README.md) · [Status / 확인 범위](STATUS.md)

See [Language settings](LANGUAGES.md) for Korean/English selection. Button labels follow the chosen app language.

**English** | [한국어](MY_APPS_ko.md) | [Project](../README_en.md)

**My Apps (내 앱)** is a separate companion app for opening N Dashboard, other installed apps, and selected head-unit settings. It is not required for telemetry decoding, and it does not replace the factory home screen. The package is `com.veloster.carplayhub`. The historical package name does not mean that wireless CarPlay is implemented.

[Download the installer for both apps](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10) · [Installation guide](INSTALL_EN.md) · [Quick-entry setup](QUICK_ENTRY.md) · [Reopening after reboot](INSTALL_EN.md#after-reboot)

Installation hashes and reopening from the factory home screen were checked with v10. Shortcut recovery after a full power cycle still needs an in-car check for 1.18.1. [Verification by version](STATUS.md)

## My Apps home

![My Apps home with shortcuts](images/my-apps-en.png)

v1.20.15 keeps this layout. The screenshot shows the v1.20.11 home screen in an 800×480 Android emulator. The apps are examples. The emulator cannot read the car’s star key assignment. The v1.20.10 installer includes a navigation keyboard selector. Updating to v1.20.11 removes that control and preserves your existing factory keyboard settings.

- Tap **N Dashboard** on the left to launch it. The animated needle is decorative.
- The right side shows up to four apps per page. Change pages with the arrows. Use **Edit app list** to choose apps or **Add your favorite apps** if the list is empty.
- Open **Help** for shortcut recovery instructions. Use the upper left arrow to return from **System** or a tool.

## Equalizer

Open **EQ → Android mix** in My Apps. All five Retro Audio skins share the ten-band curve (31 Hz to 16 kHz, ±10 dB). Output starts off. Choose **Apply to mix** to enable it and **Turn off** to stop. In the development build, faders and presets take effect as you edit while enabled. You can still edit and save while off. Rebooting leaves the effect off.

Bluetooth, USB and iPod use their own playback sessions where available. **BT 5** means five confirmed output bands on the Bluetooth session. When fewer bands are available, nearby fader values are averaged, so opposite adjustments can cancel out. If a dedicated session cannot be identified or opened, the app tries the Android output mix (**MIX**). Factory AV tone controls remain separate. Audible effects on radio and other sources need in-car testing.

**Vehicle AV** changes factory bass, mid and treble immediately. **Restore initial** restores the values read when opening the panel. The controls are unavailable on AUX or when the values cannot be verified.

![My Apps with the ROCK preset selected and output off](images/my-apps-eq-en.png)

## Brightness

From v1.20.10 profiles use the factory 0–100 scale. Review your settings if the screen appears brighter after the update.

![My Apps factory settings and three brightness levels](images/my-apps-brightness-en.png)

Open **My Apps → Brightness**. This menu was added in v1.20.7. The screenshot shows an 800×480 emulator.

1. **Factory settings** is the default. Set each slider or tap − / + to choose a manual display level between 10 and 100. A higher device minimum takes precedence.
2. Select **Three brightness levels → Apply**. This switches the head unit to manual brightness across the factory map, home screen and other apps. It keeps working when you close My Apps, even with the dashboard and shortcut off. My Apps tries to resume control on boot.
3. Select **Factory settings** to return to the original mode and restore a valid previous manual level. The factory day and night adjustments remain intact. If you change the factory mode or manual level while the service runs, it yields on the next check.

| Profile | Default | When it applies |
| --- | ---: | --- |
| Daylight | 80 | Daytime with the daytime illumination signal |
| Day · lights on | 55 | Daytime with the nighttime illumination signal |
| Night | 30 | From sunset to the next sunrise regardless of the lights |

Daytime uses the head unit clock and monthly sunrise and sunset estimates for Seoul. No GPS or network access is needed. Local light conditions and exact times vary by date and location.

My Apps reads back the mode and level from the factory service. Actual panel output, lamp signal polarity and cold boot behavior still need an in-car check. If restore fails, select **Retry restore** or check **Settings → Display → Brightness** on the head unit. Restore factory settings before uninstalling My Apps.

## What each button does

| Label in the app | Function |
| --- | --- |
| **바로가기 버튼 — Shortcut button** | Choose button + notification, notification only, or off. The edge button (a small gauge) opens the dashboard on a tap and My Apps on a hold. OFF is the default; only an explicitly enabled shortcut is restored at boot. |
| **USB 업데이트 — USB update** | Checks the USB drive for an update. Installation requires both **Install** and **Install now**. |
| **별 버튼으로 계기판 열기 — Star key shortcut** | When on, a short press of the ☆ (user) button opens N Dashboard; turning it off restores the previous function. Opening the stock button settings with a long press unlinks it (shown in red as 연결 풀림/Unlinked); reopen My Apps by holding the shortcut button and turn it on again ([recovery](../INSTALL.md#star-unlinked)). Turn it off before removing My Apps. Not yet verified in the vehicle. |
| **N 계기판 — N Dashboard** | Opens the separately installed `com.veloster.dashboard` app. It does not depend on the old button inside the factory N Mode app. |
| **USB 디버깅 — USB debugging** | Displays the requested OEM USB mode and offers ON/OFF. ON requests debug mode; OFF requests normal USB mode and can disconnect ADB. This differs from the generic Android developer-setting toggle. |
| **엔지니어링 모드 — Engineering mode** | Opens the existing OEM engineering screen if it is installed and accessible. It does not add missing OEM menus. |
| **안드로이드 기본앱 — Android utilities** | Opens available settings, app management, storage, developer settings, and other accessible system apps. Availability depends on the head unit. |
| **블루투스 연결 설정 — Bluetooth settings** | Opens our Classic Bluetooth discovery/pairing panel using the installed Android stack. It is not an imported Android Settings app. |
| **강제 재시작 — Restart head unit** | Shows a confirmation dialog, then requests a head-unit restart if permission allows. It is not a factory reset. |
| **목록 편집 — Edit app list** | Selects which launchable installed apps appear in My Apps and saves the selection. Hiding an app does not uninstall it. |
| **연결 점검 — Connection checks** | Opens the legacy status/hotspot experiment page. This is not needed for normal dashboard use and does not provide wireless CarPlay. |
| **× — Close** | Closes My Apps and returns to the previous screen. |

## Open it without a computer

In N Dashboard, go to **Settings → About** and tap **Open My Apps** next to the version number. This works with both the edge shortcut and floating window turned off. Press Back on the My Apps home screen to return to About.

After [installation and first ADB launch](INSTALL_EN.md), select **Shortcut button → Button + notification → Save**. Return to HOME and hold the gauge button to reopen My Apps. Tap it briefly for N Dashboard. Drag the edge button to move it. See the [full quick-entry guide](QUICK_ENTRY.md).

The default is OFF. When enabled, My Apps requests restoration of the shortcut service after boot; it never automatically opens a full-screen app. It hides the floating button while the screen is off or keyguard is locked. Overlay denial keeps the notification fallback, but an OEM UI may also hide notification access. Force-stop and system policies can prevent restoration. Actual screen testing and a separate parked reboot check remain necessary.

A compatible launcher is another option. The research vehicle's separately modified OEM route was **HOME → All menus → page 2 → Information (정보) → My Apps (내 앱)**. The ordinary APK does not create that menu. If both the standard shortcuts and other launchers are inaccessible, the [optional OEM-menu procedure](MENU_ENTRY.md) is available only for matching originals. If no entry works, use the [ADB fallback](INSTALL_EN.md#after-reboot); the installed app does not need a PC cable once running.

## Customize the app list

1. Install the desired compatible app separately; My Apps is not an app store or downloader.
2. Open My Apps again. Launchable ordinary apps appear by default unless previously hidden.
3. Tap **목록 편집**, select or clear the app checkboxes, then tap **저장** (Save).
4. Tap the app name to launch it. The selection is stored locally and reused after relaunch.

![Choosing apps to show in My Apps](images/my-apps-editor-en.png)

Only enabled, exported activities that this app is allowed to launch are listed. Packages without a launchable activity may not appear. Available system apps can be selected through the editor; this does not grant them new permissions. The fixed dashboard/engineering shortcuts remain separate from the editable app list. Example applications in these previews are not bundled with the release.

## USB, Bluetooth, and restart

For USB, choose ON and then follow the [ADB connection checks](ADB.md). A displayed ON setting does not prove that the PC enumerated the head unit. This shortcut also requires My Apps to be installed and reachable already, so it is not the initial ADB entry method.

For Bluetooth, open **블루투스 연결 설정**, choose **주변 기기 검색** (Search nearby devices), select a device, and confirm pairing. The panel does not scan or pair automatically when opened. GPS/audio use still requires the relevant app and supported protocol. BLE scanning and XGPS160 data reception are not implemented here; pairing alone does not enable them.

For a restart, tap **강제 재시작** and then explicitly confirm **재시작**, or select **취소** (Cancel). Display, music, and PC connectivity are interrupted by a real restart; perform this action while parked. A permission error is possible on unsupported head units.

![Earlier v8 head-unit restart confirmation, PC preview](images/my-apps-v8-reboot-preview.png)

The **연결 점검** page retains hotspot test, credentials display, and settings-restore controls. Viewing status does not start the hotspot. Starting or restoring it requires an explicit action. Wi-Fi activation failed on the research vehicle; do not interpret this page or the `carplayhub` package name as a working wireless CarPlay feature.

## Earlier real vehicle screenshot

![Earlier My Apps build running on the actual head unit](images/my-apps-earlier-in-car.png)

This is an actual head-unit capture from **2026-10-20**, showing an earlier build. Its **새 N모드** label predates the separate **N 계기판** shortcut, and Bluetooth/restart controls had not yet been added to this screen. It illustrates the native appearance, not the current v10 feature set. This curated image contains no visible map, device addresses, or personal app list; the raw session logs are not published.

The v8 restart preview was prepared from the source available on 2026-10-25.
