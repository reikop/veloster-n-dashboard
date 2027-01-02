# Security and verification

**English** | [한국어](SECURITY_ko.md)

This repository publishes evidence anyone can check: proof that release files were built from the public sources, a way to rebuild the car APKs byte for byte, and the permissions and network destinations of every app.

Beta updates are off by default. Opting in also requests the first 4 KiB of the signed update from https://reikop.io/n-web/ota-beta.bin. The car compares the signed manifest with the one at the corresponding GitHub prerelease tag. APKs and signed notes still come from GitHub. Disabling beta stops beta downloads and never downgrades an installed app.

The beta tag follows the most recent build of that prerelease. Each changed APK gets a higher Android versionCode. To reproduce an earlier beta, use the commit and hashes from that build’s workflow run. Stable tags remain fixed.

## 1. Check where a file came from
From v1.16.0 every release file carries a GitHub build attestation.

```sh
gh attestation verify vn-usb-update.zip -R reikop/veloster-n-dashboard
```

`Verification succeeded` means GitHub Actions built the file from this repository's public sources. For hashes only, use the release's `SHA256SUMS.txt`.

## 2. Rebuild and compare (car APKs)
```sh
git checkout v1.20.6
python3 scripts/reproduce.py --aapt2 "$ANDROID_HOME/build-tools/34.0.0/aapt2" --release v1.20.6
```

`IDENTICAL` means the APKs in the signed OTA ZIP are byte-for-byte what you built. It needs JDK 17, Python 3, openssl and build-tools 34.0.0. Stable releases are also rebuilt on Linux and the result goes into the release notes. Starting with v1.20.18-beta build 75, beta OTA builds skip that second build. A beta may reuse My Apps from a verified prior archive when its source inputs and version match. The signed update is checked with the car updater before publishing. Releases up to v1.15.0 do not reproduce.

## 3. What the apps do

| App | Internet permission | Network |
|---|---|---|
| N Dashboard | yes | Bluetooth PAN web server and WebRTC link, local name discovery, optional GitHub release checks and downloads, tethering address notice, drag and open-road rankings at `reikop.io` |
| My Apps | none (from 1.16.0) | None |
| Phone installer | yes | GitHub only (version check, its own update) |
| PC installers | — | GitHub releases; Google's official platform-tools when adb is missing |

N Dashboard uses `INTERNET` for its built-in server and app updates. It waits automatically after boot, updates and launch. HTTP binds to the private Bluetooth PAN address and accepts only the tethering gateway. mDNS advertises veloster.local on PAN. Sessions have random tokens and Host and Origin checks. This is plain HTTP and WebSocket without TLS or a separate password. Anyone operating the tethering device can open the page. Use only trusted devices.

**N Drive from `https://reikop.io/n-web/`** uses a direct WebRTC data channel on UDP 8787. The private IPv4 path accepts only the tethering gateway. The IPv6 socket binds to the selected phone link’s local address. Before allowing application data the server checks a dedicated ICE password and the gateway’s link-local address or an address in the same /64 with the same hardware address in the PAN neighbor table. All dashboards use the same DTLS certificate. Backup pairing, ranking changes and N CUSTOM requests check the selected phone’s bond and connection again. There is no IPv6 HTTP listener.

**Finding the head unit (`where.php`).** After connectivity checks, when the address changes or ten minutes have passed, the dashboard posts a random 128-bit lookup key, its private IPv4 if available and the first 64 bits of its global IPv6 address if available to `https://reikop.io/n-web/where.php` through the phone. The key holder can retrieve this information. Anonymous queries only return up to four recent private IPv4 addresses for the same IPv6 /48. The server limits writes, answers for 30 minutes and expires records after a day. The body excludes the IPv6 interface identifier, ICE password, vehicle signals, location, Bluetooth address and VIN.

**The N Drive QR** carries the unit's IPv6 address, a phone-specific 128-bit ICE password and optional private IPv4 address in `#6…`. These values remain in the URL fragment until the browser stores them and clears the address bar. They are also available to the selected phone over the local data channel. Switching or forgetting the phone rotates its ICE password. Older `#n…` links carry the private IPv4 and lookup key. Samsung Internet passes the older value to Chrome once in a query, while IPv6 invitations stay in the fragment.

**Circuit rankings (`laps.php`).** Only after the driver joins a ranking with a nickname in N Drive, the dashboard sends the VIN once through the phone to `https://reikop.io/n-web/laps.php`. The server keeps an HMAC of it with a key that exists only on the server, never the VIN itself, and returns a random token that the dashboard keeps in its preferences (so the settings backup restores it). Personal best laps and sector times are then posted with that token, only while the driver has joined the rankings. One opt-in on the selected phone covers the circuit, open-road and drag rankings together, with one nickname and token, and 공유 중지 in any of them stops posts to all three. A consent given before 1.20.2 covered one ranking and is asked for once more. One car has one nickname and each nickname is unique. Anyone can read the boards: nicknames, times and dates only. The head unit fetches a board only while its 순위 panel is open. Recorded courses (내 코스) are never sent.

**Bluetooth diagnostics (`diag.php`).** Only when the owner taps 진단 보내기 (phone connection or Bluetooth patch screen), the dashboard reads, as root, the Bluetooth stack's settings and data files, the Bluetooth package and services, system settings and properties, the process and package lists, the audio routing, recent crash records, the kernel log and the recent system logs. Device addresses keep only their last octet; phone-number-like digit runs, keys, mail addresses and device names are masked. The whole masked report is saved to `/sdcard/vndashboard/bt-diag-*.txt` (newest five kept). With the phone's internet up, the dashboard posts the deflated report (at most 2 MB) to `https://reikop.io/n-web/diag.php` through the phone, using the same PAN transport as `where.php`, and shows the report number. Without it, or when that fails, it shows the most useful part as at most four QR pages; the phone that scans them opens `https://reikop.io/n-web/diag.php#…`. That part travels in the URL fragment, which the browser does not send; the page keeps the pages in the browser and posts them once, from that origin only. The server keeps reports gzip-compressed for 60 days, at most 500, without the client address, and caps writes.

**PAN and app updates** start after choosing a bonded device on the head unit. The app keeps the Bluetooth address in private storage even when automatic connection is off. Choosing 기기 선택 해제 removes it. The per-connection internet usage estimate lives in memory and excludes local dashboard traffic. While the ignition is on, connectivity probes and signed release checks use mobile data to reach `github.com`, `release-assets.githubusercontent.com` and `reikop.io` (the address notice above) over HTTPS. Servers see the connection IP. The client sends no vehicle data, Bluetooth address or web tokens. Downloads and installation each require a local tap. The USB update public key authenticates the manifest, followed by APK hash and signer checks. Unchanged APK entries are copied from the installed app and only the rest is downloaded; if the rebuilt file does not match the signed SHA-256, the APK is downloaded whole. The 12 simulated engine sounds are bundled with the dashboard. Engine playback uses these local assets and never scans external storage or transfers sound data. Browser requests cannot trigger installation or choose URLs. [Operation and limits](pan/README.md#english)

**IPv6 on Bluetooth PAN.** For HTTPS, a failed connection can fall back to the selected phone’s IPv6 address and route. The client asks the phone’s link-local DNS server for AAAA records, including DNS64 results. It can also use `64:ff9b::/96` with the same three fixed IPv4 destinations. It keeps the URL host, certificate checks and update signature checks. System IPv6 routes and Android permissions remain unchanged. Local N Drive uses the separate WebRTC path described above.

**Bluetooth patch v2.** The dashboard ships a separate `assets/navipatch/pan.dex` for the locally generated Bluetooth app update. Only that app loads a private copy of its own factory `bluetooth.default.so` before JNI initialization. A unique matching ARM instruction sequence adds IPv6 to IPv4 and ARP for PAN transmission. The bridge compares the cache with the expected bytes before use. If the pattern is missing or ambiguous, or loading fails, the factory stack initializes normally. No system file is replaced. Restoring factory Bluetooth removes this startup step.

**Drag rankings.** Sharing follows the one ranking opt-in on the selected phone. The same nickname and ownership token apply. Nickname registration and changes use the VIN as described below. The public results include reaction, 0–60, 0–100 and 201 m times, trap speed, launch and peak RPM, top speed, and up to eight gear changes per best run with their time, speed and RPM before and after. No GPS coordinates or raw pedal samples are sent. Stopping sharing leaves published results online.

**Open-road rankings (`laps.php`).** Opening a leaderboard queries reikop.io for the selected road and direction. The head unit stores local counts from vehicle GPS. Publication of existing and future totals follows the one ranking opt-in on the selected phone. To register or change a nickname, the head unit sends the VIN over HTTPS. The server identifies the car by a keyed hash. Circuit and open-road rankings share the nickname and ownership token. The head unit uses that token to submit completion and sector counts per road and direction. These submissions exclude coordinates, speeds and travel times. Stopping sharing leaves previously published names and counts online.

The circuit page on phones and tablets receives the track number, progress along its centreline, lap and sector times for the current and five most recent laps, the session best lap, best sector times, peak speeds and peak lateral G per corner for the current lap and two preceding completed laps. This discloses approximate location on a known course to the tethering device. The service withholds raw GPS fixes and off-course positions.

The browser displays car readings and CUSTOM feedback. Settings snapshots wait while the rear camera is shown. The dashboard accepts passenger navigation requests in motion. Restoring requires confirmation on the head unit. There is no settings upload. The selected phone can set N CUSTOM items one at a time with the factory N mode app's values; ESC OFF needs a second confirmation and faulted items are refused. Online searches send the query to Kakao Maps. Distance ordering is optional and uses the phone location rounded to three decimal places. Suggestions omit location. A distance-based reservation also keeps the rounded search centre locally for a repeat lookup. The last 20 searches stay in this browser. Live suggestions are off by default. Enabling them sends partial queries after a pause starting at two characters. The browser keeps the results in memory for the current search. Only the typed search phrase can be saved from these results. A pending navigation request stays on this browser for up to 24 hours. It is shared only with the vehicle window opened from this app. The car checks signal freshness and rear camera status again before dispatch. [Search service](webapp/search/README.md) Speech handling depends on the browser provider. Ledger entries and photos stay in that browser. The vehicle page downloads the Korean PaddleOCR reader once from `reikop.io` and checks it against hashes built into the dashboard; the installed N Drive keeps it with its offline files. Recognition runs on the phone. The server has no receipt upload endpoint. [Service and storage details](webapp/README.md#english)

**Optional backup.** The head unit derives a per-car backup key from the VIN and a private installation seed; the server keeps one slot per car, named by a digest of that key. There is no sign-up or operator enrollment, and without the unit's seed nobody else can create or open the same slot. The raw VIN stays in memory on the unit. The installed app requires explicit consent per browser. The head unit hands over the key only while the selected, paired phone is its only active Bluetooth tether. Linked browsers retain access after tethering ends. The browser retains a non-exportable key. New ledger entries, notes, favorites and odometer readings are backed up in encrypted form. Photos remain local. The server caps the number of cars and new slots per hour. JSON and CSV exports contain readable personal data. [Retention and deletion](webapp/README.md#english)

N Dashboard (`com.veloster.dashboard`)

| Permission | Used for |
|---|---|
| `INTERNET` | N Drive and app updates |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | List bonded devices and reconnect the selected PAN |
| `INSTALL_PACKAGES` | Apply verified dashboard and My Apps updates after a local tap with the ignition on |
| `CAMERA` | Local rear video in a movable dashboard window on demand, including while moving. The preview does not require speed, gear or parking brake data. Only the dashboard requests this permission. To detect blank video, it checks a 20 × 12 pixel sample in memory at most once every 400 ms and clears it immediately. No photos, recording, frame export or video streaming to N Drive. The preview closes when leaving the dashboard or selecting reverse. |
| `RECORD_AUDIO` | Android requires this for the Cassette and Retro Audio meters. The visible player reads waveform and frequency data from the selected playback session. It never opens a microphone, saves audio or sends audio over the network. |
| `ACCESS_FINE_LOCATION` | Regional taxi fares, circuit lap timer, day/night |
| `SYSTEM_ALERT_WINDOW` | Floating window |
| `RECEIVE_BOOT_COMPLETED` | Start N Drive and resume enabled PAN and floating window options |
| `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE` | Settings backup, records, fonts and USB music title lookup in Retro Audio |
| `REBOOT` | Restart after a font change |

My Apps (`com.veloster.carplayhub`)

| Permission | Used for |
|---|---|
| `INSTALL_PACKAGES` | [USB update](docs/USB_UPDATE.md): installs only the two apps, after you tap Install, when signature and hashes match |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | Bluetooth pairing |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE` | Wi-Fi in the Android utilities |
| `MODIFY_AUDIO_SETTINGS` | Apply the optional ten-band curve to the Android output mix from My Apps → EQ |
| `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE` | Shortcut button |
| `RECEIVE_BOOT_COMPLETED` | Restoring the shortcut after boot, if switched on |
| `WRITE_EXTERNAL_STORAGE` | USB update, diagnostic files |
| `REBOOT` | Restart |

The My Apps EQ provider checks the calling UID against the installed dashboard and checks the signing certificates. It shares the ten-band curve, saved preset and effect status locally. The effect service stays private.

Phone installer (`com.veloster.installer`): `INTERNET`, `REQUEST_INSTALL_PACKAGES` (its own update).

CI checks the permission list, placement of network code and prohibited network and code-loading APIs. [Checks](tests/test_security_policy.py)

**Signing**: the car apps carry the public AOSP platform test key, the only one the head unit accepts. Anyone can get that key, so a signature alone does not show a file is from this repository. Download from this repository's releases and check as above.

**Root**: The factory `amossu` helper is used for Settings → Fonts when you tap Apply, and Settings → Navigation when you confirm Install navigation patch or Restore factory. The navigation patch backs up the navigation's data and installs a patch made from the car's own factory navigation with `pm install -r` (`/system` is not changed). Restoring uses `pm uninstall`. Phone icon → 연결 설정 → Bluetooth patch does the same for the factory Bluetooth: it backs up the Bluetooth app's data, switches on PAN (two bool resources and one branch of the reverse-tethering stop) and installs the result with `pm install -r`. These operations use `FontManager.root`. Settings → About → Micom update checks the manifest, size and SHA-256 in `jsn-micom-update` on fixed USB/SD volumes. The same helper checks for a factory update. When the user chooses to copy, the app uses a per-attempt directory and hard links under `/storage/upgrade` to protect existing files. If hard links are unavailable, the app verifies the image in RAM and creates each destination exclusively. It records the file identifiers, ownership, permissions, timestamps and size in private app storage for readback and cleanup checks. A recovery reboot requires separate confirmation. The app reads a bounded portion of `/cache/recovery/last_log` before and after the requested reboot. It stores the image label, digest, attempt and boot IDs, log fingerprint and result privately on the device. It does not retain or transmit the recovery log text. With PAN enabled on the supported JSN firmware, `NetGuard` also uses this helper for temporary PAN rules (including UDP 8787 from the tethering phone), routes and, on PAN-only connections, DNS. It preserves the vehicle modem route. A separate pinned ARMv7 HTTPS helper handles release traffic. [Components](third_party/vnnet/THIRD_PARTY_NOTICES.txt)

**Navigation patch signing**: the dashboard carries the public platform test key above. The factory navigation and Bluetooth are signed with it, so the dashboard uses it to sign the patch it makes on the car. The key is public, not a secret.

## 4. Not covered
- The PC installers have no paid code signing, so Windows SmartScreen and macOS Gatekeeper warn.
- Compatibility beyond the target head unit (`jsn_kr`, API 17) and in-car behaviour: see [status](docs/STATUS.md).

## Reporting a vulnerability
Please use **Security → Report a vulnerability** instead of a public issue.
