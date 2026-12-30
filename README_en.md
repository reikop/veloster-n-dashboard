# Veloster N Dashboard

[한국어](README.md) | **English**

A standalone dashboard for the Veloster N factory head unit, with **My Apps** for opening your dashboard and installed apps. Korean and English included. Installs alongside factory N Mode.

**[Preview all 26 dashboards and follow the installation guide (Korean)](https://reikop.github.io/veloster-n-dashboard/)**

[Install](#install) · [Compatibility & status](docs/STATUS.md) · [Documentation](docs/README.md) · [Security & verification](SECURITY.md)

[![CI](https://github.com/reikop/veloster-n-dashboard/actions/workflows/ci.yml/badge.svg)](https://github.com/reikop/veloster-n-dashboard/actions/workflows/ci.yml) [![CodeQL](https://github.com/reikop/veloster-n-dashboard/actions/workflows/codeql.yml/badge.svg)](https://github.com/reikop/veloster-n-dashboard/actions/workflows/codeql.yml)

N Dashboard uses the Internet permission for its local Bluetooth PAN server and app updates. My Apps has no Internet permission. [Permissions and release verification](SECURITY.md)

## [v1.20.18-beta](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.18-beta) · Dashboard 80 · My Apps 59

On beta builds 70–79, open **Clock → Link status → App update** and check with beta enabled. The version still reads 1.20.18. Look for **Dashboard 80 and My Apps 59** in the [update notes](docs/releases/v1.20.18.md), then update.

- Fixed the beta check failing shortly after a new beta was released.
- **Every 5:5 button now opens the same screen chooser.** Tap 5:5, then Map to show the map. With the map open, do the same again to move it to the other side.
- Switching off the factory audio system or disconnecting the active source clears the old track, cover art and progress from the dashboard and floating music window. Paused tracks and listening history stay available.
- **My Apps → Brightness → Night** now goes down to 1. The default is still 30. Saved levels and any higher minimum required by the head unit are respected.

- **Clock → Help** has 24 steps across seven topics in Korean and English. Tap a step to highlight the control on the example screen. Tap the picture to enlarge it and tap again to return.
- **Clock → 5:5** lets you pick a side and a dashboard or the map. Map is at the bottom right. The pinned **5:5** shortcut on the driving screen opens the same chooser. Tap it again to close.
- In **Clock → Edit favourites**, tap tiles to change their stars and tap Done. Tap a gauge, a graph or a small reading in F1 or Race to edit it. For tyre pressures in the 12-cell grid, tap the label.

![Choosing the map in 5:5 with Help open, shown in the emulator](docs/images/screens/en/beta77/guide.png)


- Tap **ECO → 12V** to see charge, voltage range and weekly trends. Use the **12V** button at the bottom in 5:5. Star ECO to keep collecting data on other screens.
- **Records** opens trips, acceleration comparisons and signal status. Automatic acceleration capture starts off. Records stay on the head unit. Open an exported trip CSV in the dashboard’s bundled **N Drive → 차계부 → 운행 · 12V**. This beta leaves the hosted website unchanged.
- Open **Clock → 5:5 → Layouts**. Tap a saved thumbnail to open it, or a pencil or suggested pair to edit. Under **Design → Gauges**, select Full or 5:5 and tap a gauge. Choose the reading, style and theme on the right. Tap Swap cells, a second cell and Apply. Use **Graphs** and **Pages** to preview traces and change the two sides. To share, export a `.vnlook` file, put it in `vndashboard/looks/` on the head unit or USB drive and preview it with **Import**.
- **My Apps → Equalizer → Android mix** adds four user slots, undo, and copy/paste for 10-band curves.

### Choosing dashboards and the map in 5:5

**Dashboard build 75** centres the pinned 5:5 icon alongside the other top bar buttons. The filled pane marks the map side. An underline shows when the split is active.

**Dashboard build 74 supports all 27 screens in 5:5.** F1, Graphs, Performance, Records, HUD, Warp, Drag and Circuit now fit alongside the map or another dashboard. There are 351 different pairs of dashboards.

Build 72 added dedicated 5:5 panels for all nine Retro styles. Tap the right half of the Retro pane for the next style or the left half for the previous one. Full-screen designs are unchanged.

Tap the **clock or nine dots** to see all 27 screens. Tap a tile to open it. Starred screens stay on the top bar.

In [stable v1.20.16](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.16) or v1.20.17-beta, open the phone icon → App update → 베타 끔 → 베타 켜기 and install **베타 버전 1.20.18**. After updating, use the nine dots → Link status → App update. The beta has 27 screens and stable has 26. [Changes and cumulative notes in Korean](docs/releases/v1.20.18.md)

![N Cockpit and Blaupunkt Bremen running side by side in the emulator with simulated inputs](docs/images/dual-dash-12018_en.png)

<details>
<summary>All screens and 5:5 in build 74 · simulated drive in the emulator</summary>

| All screens from the clock | Manage screens and favourites |
| --- | --- |
| ![All screens from the clock](docs/images/screens/en/beta74/all.png) | ![Manage screens and favourites](docs/images/screens/en/beta74/favourites.png) |

![5:5 screen picker](docs/images/screens/en/beta74/picker.png)

| F1 and Graphs | Performance and Records |
| --- | --- |
| ![F1 and Graphs](docs/images/screens/en/beta74/f1-graphs.png) | ![Performance and Records](docs/images/screens/en/beta74/performance-records.png) |
| HUD and Warp | Drag and Circuit |
| ![HUD and Warp](docs/images/screens/en/beta74/hud-warp.png) | ![Drag and Circuit](docs/images/screens/en/beta74/drag-circuit.png) |

</details>

<details>
<summary>View all nine Retro styles in 5:5 with simulated driving data</summary>

| Map on the left | Map on the right |
| --- | --- |
| 1. Twin pods<br>![Twin pods 5:5](docs/images/screens/en/22-retro-half-1.png) | 2. Green arcs<br>![Green arcs 5:5](docs/images/screens/en/22-retro-half-2.png) |
| 3. Curved tach<br>![Curved tach 5:5](docs/images/screens/en/22-retro-half-3.png) | 4. LED matrix<br>![LED matrix 5:5](docs/images/screens/en/22-retro-half-4.png) |
| 5. Rainbow<br>![Rainbow 5:5](docs/images/screens/en/22-retro-half-5.png) | 6. Perspective road<br>![Perspective road 5:5](docs/images/screens/en/22-retro-half-6.png) |
| 7. Amber triple<br>![Amber triple 5:5](docs/images/screens/en/22-retro-half-7.png) | 8. Twin circles<br>![Twin circles 5:5](docs/images/screens/en/22-retro-half-8.png) |
| 9. VFD<br>![VFD 5:5](docs/images/screens/en/22-retro-half-9.png) |  |

</details>

## v1.20.16 · Optional beta updates

[Car update](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.16) · [v1.20.16 notes (Korean)](docs/releases/v1.20.16.md) · [Installers and USB tools](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10) · [v1.20.15](docs/releases/v1.20.15.md) · [v1.20.14](docs/releases/v1.20.14.md) · [v1.20.13](docs/releases/v1.20.13.md) · [v1.20.12](docs/releases/v1.20.12.md) · [v1.20.11](docs/releases/v1.20.11.md) · [v1.20.10 notes (Korean)](docs/releases/v1.20.10.md) · [v1.20.8](docs/releases/v1.20.8.md) · [v1.20.7](docs/releases/v1.20.7.md) · [v1.20.6 notes (Korean)](docs/releases/v1.20.6.md) · [v1.20.5 notes (Korean)](docs/releases/v1.20.5.md) · [v1.20.3 notes (Korean)](docs/releases/v1.20.3.md) · [v1.20.2 notes (Korean)](docs/releases/v1.20.2.md) · [v1.20.1 notes (Korean)](docs/releases/v1.20.1.md) · [v1.20.0 notes (Korean)](docs/releases/v1.20.0.md) · [v1.19.9 notes (Korean)](docs/releases/v1.19.9.md) · [v1.19.8 notes (Korean)](docs/releases/v1.19.8.md) · [v1.19.7 notes (Korean)](docs/releases/v1.19.7.md) · [v1.19.6 notes (Korean)](docs/releases/v1.19.6.md) · [v1.19.5 notes](docs/releases/v1.19.5.md) · [v1.19.4 notes](docs/releases/v1.19.4.md) · [Full v1.19.2 notes (Korean)](docs/releases/v1.19.2.md) · [All 26 screens](#screens) · [USB update](docs/USB_UPDATE.md#english)

**Beta updates are off by default.** After installing v1.20.16, open the phone icon → App update (앱 업데이트) → 베타 끔 → 베타 켜기. The Korean OTA panel will check for newer prereleases as well as stable updates. Installation still requires a tap. Turn it off with 베타 켬 → 베타 끄기 to wait for a newer stable release. This does not downgrade installed apps. The additional signed index uses phone data. The new gauges are separate beta features.

![OTA channel control in the Korean car panel](docs/images/ota-channel.png)

**Rear view** · Tap the mirror to the left of the screen list in the dashboard header to open a small rear view in the lower right, even while driving. The window stays open when you start moving or change forward gears. It needs no speed, neutral or parking brake signal.

Tap the mirror to cycle through small, medium and large. Drag the video to move it. Tap the video, × or Back to close it. The window closes when a factory camera view takes over, including in reverse, or you leave the dashboard. Tap the mirror to reopen it. The preview and parking lines stay on the head unit. Video is never stored or sent. Operation while driving has not yet been verified in a vehicle.

For **faster maps**, park and choose **Settings → Navigation → Update patch** or install the navigation patch for the first time. The OTA alone leaves navigation unchanged. Patch v4 shortens the full-screen map delay on compatible units, preserving 3D quality. CPU usage can increase. Other units retain stock timing. Restore factory removes the entire patch, including turn guidance.

![Example of navigation patch v4](docs/images/screens/en/map-patch.png)

Taxi resumes when restarted in **under one hour**. Meters respond faster across seven cassette decks and six [Car Audio receivers](docs/CAR_AUDIO.md#english). Cassette mixes effects with music and handles Bluetooth album covers that arrive after the track name.

**New users** can install both apps with one [v1.20.10 installer](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10). The dashboard walks you through the Bluetooth patch, phone tethering and OTA updates. After setup, or if you already have v1.19.3 or later, get v1.20.16 under **Phone icon → Settings → App update**. From v1.20.0 the dashboard requests changed sections first and falls back to a full download if necessary. Mobile data charges may apply.

Choose a paired device under **Phone icon → Settings** to enable automatic connection at ignition and recovery. The panel shows estimated app internet usage for this connection and lets you disable automatic connection. The factory Bluetooth has PAN switched off; the same panel offers a Bluetooth patch made on the car from its own factory Bluetooth, removable at any time. [Setup and updates](pan/README.md#english)

Scan the **N Drive QR** under the phone icon and add N Drive to the home screen. The five Korean-language tabs offer destination search, nine gauge layouts, circuits, a logbook with on-device fuel receipt recognition and encrypted record backups.

[iPhone and Android guide](webapp/README.md#english). When the phone tethers the head unit, N Drive finds it on its own over a WebRTC data channel; Android Chrome asks once for local network access. When an Android phone picks a random tethering range, the dashboard reports its private address so N Drive can find it ([what is sent](SECURITY.md)). The optional backup is encrypted per car with a key the head unit derives from the VIN and a private seed; no sign-up is needed.

![Tablet preview showing position, lap times and N CUSTOM at Inje Speedium](docs/images/nweb-laps.png)

**서킷** shows position on six circuits, five recent laps, session best and sector splits. Tap the map to see up to 200 m ahead, or the lateral G row to compare each bend with the previous lap.

| Forward view | Peak lateral G by bend | Overview |
| --- | --- | --- |
| ![Forward view](docs/images/nweb-approach.png) | ![Bend comparison](docs/images/nweb-corner.png) | ![Web instruments](docs/images/nweb-gauges.png) |

The [N CUSTOM panel](docs/images/nweb-custom.png) compares reported values with editable presets across nine equipment-dependent options. N Drive can apply a preset to the car, one item at a time. [Usage and limits](webapp/README.md#english) · [Download interactive preview](https://github.com/reikop/veloster-n-dashboard/releases/download/v1.20.10/vn-web-preview.html) · [Download the Korean receipt reader](https://github.com/reikop/veloster-n-dashboard/releases/download/v1.20.10/vn-receipt-ko.html)

The Korean taxi meter has a revised face, controls and a vacant, reserved and off-duty sign. The retro VFD now centres its missing-gear indicator.

| Music only | My Car · Racetrack |
| --- | --- |
| ![Music player and size controls](docs/images/float-player-en.png) | ![Veloster N on the outdoor track](docs/images/screens/en/21-car3d.png) |

| 12 F1 wheel layouts | My Apps |
| --- | --- |
| ![N Carbon and the team wheel picker](docs/images/f1-wheels-en.png) | ![Dashboard shortcut and favourite apps](docs/images/my-apps-en.png) |
| Tap the logo to choose a wheel. Tap a small instrument to change its reading. | Open the dashboard on the left. Pick an app or a tool on the right. [Edit app list](docs/images/my-apps-editor-en.png) |

### System display brightness

![Factory settings and three brightness levels in My Apps](docs/images/my-apps-brightness-en.png)

In **My Apps → Brightness**, set Daylight (default 80) and Day · lights on (default 55) from 10 to 100, and Night (default 30) from 1 to 100. My Apps builds through 57 have a night minimum of 10. A higher minimum set by the head unit takes precedence. Factory settings remain the default. **Three brightness levels → Apply** switches the head unit to manual brightness for all screens, including the map and home screen, even after closing My Apps. Choose **Factory settings** to restore the original mode.

The head unit clock and monthly sunrise and sunset estimates for Seoul determine night hours. The illumination signal selects the daytime level. No GPS or network access is needed. Lamp polarity and cold boot behavior still need in-car verification. [How it works and how to restore the original mode](docs/MY_APPS.md#brightness)

These screenshots come from an emulator with simulated driving and music data.

- **N APEX** groups data by Corner, Engine and Tyres. **Drag** plots speed, rpm and gear changes over the first 12 seconds of a run.
- **My Car** cycles through six camera angles in Auto. Retro has nine interiors including VFD, and Cassette matches the tape colour to the album cover.
- **Floating gauges** over other apps and **navigation guidance** inside the dashboard can each be moved. [Floating window and shortcut setup](docs/QUICK_ENTRY.md)

<details>
<summary>See an earlier version in the owner's car</summary>

<img src="docs/images/dashboard-overview-in-car.jpg" alt="N Dashboard overview on the Korean Veloster N factory head unit" width="480">

Owner-provided in-car photo. Missing readings display a dash. Location/camera metadata has been removed; image pixels are unchanged.

</details>

## Features

| N Dashboard | My Apps |
| --- | --- |
| 27 beta screens with entry animations, N APEX, 12 F1 wheels and nine Retro interiors | Dashboard tile, four apps per page and an editable list |
| 3D My Car, five Korean plate styles, automatic camera and lap timer for six Korean tracks | Default apps, tools, Bluetooth pairing and connection checks |
| Editable gauges and graphs, 20 themes, favourites, screen order and drive-mode switching | Classic, Wide and Mini edge buttons and notification shortcut |
| RPM, temperatures, TPMS, TCS/ESC/ABS, floating instruments, navigation and media controls | Star button status and USB update |
| Korean and Japanese fares, best runs, engine sound, shift alert, speed chime, settings backup and [fonts](docs/FONTS.md) | Language choice, engineering mode, USB debugging and restart confirmation |

Floating window, settings backup, records room, themes, screen list, race/Λ/tacho screens, sounds, regional taxi fares and the owner installers are adapted from the i30 PD port [sung9155/i30-pd-dashboard](https://github.com/sung9155/i30-pd-dashboard) (MIT). Owner install guide: [INSTALL.md](INSTALL.md).

Special thanks to Threads [@trigger.1997](https://www.threads.com/@trigger.1997).

On supported vehicles, the dashboard requests tyre temperatures by default from the body control module (BCM). Missing and invalid readings stay unknown. Bluetooth album-art reception, exhaust temperature and e-LSD remain unresolved. Wireless CarPlay is unavailable. Installation always needs confirmation. [Full limitations](docs/LIMITATIONS.md)

## Screens

> **Top bar and 5:5 in v1.20.18 beta** · The release instructions and screenshots below describe v1.20.16.
>
> Tap the nine dots or clock to see all screens. Use Edit favourites to change stars. The button at the bottom of Help switches between the 12-hour and 24-hour clock.
>
> In **All screens → Settings → Screens → Top bar**, check any combination of Rear view, Home, Link status, Settings and **5:5**. Use the arrows to change their order. The first item appears on the left. Tap the clock to reach unpinned actions, even if you uncheck them all. Rear view and Home are the defaults. Existing selections keep their order.
>
> Open **Link status** to check tethering and app updates. Tap **5:5** in the clock menu or pinned to the driving screen, then select a side and Map. The full screen button in the chooser expands one side. The map stays on the same side when you change dashboards using tabs, All screens or a drive mode.
>
> **Eight new 5:5 layouts** · Set the skin and shift target under the F1 wheel. In Graphs, select 1 or 5 minutes and tap a graph to change its signal. Performance shows pedals and G forces. Tap a time in Records to see saved runs. HUD shows a horizon and Warp shows a G radar. Tap Arm in Drag. In Circuit, tap below the map for the lap timer or winding road rankings.
>
> **5:5** · Tap the nine dots → **5:5**. The current dashboard fills one side. Tap a name in the top bar to pick from 27 dashboards and the map. Tap the centre arrows to swap sides. All screens replaces the highlighted side. Choosing the other visible dashboard moves the highlight to it.
>
> Tap a screen name at the top and choose Left full screen or Right full screen. Back returns to the highlighted dashboard. Two audio screens share one playback source. The pair does not reopen automatically on a fresh launch.
>
> In full-screen **DF Gauge**, tap once, then tap **5:5** at the top left. One dial fills the centre, two stack vertically and three put the first dial above the other two. **G circle** shows combined G, speed, gear and pedal inputs below the circle.
>
> In **My Car**, tap **5:5** next to Back. Drag to rotate or pinch to zoom. Pressure and temperature appear below the 3D view for each tyre. In **Neon Drive**, tap the screen and then **5:5** on the right. The split view follows your HUD and gear settings. Return to full screen to adjust settings or edit the layout.
>
> In **Retro**, tap the left or right half of the instrument pane to cycle through nine styles. All six **Car Audio** receivers have a dedicated 5:5 faceplate. Swipe, tap the current tab again or press 1–6 to switch receivers. Tap the upper display to change mode or hold it to change illumination. Full and split views share settings.
>
> In **Car Audio 5:5**, use the arrows and ▶/Ⅱ for playback. On McIntosh, tap the left, center or right of the right knob. Use the left knob for volume, or the up and down keys on Kenwood. On NIGHTWAVE, tap the lower track display to turn the analyzer off or on.
>
> In **Gauges**, choose two dials and four tiles, four dials and two tiles, or a 3×4 grid. Readings are shared with the full screen. Six-slot face styles are saved separately for split view. Tap a slot to edit it. The **Korean Taxi** meter shows the horse between distance and speed below the fare. In **ECO**, use the bottom tabs to compare the last two minutes of efficiency against your trip average, see fuel flow, or check trip costs.
>
> **Cassette** supports the original deck and six additional models. **Retro Audio** supports Winamp, Jet-Audio, RealPlayer, Windows Media Player and GOM Player. Swipe horizontally on the instrument side or tap the cassette window or player title bar. The selected skin stays active after you close 5:5.
>
> In **Race**, tap speed for music controls. In **N APEX**, select drive, temperatures or tyres along the bottom. Tap the centre of **N Cockpit** to switch between Road, Navi and GT3. Live factory map rendering still needs in-car testing.
>
> In **Manage screens**, tap a name or star to change both the favourite and its pinned tab. Use the arrows to reorder screens. Previously hidden screens appear under Other screens. With no favourites, the app opens All screens at startup. **Theme** sets the highlight colour. Tap the **Floating** preview to drag the window at actual size. Preview positions are temporary. **Fonts** shows 12 families per page with category filters. For six or more pages, tap the page number to jump to a range.

Version 1.20.16 includes 26 screens. Use the tabs for favourites and the nine-dot button for the full list. Choose their order, visibility and favourites in **Settings → Screens**.

Only visible favourites above the line can open at startup or on a drive mode change. If all favourites are hidden, the full list opens. Screens below the line run when you choose them from the list. Switching screens or leaving the dashboard clears their temporary readings. Saved settings and personal records stay intact.

Open the full list and choose **Style → 23 DF Gauge**. It opens [full screen](docs/images/screens/en/24-racer.png) on black. Tap once to add or remove dials (one to three) or leave full screen. Tap a dial to [preview its settings](docs/images/screens/en/24-racer-editor.png). The model, lighting and ceremony apply to all dials. Choose each scale separately. Lighting follows the head unit by default. The turbo dial shows calculated positive boost only.

The dashboard and floating window keep the last valid reading after a minute without an update. It may differ from the current vehicle state. Invalid signals and connection resets clear the reading. Tyre temperatures stay visible after 30 seconds. TCS, ESC, ABS and warning lamps retain their last state after two seconds. Live measurements use their own time limits. We also fixed My Car getting stuck on the loading screen at startup.

The 26 screens use an 800×480 Android emulator and the host renderer. The mirror button and navigation patch panel are unchanged from the v1.20.13 captures. Driving, music and patch status are simulated. My Apps retains its v1.20.11 layout.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/01-overview.png" alt="Overview" width="100%"><br><b>1. Overview</b> · Every value at a glance</td><td width="50%" valign="top"><img src="docs/images/screens/en/02-f1.png" alt="F1" width="100%"><br><b>2. F1</b> · McLaren layout · tap the logo to pick a wheel</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/03-gauges.png" alt="Gauges" width="100%"><br><b>3. Gauges</b> · Your chosen gauges</td><td width="50%" valign="top"><img src="docs/images/screens/en/04-graphs.png" alt="Graphs" width="100%"><br><b>4. Graphs</b> · Values over time</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/05-performance.png" alt="Performance" width="100%"><br><b>5. Performance</b> · N Performance screen</td><td width="50%" valign="top"><img src="docs/images/screens/en/06-taxi.png" alt="Taxi" width="100%"><br><b>6. Taxi</b> · The horse on the Korean meter gallops with vehicle speed. Switch to the <a href="docs/images/screens/en/06-taxi-jp.png">Japanese meter</a> at any time. Both fares keep running.</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/07-records.png" alt="Records" width="100%"><br><b>7. Records</b> · Acceleration runs and peaks</td><td width="50%" valign="top"><img src="docs/images/screens/en/08-race.png" alt="Race" width="100%"><br><b>8. Race</b> · Shift lights · tyres · G-ball</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/09-lambda.png" alt="Lambda" width="100%"><br><b>9. Lambda</b> · Λ rpm and speed</td><td width="50%" valign="top"><img src="docs/images/screens/en/10-tacho.png" alt="Tacho" width="100%"><br><b>10. Tacho</b> · Round rpm · downshift</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/11-neon.png" alt="Neon Drive" width="100%"><br><b>11. Neon Drive</b> · Pixel-art drive screen</td><td width="50%" valign="top"><img src="docs/images/screens/en/12-night.png" alt="Night" width="100%"><br><b>12. Night</b> · Night minimal</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/14-hud.png" alt="HUD" width="100%"><br><b>13. HUD</b> · Fighter HUD</td><td width="50%" valign="top"><img src="docs/images/screens/en/15-gcircle.png" alt="G circle" width="100%"><br><b>14. G circle</b> · Friction circle · G trail</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/16-warp.png" alt="Warp" width="100%"><br><b>15. Warp</b> · Starship warp</td><td width="50%" valign="top"><img src="docs/images/screens/en/17-drag.png" alt="Drag" width="100%"><br><b>16. Drag</b> · Starting lights, 0–100 km/h, rpm and shift times</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/18-cassette.png" alt="Cassette" width="100%"><br><b>17. Cassette</b> · Seven decks, album art and transport sounds</td><td width="50%" valign="top"><img src="docs/images/screens/en/19-show.png" alt="Show" width="100%"><br><b>18. Show</b> · Powerband · boost · G circle</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/20-circuit.png" alt="Circuit" width="100%"><br><b>19. Circuit</b> · Circuit map · lap times</td><td width="50%" valign="top"><img src="docs/images/screens/en/21-car3d.png" alt="My Car" width="100%"><br><b>20. My Car</b> · 3D model with live lamps and steering</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/21-car3d-doors.png" alt="My Car" width="100%"><br><b>20. My Car</b> · doors and bonnet open (test buttons)</td><td width="50%" valign="top"><img src="docs/images/screens/en/21-car3d-hatch.png" alt="My Car" width="100%"><br><b>20. My Car</b> · right doors and hatch open (test buttons)</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/22-retro-1.png" alt="Twin pods" width="100%"><br><b>21. Retro</b> · Twin pods (tap right for the next style, left for the previous)</td><td width="50%" valign="top"><img src="docs/images/screens/en/22-retro-2.png" alt="Green arcs" width="100%"><br><b>21. Retro</b> · Green arcs</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/22-retro-3.png" alt="Curved tach" width="100%"><br><b>21. Retro</b> · Curved tach</td><td width="50%" valign="top"><img src="docs/images/screens/en/22-retro-4.png" alt="LED matrix" width="100%"><br><b>21. Retro</b> · LED matrix</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/22-retro-5.png" alt="Rainbow" width="100%"><br><b>21. Retro</b> · Rainbow</td><td width="50%" valign="top"><img src="docs/images/screens/en/22-retro-6.png" alt="Perspective road" width="100%"><br><b>21. Retro</b> · Perspective road</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/22-retro-7.png" alt="Amber triple" width="100%"><br><b>21. Retro</b> · Amber triple</td><td width="50%" valign="top"><img src="docs/images/screens/en/22-retro-8.png" alt="Twin circles" width="100%"><br><b>21. Retro</b> · Twin circles</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/22-retro-9.png" alt="VFD" width="100%"><br><b>21. Retro</b> · VFD (tap left from the first style)</td><td width="50%" valign="top"><img src="docs/images/screens/en/23-apex-corner.png" alt="N APEX · Corner" width="100%"><br><b>22. N APEX</b> · Corner</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/23-apex-engine.png" alt="N APEX · Engine" width="100%"><br><b>22. N APEX</b> · Engine</td><td width="50%" valign="top"><img src="docs/images/screens/en/23-apex-tyres.png" alt="N APEX · Tyres" width="100%"><br><b>22. N APEX</b> · Tyres</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/24-racer.png" alt="DF Gauge" width="100%"><br><b>23. DF Gauge</b> · One to three full-screen dials</td><td width="50%" valign="top"><img src="docs/images/screens/en/24-racer-editor.png" alt="DF Gauge" width="100%"><br><b>23. DF Gauge</b> · Style, lighting and ceremony</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/25-eco.png" alt="ECO" width="100%"><br><b>24. ECO</b> · Relative economy and trip fuel cost</td><td width="50%" valign="top"><img src="docs/images/screens/en/26-namp.png" alt="Retro Audio" width="100%"><br><b>25. Retro Audio</b> · Spectrum, playlist and ten-band EQ</td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/car-audio/night-en.png" alt="Car Audio" width="100%"><br><b>26. Car Audio</b> · Six decks, 39 display modes and factory volume control</td><td width="50%" valign="top"><img src="docs/images/car-audio/menu-en.png" alt="Screen list with Car Audio selected" width="100%"><br><b>Screen list · Audio group</b></td></tr>
</table>

Two-digit screen numbers stay the same when you reorder the list. **Performance** pairs a tachometer with a speedometer. **Night** shows engine speed as a dim arc around the speed readout. **Retro** pairs nine digital clusters with period interiors, from walnut and brass to smoked glass. Tap the right half for the next style or the left half for the previous one.

### 27. N Cockpit

Open the screen list → Style → N Cockpit. Tap the centre to cycle through **Road → Navi → GT3**. Tap the bottom row in Road or Navi to switch between engine readings and tyre temperatures and pressures. Both choices are saved. The clock stays in the shared header.

Navi draws a perspective view of the road data from patched factory navigation. The pointer leans up to 5° into nearby bends. Without road data the view waits. Turns, recommended lanes and arrival data follow guidance settings and available messages. GT3 shows the active Circuit session, or acceleration and steering angle without lap records. The left gauge shows throttle unless the low-fuel warning is active. Remaining litres are unavailable on the tested input path.

The beta queries tyre temperatures independently of pressure. The first two retries follow a 30-second delay, then 120 seconds. These captures use simulated input on an 800×480 emulator.

<table>
<tr><td width="50%"><img src="docs/images/screens/en/28-cockpit-road.png" alt="Road" width="100%"><br><b>27. Road</b></td><td width="50%"><img src="docs/images/screens/en/28-cockpit-nav.png" alt="Navi" width="100%"><br><b>27. Navi</b></td></tr>
<tr><td width="50%"><img src="docs/images/screens/en/28-cockpit-tyre.png" alt="Tyres" width="100%"><br><b>27. Tyres</b></td><td width="50%"><img src="docs/images/screens/en/28-cockpit-gt3.png" alt="GT3" width="100%"><br><b>27. GT3</b></td></tr>
</table>

### Sound settings

> The following sound features were introduced in the v1.20.17 beta.

Open **Settings → Sound → Engine sound** to enable sound and choose a voice. The 12 voices are built in. The old recording pack is no longer used. Your on/off setting and volume carry over. The default is the 1.6 Turbo I4 with stock exhaust. Eleven voices offer four exhaust choices. **Quiet stock+** has its own exhaust. Tap **Preview engine** to hear simulated acceleration and shifts even with engine sound off. Tap again or leave the Engine sound and Tuning tabs to stop.

**Tuning** adjusts engine mix, pops, turbo, RPM lead, limiter, shift crack, downshift burble and bass. Tap a value to reset it. Only controls supported by the selected engine are active.

Under **Tuning → Speakers**, tap **Preview engine** to compare the three settings. The app remembers your selection. **Reset tuning** restores the default route.

- **Default** plays the engine and exhaust together on the normal route.
- **Rear** requests the rear speakers for both sounds.
- **Split** mixes engine and turbo sounds into the selected music source at your **Engine volume** setting and requests the rear speakers for exhaust resonance, pops and shift cracks. The engine follows the music speakers, so you may also hear it in the rear. Quiet stock+ adds a separate inline-four sound in sync with its exhaust loops.

Split needs a shareable music output, such as Bluetooth, USB, internal music, iPod, DMB or Android Auto. If the output is unavailable, including on radio or CarPlay, the screen indicates that both sounds use the rear route. Split resumes when a supported source becomes available. The app leaves your source, volume and fader settings unchanged. If the head unit rejects the rear request, engine sound stops and a message appears. Rear placement and uninterrupted music playback still need in-car testing. Select **Default** if the sound is silent or exhaust plays in front.

**Tuning → RPM lead** anticipates pitch changes during acceleration and deceleration. The default is 120 ms. Adjust it in 10 ms steps from 0 to 150 ms. Set it to 0 to turn prediction off. A steady RPM or a gear change clears the previous trend. The RPM display and shift beep still use measured RPM.

Under **Settings → Sound → Shift & chime**, enable **Shift beep** (off by default). **Follow F1** uses the shift light threshold. Tap the **Beep RPM** number to choose 3,000–6,700 RPM, or use **− / +** for 100 RPM steps. Either change selects **Manual** and saves the beep threshold separately. The shift lights keep their own setting. Tap **Follow F1** to link them again. While moving in gears 1–5, the beep sounds once when RPM reaches the threshold, with at least 1.5 seconds between alerts.

Beep volume ranges from 0 to 300% and defaults to 70%. Downshift tones are off by default. Select the screens where they should play after a confirmed drop of one, two or three gears. Adjust the speed chime in 5 km/h steps from 50 to 250 km/h. Tap the speed to switch between off and 105 km/h.

### F1 wheels and instrument editing

On **F1**, tap the **logo or team name** at the bottom centre to choose between N Carbon and 11 designs inspired by the 2026 F1 teams. The app remembers your wheel. The gear indicator moves with the layout. The 15 shift lights fill from green through red to blue. Use the upper **− / +** buttons to adjust the shift target in 100 rpm steps. The lower side buttons skip tracks. Tap the song at bottom left to expand the cover art and progress bar.

Every wheel has a different instrument layout and default readings. Ferrari groups three engine temperatures, Mercedes pairs power and torque with battery data, Williams shows all four tyre pressures and Alpine plots G forces alongside steering angle. Red Bull’s TO TARGET shows the rpm remaining to the selected threshold. These are original layouts designed around the available vehicle data. Power, torque and boost are calculated. [F1 with music expanded](docs/images/f1-media-en.png)

**Tap a field** on F1, a gauge or a graph to edit it. Choose a category on the left, compare live readings and tap the one you want. Each wheel remembers its own fields, including when the music panel is open. **Back to the default** restores just that field. Gauges also offer live dial, bar and number previews, slot swapping and a separate confirmation before resetting the full layout.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/gauge-reading-en.png" alt="Compare live readings" width="100%"><br>Compare live readings</td><td width="50%" valign="top"><img src="docs/images/gauge-style-en.png" alt="Dial, bar and number previews" width="100%"><br>Dial, bar and number previews</td></tr>
</table>

### Drag starts and timing

When you open **Drag**, the pairs of lamps light up in order from top to bottom, then fade out together without sound. The 15 shift lights above the speed readout fill from green through amber to red as you approach the RPM target set in **F1**. When an upshift is due, they pulse blue and **SHIFT ↑** appears.

The graph records the first 12 seconds after launch. Read speed in blue on the left scale and RPM in amber on the right. A white line marks each new gear signal. **1→2  2.81 s** means the change from first to second was detected 2.81 seconds after launch. Labels shorten when shifts are close together.

Tap **Arm** in **Drag** to see a safety reminder before each run. Check your surroundings, tap **Confirm and arm** and stay stopped. **Cancel** or Back closes the reminder without arming the timer. Each of the three amber lights gives a short beep. Green gives a longer, higher tone. Two low notes signal a false start. Tap the speaker next to **DRAG** to mute just the start tones. The app remembers your choice. Adjust the level in **Settings → Sound → Effects volume**.

Hold the brake at rest with the accelerator released for 1.5 seconds to stage. After green, release the brake and press the accelerator. The accelerator input starts the timer, including while the speed reading is still zero. Reaction time runs from green to that input. If both pedals were pressed, release the accelerator and press again.

After stopping, tap **Run details** or the lower graph to enlarge the 12-second speed and RPM plot. Vertical lines mark shifts. The bars compare RPM before each shift (amber) and after it (mint) on the same scale. Use the arrows to page through up to eight shifts in pairs. Saved leaderboard runs show bars for the measured splits. Missing readings appear as a dash.

**Ranks** compares reaction, 0–60, 0–100 and 201 m by shortest time, and trap speed by highest speed. A clean start, a continuous speed signal and reaching 60 km/h qualify a run for the milestones reached. Tap a result marked **›** to inspect that particular run. You can view public drag and circuit rankings without joining. Select a built-in circuit to see its standings. Custom courses have no public board.

To upload your results, register a nickname in N Drive under **순위 → 랭킹 참여 → 동의하고 참여**. One choice covers circuit, winding and drag results. **공유 중지** stops future uploads across all three boards. Published results remain public.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/17-drag-rank.png" alt="Drag rankings" width="100%"><br><b>Drag rankings</b></td><td width="50%" valign="top"><img src="docs/images/screens/en/20-circuit-rank.png" alt="Circuit lap and sector rankings" width="100%"><br><b>Circuit lap and sector rankings</b></td></tr>
</table>


<table>
<tr><td width="50%" valign="top"><img src="docs/images/green-en.png" alt="Green start lights" width="100%"><br>Green start lights</td><td width="50%" valign="top"><img src="docs/images/trace-en.png" alt="Speed, rpm and shifts over 12 seconds" width="100%"><br>Speed, rpm and shifts over 12 seconds</td></tr>
</table>

### Winding roads and rankings

**Circuit → Winding** offers six Korean mountain roads: Jungmisan 6.1 km, Hangyeryeong 7.9 km, Guryongnyeong 10.5 km, Maltijae 2.2 km, Jeongnyeongchi 6.1 km and Jianjae–Odojae 5.1 km. Choose A → B or B → A to see sectors split at the hairpins (three to five per road) and the distance to the next sector and to the end. Tap the map for a 200 m view ahead with your direction at the top. A or B can be sent to the navigation as a destination. The web app (N Drive) has the same maps.

**Ranks** compares completed runs and sector passes per road and direction. These are pass counts confirmed by the car's GPS, not times. Nicknames and counts are published only after you opt in with **랭킹 참여** on the web app's ranking screen. Circuit, winding and drag rankings share one nickname.

Road data © OpenStreetMap contributors (ODbL 1.0); the sections and sectors were chosen for the app. Closures and current conditions are not shown. Obey traffic laws on public roads.

### Retro indicators

**TCS ACT**, **ESC ACT** and **ABS ACT** indicate control activity. **SHIFT** follows the configured shift cue. **BRAKE** lights above 3 bar of brake pressure. **TPMS** indicates a reading below the app’s 30 psi threshold.

All nine layouts show **ABS WARN**, **TCS OFF**, **CHECK ENGINE** and **LOW FUEL** along the bottom when the corresponding signals are active. **LOW FUEL** provides no measurement of remaining fuel or litres added. These signals still need confirmation against the Korean JSN cluster. Missing signals also clear the indicators. Check the factory cluster for vehicle warnings.

### My Car in 3D

In **My Car**, use the top row to change the paint, scene, plate and viewing angle. Pick Blue showroom, Coastal sunset, Racetrack or Han River. If you saved Pit garage, the outdoor Racetrack now opens in its place. During longer switches, the current scene stays visible with a loading indicator and the name of the next scene. When the driver’s door, front passenger door, right rear door, bonnet or hatch reports an open state, the model opens that part and a label identifies it above the car. The indication clears after 1.5 seconds without a fresh signal. Open states still need confirmation on the vehicle. **Controls** only changes the model and does not trigger the live indicator.

Choose **Auto** for six moving camera views, including a low wheel shot and a view from the driver’s seat. The steering wheel follows the measured steering angle. The front wheels turn according to the steering ratio. The sequence starts at 4 km/h. Stopping, reversing, applying the parking brake or losing speed data returns you to the manual view until the conditions allow it to resume. Tap the screen when the toolbar is hidden, drag the car or select a fixed view to turn Auto off. The app remembers your choice. This feature controls the 3D camera only.

### N APEX and Race

Open **N APEX** from the nine-dot screen list. Speed, gear and rpm stay on the left. Select Corner for the two-second G trace, steering angle, throttle and brake pressure. Engine shows ten seconds of boost, power, torque and four temperatures. Tyres pairs each wheel’s pressure with its speed and shows battery voltage and charge. On Tyres, choose **Side** (default), **Top** or **Number**. Number hides the car and enlarges the pressures. The app remembers your panel and tyre view. The smaller tyre displays on Performance, Race and the floating panel use the top view. Power, torque and boost are calculated. The red band on the tachometer follows the shift alert target set on F1.

**Tyre temperature** is on by default. As of v1.20.6, the dashboard requests readings regardless of the firmware build number. Turning it off under **Settings → Drive mode → Tyre temperature** keeps it off across updates. The dashboard shows valid readings from the body control module (BCM) in °C for each wheel. The reading reflects the temperature near the TPMS sensor inside the tyre. Tread temperature can differ. The display has been confirmed on a Korean JSN. Rear wheel order still needs a separate check.

When temperatures are available, tap the tyre readings in Overview, F1, Race, the 12-gauge grid or the floating window to switch between **psi and °C**. A delayed response keeps the selected unit. Turning the feature off restores pressure. Tap the floating window heading to open the dashboard. N Apex, Performance, the six-gauge grid and graphs show both readings together. You can also select each wheel’s temperature separately in the field picker.

The dashboard waits 10 seconds after a valid response before querying again. The last valid temperatures remain visible after 30 seconds. In v1.20.15, the dashboard needs a pressure reading first. After three consecutive failures, switch tyre temperature off and on in settings to retry.

**Development build** — The dashboard can request temperatures even when pressure readings are unavailable. It retries after 30 seconds for the first two failures and after two minutes for each subsequent failure. Settings shows **Waiting to retry automatically**. A valid response restores the 10-second interval. Turning tyre temperature off also stops retries.

On **Race**, tap the speed cell to open the music panel. Use previous, play/pause and next with supported sources. Tap speed again to return to the tyre and steering instruments.

In Retro, **Rainbow, Perspective road and VFD** flash once as the display powers on. While driving, a slight ripple and faint static occasionally cross the glass without sound.

### ECO

**Full list → Driving data → ECO** is a fuel economy screen. The dial compares instant fuel use with the average for this ECO session: the middle is the average, the left saves fuel and the right uses more. The rim turns green when you are at least 10% better than the average and orange when at least 10% worse. Below 5 km/h it shows fuel flow (L/h).

The right side shows fuel used this session, the last two minutes, the share used while moving or stopped, and the fuel cost (1,650 KRW/L by default; tap to change). The graph shows the last two minutes of fuel flow or efficiency against the average. Turn on a **target economy** to see progress. The engine graph button plots fuel flow, load, rail pressure, manifold pressure, ignition timing and fuel trims for the last 30 seconds.

Economy and engine values are estimates calculated from car signals. Keep ECO in your favourites to continue counting on other screens. Removing it from favourites or closing the app completely resets the totals.

### Speed source

Open **Settings → Speed** to select **Existing behavior** (the default), **OEM speed**, or **Rear-wheel average**. Existing behavior keeps each screen's previous source. Rear-wheel average uses both rear wheels and falls back to OEM speed when that input is unavailable.

An explicit choice applies to dashboard, floating and Neon Drive speed displays, taxi distance, ECO and driving records. Existing totals remain intact and new measurements use the chosen source. Changing sources cancels acceleration measurements in progress. The factory instrument cluster is unaffected.

![Speed source selection](docs/images/speed-source-en.png)

### Car Audio

Open the [Audio group](docs/CAR_AUDIO.md#english) in the screen list for Cassette, Retro Audio and **26 Car Audio**.

![Blue McIntosh RMS and peak meters and the factory volume control](docs/images/car-audio/mcintosh-en.png)

Tap the active Car Audio tab, swipe horizontally or tap **1–6** to try [six designs](docs/CAR_AUDIO.md#english), starting with **NIGHTWAVE 990**. The meters respond to live audio from USB, Bluetooth or iPod when the vehicle provides a signal. The dashboard remembers your last deck and each deck’s display mode and lighting color.

- Tap the display to advance one mode. The three shared modes from v1.20.11 map to a similar pattern or the first option for each deck.
- [Each deck has its own display options](docs/CAR_AUDIO.md#changing-displays). Choose from ten patterns on the left of NIGHTWAVE, or select S.A Scan on Kenwood to cycle automatically. McIntosh keeps its twin meters while the lower display switches between track information and the clock.

Turn the left knob by tracing its rim or drag vertically from its centre to adjust the factory media volume. Kenwood uses the left up/down keys. **VOL --** means the media volume is unavailable. **MUTE** indicates factory mute. Hold the display for at least 0.6 seconds and release to change the illumination. Volume control is pending in-car testing.

### Retro Audio

Open **Retro Audio** under Audio in the screen list. In v1.20.10, look under Style. Swipe left for the next skin or right for the previous one. Start away from buttons and sliders. In the playlist, swipe horizontally to change skins or vertically to scroll. Tap **the player logo or title bar** to cycle through Winamp (default), COWON Jet-Audio, RealPlayer 8, Windows Media Player or GOM Player. In Winamp, use the player title bar on the left. The choice persists across restarts. Music continues during skin changes.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/26-audio-1.png" alt="COWON Jet-Audio" width="100%"><br><b>COWON Jet-Audio</b></td><td width="50%" valign="top"><img src="docs/images/screens/en/26-audio-2.png" alt="RealPlayer 8" width="100%"><br><b>RealPlayer 8</b></td></tr>
<tr><td width="50%" valign="top"><img src="docs/images/screens/en/26-audio-3.png" alt="Windows Media Player" width="100%"><br><b>Windows Media Player</b></td><td width="50%" valign="top"><img src="docs/images/screens/en/26-audio-4.png" alt="GOM Player" width="100%"><br><b>GOM Player</b></td></tr>
</table>


Tap the **video area** to advance to the next animation. Each player remembers its own choice. These scenes run locally and respond to bass, RPM and speed. They continue at a baseline pace when signals are missing.

- Windows Media Player cycles through a first-person brick maze, plasma, 3D pipes and a neon tunnel.
- GOM Player cycles through a midnight highway, a city-pop coastal drive, a winding mountain road and a DVD VIDEO logo that changes colour at each bounce.

Jet-Audio always shows a 32-band spectrum. Tap the Winamp waveform to switch between a white oscilloscope and the spectrum. Windows Media Player and GOM Player fill the entire playback area with animation. In RealPlayer 8, tap the panel to the right of the logo to cycle through audio-reactive Fire, waveform and spectrum. In Winamp, FFT and PL expand the spectrum into the corresponding panel. PL expands the Jet-Audio playlist. In the other three skins, EQ shows the ten-band audio controls and PL shows the playlist inside the deck. Tap the same button again to return. The visualizer sliders control sensitivity and decay, including the bass response of the animations.

![My Apps with the ROCK preset selected and output off](docs/images/my-apps-eq-en.png)

- **Winamp and Jet-Audio** open with ten 31 Hz–16 kHz faders. Winamp’s EQ button switches to the expanded spectrum. Jet-Audio’s EQ button closes the expanded playlist and returns to its faders. EQ in the other three skins opens the same audio controls. Update both apps so all skins and My Apps can share one curve. Tap **ON** to enable or disable output. While enabled, moving a fader or switching presets applies the new curve immediately. FLAT sets every band to 0 dB. PRESETS cycles through built-in presets and your saved curve. In Jet-Audio you can also use the green buttons below the spectrum. NO FX means the effect is unavailable. BUSY indicates another controller.
- **My Apps → EQ → Vehicle AV** separately adjusts factory bass, mid and treble (−10 to +10). Changes take effect immediately. Restore initial returns to the values read when the panel opened. AUX and unreadable AV settings are left alone.
- **My Apps → EQ → Android mix** offers ten bands from 31 Hz to 16 kHz (±10 dB). Start with FLAT, ROCK, POP, JAZZ or BASS, or save and load a custom preset. Editing leaves playback unchanged. **Apply to mix** maps the curve to the available centre frequencies and displays the verified band count. **Turn off** removes the effect. The service can keep it active across screens until stopped, without automatic activation on boot. Editing and saving still work when output control is unavailable. Android EQ can combine with the factory tone settings. Coverage of radio and other sources needs in-car testing.
- Tap ESC, TCS, ABS, BRK or TPMS for read-only details. TPMS cycles through pressure, temperature and close. Temperatures appear when valid readings arrive.
- iPod shows the playback order supplied by the stock iAP2 service. The current row is marked only when the dashboard can identify it. USB lists indexed music by title, independent of folder or shuffle settings. Bluetooth shows recent tracks received from the player.
- Swipe the list or drag the scrollbar. Tap the track count to return to the current row. When a full list is available, tap the Winamp playlist title or the source label above the list in other skins to switch between that list and recent tracks. Tap a row to scroll a long title. The classic window decorations, file and radio menus, shuffle and repeat indicators are decorative.
- Retro Audio keeps the last 100 reported tracks per source in memory. Wheel previews are excluded. Pin Retro Audio to keep the history across screen changes. Removing it from favourites or closing the app completely clears the history. The waveform mode, Winamp EQ, expanded spectrum and PL layout, timer mode and bar settings persist across restarts.
- Cassette, Retro Audio and Car Audio share one capture path, active only while one of these screens is visible. Graphs stay blank without a signal. On Bluetooth, advancing track timestamps can restart the visualizer even when the reported playback state lags behind.

### Cassette and Taxi

On **17 Cassette**, tap the tape, door or active Cassette tab for the next deck. Swipe left to advance or right to go back. You start on the original deck. The app remembers your choice. Each new deck shows track information and available cover art along the bottom.

On the same album, the reels pause and reverse with a mechanical click as the side changes. On the six new decks, an album change opens the door toward you and removes the tape. When artwork is ready, the next tape goes in on side A and the door closes. Each of the four movements has its own sound. The original deck keeps its vertical animation.

For Bluetooth, the deck checks the current album in the vehicle’s player and compares covers when album names are missing. If neither comparison is possible 0.65 seconds after a title change, the six hinged decks change tapes. A cover already being decoded is allowed to finish.

Tape changes and auto-reverse sounds mix with the music. If the head unit cannot mix them, the deck skips the effect. **Settings → Sound → Effects volume** defaults to 70%. Setting it to zero silences other effects too.

The deck picks one of 14 colour families from the cover. It compares covers if album names are missing and uses a plain tape when artwork is unavailable.

<table>
<tr><td width="50%"><img src="docs/images/cassette/KD-A7-en.png" alt="KD-A7" width="100%"><br><b>JVC KD-A7</b></td><td width="50%"><img src="docs/images/cassette/KD-65-en.png" alt="KD-65" width="100%"><br><b>JVC KD-65</b></td></tr>
<tr><td width="50%"><img src="docs/images/cassette/KD-85-en.png" alt="KD-85" width="100%"><br><b>JVC KD-85</b></td><td width="50%"><img src="docs/images/cassette/KD-D4-en.png" alt="KD-D4" width="100%"><br><b>JVC KD-D4</b></td></tr>
<tr><td width="50%"><img src="docs/images/cassette/TC-RX80ES-en.png" alt="TC-RX80ES" width="100%"><br><b>Sony TC-RX80ES</b></td><td width="50%"><img src="docs/images/cassette/KX-W602-en.png" alt="KX-W602" width="100%"><br><b>Yamaha KX-W602</b></td></tr>
</table>

On the original deck, the right panel shows a 32-band spectrum and two meters. When USB, Bluetooth or iPod playback data is available, the left needle shows RMS level and the right holds peaks for 0.1 seconds. The upper half of the peak dial spans −6 to 0 dB. The red lamps light at −6 dB for RMS and −1 dB for peaks. Both use dB relative to the capture range of the single waveform supplied by the head unit. The meters show `— dB` when that waveform is unavailable.

**Taxi** starts at launch when pinned. If the meter restarts **less than one hour** after the head unit turns off, it resumes the previous fares, distance, trip time and meter status, including payment, reservations and off-duty mode. Time with the unit off adds no fare. After an hour, the meter starts a new ride. It saves a local copy every 10 seconds, so a sudden power loss can miss the last few seconds.

To turn off automatic rides, move Taxi below the favourites line or hide it in **Settings → Screens**. This stops the meter and fare region lookups. The app also stops listening for GPS fixes when neither Circuit nor its live phone view needs them. If Taxi is outside your favourites, switching to another page ends the ride. It runs two estimates together using the Korean region at departure and the Tokyo tariff. Switch between KR and JP without losing the distance, time or fares. Payment finalises both amounts. Vacant or Cancel clears both.

The Korean display draws on 1990s electronic taxi meters. Tap a colored key or its label. The fifth key switches to the Japanese meter. The amounts under N Performance show the base fare and extra charges as they appear on the receipt. The Korean meter’s horse cycles through five vector poses at a pace set by vehicle speed. Unlit legs, hooves and tail segments remain faintly visible.

Tap the dot-matrix sign above the Korean meter to cycle through red **빈차** (Vacant), blue **예약** (Reserved) and green **휴무** (Off duty). The **Vacant** key returns directly to Vacant. Driving while reserved or off duty adds no fare. Tap **Hired** to start the ride. The sign stays dark during the ride and payment.

### Floating window and navigation

Open **Settings → Floating → Presets → Music only** for a dedicated player. Choose from four sizes. The player remembers its size separately from the gauges. For gauges, choose the N look and a driving, temperature, tyre or custom set. Drag the window over another app and release it to show size and content controls for five seconds. Tap to return to the dashboard or hold to open My Apps.

Drag the **navigation card** inside the dashboard to save its position for that screen. Tap it to dismiss the current turn while keeping lane and camera information. The large arrow shows how far it is to the next turn. The pin marks the remaining distance to your destination and the clock shows the arrival time when available. [DF Gauge](docs/images/guidance-df-en.png) places this information in a strip below the dials by default. Live guidance needs the existing navigation patch. Neon Drive keeps the pixel-style turn cue at the top within 300 m of a turn.

<table>
<tr><td width="50%" valign="top"><img src="docs/images/floating-en.png" alt="Floating window size and readings" width="100%"><br>Floating window size and readings</td><td width="50%" valign="top"><img src="docs/images/guidance-en.png" alt="Turn and camera guidance" width="100%"><br>Turn and camera guidance</td></tr>
</table>

## Compatibility

The installer checks for a **Korean Veloster N JSN**, product `jsn_kr`, **API 17**. The test car ran Android 4.2.2, build `eng.vmadmin.20250902.081552` (`250902`, `STD_H`). A different build number only triggers a warning. The dashboard requires the factory `automotive` library. Other models, regions, firmware and ordinary Android devices are not validated.

**v1.19.2** was tested on the target car for installation, ignition reconnection, iPhone and Android N Drive connections, odometer and destination entry, per-car backup with restore, and OTA download with verification. **v1.19.4** applied N CUSTOM (exhaust) on a 6MT car and refused an unconfirmed ESC OFF. Background download and OTA installation, GPS lap timing and DCT cars remain to be checked in the car. [Verification by version](docs/STATUS.md)

## Install

You need the car parked with the engine running, and one of: a Windows or macOS computer, a Linux PC or Raspberry Pi, or an Android phone or tablet with a USB OTG adapter. Every installer carries both apps, so the car needs no internet.

1. **Download** the installer for your device from the [v1.20.10 installer release](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10):

   | Device | File | Run |
   | --- | --- | --- |
   | Windows | `vn-installer-windows.zip` | unzip, double-click `N계기판설치.cmd`, then **[설치]** in the window |
   | macOS | `vn-installer-mac.zip` | unzip, open `N 계기판 설치.app` (first time: System Settings → Privacy & Security → Open Anyway) |
   | Android phone or tablet | `vn-installer-android.apk` | install it, connect with a USB-C → USB-A OTG adapter and an A-A cable (car – A-to-C adapter – C-to-A cable – A-to-C adapter – phone has also worked), tap **[설치]** |
   | Linux / Raspberry Pi | `vn-installer-linux.zip` | `unzip vn-installer-linux.zip -d vn && cd vn && bash install.sh` |

2. **Engineering mode** on the car: Settings → **SW 정보/업데이트**, tap the hidden area left of the update buttons **5 times**, then the right one **once**, within 10 seconds. Password: `0567` in 2026, `1278` in 2027.
3. **USB debugging**: Engineering mode → **Diagnosis → Factory Test**, send these three lines one at a time, pressing [SEND] after each:

   ```
   0A 01
   65 01
   0A 02
   ```

   If My Apps or N Dashboard 1.11.0+ is already installed, **My Apps → USB 디버깅 → ON** or **N Dashboard settings → 정보 → USB 디버깅 ON** does the same.
4. **Connect** the car's USB port to the computer (a data cable, not a charge-only one) and start the install. The installer checks it is a `jsn_kr` head unit on API 17 (another build number only shows a warning), installs both apps and opens My Apps on the car screen.
5. **USB debugging turns off** by itself when you restart the engine.

Open **My Apps → N Dashboard**. After any restore prompt, the guide opens once. Reopen it from **Settings → About → After installation** or **Phone connection → Help**. Scroll for more text on short screens.

<img src="docs/images/setup-guide-1-en.png" alt="Bluetooth patch" width="32%"> <img src="docs/images/setup-guide-2-en.png" alt="Phone connection" width="32%"> <img src="docs/images/setup-guide-3-en.png" alt="App update" width="32%">

_The 800×624 emulator captures show the full scrollable text._

1. **Phone icon → Settings → Bluetooth patch → Start installation**. Turn on the head unit's Bluetooth first. Allow about 2–3 minutes; calls and music pause briefly. Keep the engine running until it finishes. Skip this step if the patch is already installed.
2. Pair your phone in the factory Bluetooth settings. On iPhone, enable **Settings → Personal Hotspot → Allow Others to Join**; on Android, enable **Bluetooth tethering**. Select the phone in the dashboard's **connection settings** and check that the internet is connected. The selected phone connects at ignition; automatic connection can be turned off there. Mobile data charges may apply.
3. Open **connection settings → App update**, read the release notes and choose **Download**. Once downloaded, park with the engine running and tap **Install now**. Automatic download still requires you to choose installation. Without internet, use **My Apps → USB update**.

Use **My Apps → USB update** for an offline [USB update](docs/USB_UPDATE.md) from v1.15.0 or later. Get the Windows or macOS USB tool from the [full release](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.10). To prepare the stick manually, download only `vn-usb-update.zip` from [v1.20.16](https://github.com/reikop/veloster-n-dashboard/releases/tag/v1.20.16). The other two files are signed notes for the car (`vn-release-notes.bin`) and checksums (`SHA256SUMS.txt`).

Removing, diagnostics files and troubleshooting: [owner install guide (Korean)](INSTALL.md) · [ADB connection](docs/ADB_EN.md) · [installer details](installer/README.md)

## Documentation

| Guide | English | 한국어 |
| --- | --- | --- |
| 01 · Compatibility and verification | [Status](docs/STATUS.md) | [확인 범위](docs/STATUS.md#한국어) |
| 02 · ADB and USB connection | [ADB](docs/ADB_EN.md) | [ADB 연결](docs/ADB.md) |
| 03 · Install, update and recover | [Install](docs/INSTALL_EN.md) | [설치·복귀](docs/INSTALL.md) |
| 04 · My Apps and shortcuts | [My Apps](docs/MY_APPS.md) · [Quick entry](docs/QUICK_ENTRY.md) | [내 앱](docs/MY_APPS_ko.md) · [바로가기](docs/QUICK_ENTRY_ko.md) |
| 05 · Language settings | [Languages](docs/LANGUAGES.md) | [언어](docs/LANGUAGES.md#한국어) |
| 06 · Development and research | [Documentation index](docs/README.md#development-and-research) | [개발·연구 색인](docs/README.md#development-and-research) |

<a id="source-and-tests"></a>

## Development

[`apps/`](apps/) contains the two apps; [`shared/`](shared/) contains dashboard/UI/data code. [`compile-stubs/`](compile-stubs/) supplies build-only OEM declarations. [`scripts/`](scripts/) and [`tests/`](tests/) provide build, integrity and host checks. [`installer/`](installer/README.md) holds the owner installers (Windows, macOS, Linux).

[Build and test](docs/BUILD.md) · [Research walkthrough](docs/RESEARCH.md)

Free for personal use. Selling, paid installation and redistribution are not permitted; private changes for your own car are ([license](LICENSE)). Versions published earlier under MIT and code by other contributors keep [their terms](LICENSE-MIT.txt). [Dependency and signing notices](NOTICE.md). The public AOSP test certificate is not a private publisher identity or an OTA key. Source builds are unsigned. OEM firmware/APKs, private logs, identifiers and signing keys are not distributed. Unofficial project; no manufacturer affiliation.
