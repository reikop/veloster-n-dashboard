# My Apps shortcuts and floating dashboard

[Documentation / 문서 안내](README.md) · [Status / 확인 범위](STATUS.md)

See [Language settings](LANGUAGES.md) for Korean/English selection. Button labels follow the chosen app language.

**English** | [한국어](QUICK_ENTRY_ko.md) | [Installation](INSTALL_EN.md)

My Apps offers an **optional edge button and persistent notification**. These use standard Android services/windows rather than vehicle-specific OEM menu hooks. They do not replace the factory home screen. “Generic entry” describes this design; it does **not** establish compatibility with every head unit or Android version.

Version 1.18.0 offers three edge button sizes. Restoration after a full power cycle remains unverified in the car. [Verification by version](STATUS.md)

## First installation — finish before disconnecting

1. Follow [Installation](INSTALL_EN.md). The guided installer opens My Apps after checking the installed APKs. If needed, open it explicitly:

   ```sh
   adb -s YOUR_DEVICE_SERIAL shell am start -n com.veloster.carplayhub/.HubActivity
   ```

2. Tap **바로가기 버튼 / Shortcut button** below the dashboard card in My Apps.
3. Select **Button + notification**, choose **Classic** (round gauge), **Wide** (with a Dashboard label) or **Mini**, then tap **Save**. It is OFF by default; APK installation alone does not enable it.
4. Return to the factory HOME screen. Tap the edge button for the dashboard or hold it for My Apps. With both updated apps, the Wide button shrinks to a small dial while the dashboard is open and expands when you leave. It fades after a few seconds and returns on touch. If ☆ was unlinked by its stock long-press settings, hold this button to reopen My Apps and turn ☆ on again.
5. Drag the small button to a free position; it snaps to the left/right edge and remembers its relative height. Verify it does not cover controls you need, including the actual reversing-camera display before regular use.
6. Only after you can reopen the apps using the screen should you disconnect the computer. During a subsequent normal shutdown/reboot while parked, check the edge button again. Installation is not fully accepted until this restart test passes on your head unit.

My Apps hides the edge button while you use its menus or USB update screen. The shortcut card shows the selected mode. If it reports an error, tap it for details. Check that the shortcut works on the factory home screen.

## Floating readings

Open **Settings → Floating** in N Dashboard. Selecting a preset turns the window on. Choose **Default** for four readings in a square, **Wide** for four in a row or **Mini** for a single compact capsule. The preview shows sample readings and the actual window dimensions in pixels.

Choose **Look → N style** for an N badge and blue instruments on Default, Wide and Mini. New setups start with this look. Existing saved looks are preserved. Round gauges keep their own appearance.

Select a set under **Readings**, or use the lower row that appears after you drag and release the window.

| Set | Four cells | One-cell Mini |
| --- | --- | --- |
| Custom | Saved or automatic readings | First reading |
| Drive | Speed, RPM, gear, boost | Speed |
| Temps | Oil, coolant, intake and outside temperatures | Oil temperature |
| Tyres | Front left, front right, rear left and rear right pressures | Four pressures in a 2×2 grid |

**Music only** was added after 1.18.0. Open **Settings → Floating → Presets → Music only**, or drag and release the window over another app and tap **Music only**. The player shows the title, artist, cover and source. Playback state, elapsed time, duration and the progress bar depend on what the source sends. Vehicle readings, gear and shift lights are hidden. Choose **1 cell** or **2 cells** under **Cells** to add instruments.

Drag and release the player to select **Small / Normal / Large / Extra large** or use **− / +** to step through the sizes. The player remembers its size separately. If you switched to the player from another layout in the floating menu, tap **My layout** to return to it.

| Music only · 150% | Drive · 100% |
| --- | --- |
| ![Music window with artwork, playback details and four sizes](images/float-player-en.png) | ![N style driving gauges with the readings menu](images/float-drive-en.png) |

Captured on an 800×480 emulator using a sample track and simulated readings. The top row shows the selected scale and actual window dimensions. Tap **×** to close just the controls. You can also resize the window with **− / +** under the preview in Settings.

Switching sets keeps your custom values. Selecting a value in **Edit custom readings** switches back to Custom. Enable the music strip to see the track and progress below the window. The Music layout includes cover art and playback information when the source supplies them. Tap the song at the bottom left of F1 to expand the artwork and progress bar.

- Tap the floating window to open the dashboard. Hold it to open My Apps.
- Drag the window and release it to show the controls for five seconds. Use **− / +** to resize, **Wide / Mini** to switch styles, and **My layout** to bring back the shape, cell count and size from before that switch.
- Each shape, cell count and size remembers its own position. Oversized windows scale down to fit the screen.
- For just a shortcut, leave the floating readings off and enable the edge button in My Apps.

## Other choices

- **알림만 / Notification only:** opens My Apps from the persistent Android notification, without an overlay. Use this only if your factory UI actually exposes the notification panel.
- **사용 안 함 / Off:** removes the shortcut service, button and notification, and disables future automatic shortcut restoration. Keep another working entry before selecting it.
- The notification also has **바로가기 끄기** (turn shortcut off). It has the same persistent OFF effect.

After explicitly enabling a mode, boot or app replacement requests restoration of the **shortcut only**. It does not automatically open the full My Apps or dashboard screen. Screen-off and keyguard hide the floating button; unlocking returns it. No wake lock, periodic boot polling, wireless activation or OEM menu change is used.

## If it does not appear

| Observation | Action |
| --- | --- |
| My Apps still shows OFF | Select a mode and Save; installation does not opt you in. |
| Overlay error shown, notification remains | The system denied or could not create the overlay. If notifications are accessible, use that entry. On systems offering “display over other apps,” check that permission. |
| Neither overlay nor notification is accessible | Keep ADB connected. The standard route is not usable on this UI; inspect the error and use a compatible launcher or the exact-build [optional OEM menu route](MENU_ENTRY.md). |
| Disappears after force-stop | Android can suppress startup for stopped apps. Reopen My Apps explicitly; its existing enabled setting is restored. Force-stop is not the OFF setting. |
| Disappears only after a full reboot | Reopen My Apps via ADB and confirm its saved mode. Record whether the service/notification appears. OEM boot/service restrictions remain a possible limit; do not reinstall repeatedly. |
| My Apps opens, but dashboard fails | Check the dashboard installation and OEM library compatibility separately. A working shortcut does not establish vehicle telemetry support. |

Diagnostic commands, while connected:

```sh
adb -s YOUR_DEVICE_SERIAL shell pm path com.veloster.carplayhub
adb -s YOUR_DEVICE_SERIAL shell dumpsys activity services com.veloster.carplayhub
adb -s YOUR_DEVICE_SERIAL shell am start -n com.veloster.carplayhub/.HubActivity
```

Share only relevant error text, model/software version and app version after removing device identifiers. Do not post full private captures. To disable, use the visible Quick entry OFF choice; do not clear app data, as it also removes app-list settings.
