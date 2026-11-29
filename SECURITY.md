# Security and verification

**English** | [한국어](SECURITY_ko.md)

This repository publishes evidence anyone can check: proof that release files were built from the public sources, a way to rebuild the car APKs byte for byte, and the permissions and network destinations of every app.

## 1. Check where a file came from
From v1.16.0 every release file carries a GitHub build attestation.

```sh
gh attestation verify vn-installer-windows.zip -R reikop/veloster-n-dashboard
```

`Verification succeeded` means GitHub Actions built the file from this repository's public sources. For hashes only, use the release's `SHA256SUMS.txt`.

## 2. Rebuild and compare (car APKs)
```sh
git checkout v1.16.0
python3 scripts/reproduce.py --aapt2 "$ANDROID_HOME/build-tools/34.0.0/aapt2" --release v1.16.0
```

`IDENTICAL` means the APKs in the release installers are byte-for-byte what you built. It needs JDK 17, Python 3, openssl and build-tools 34.0.0. Every release is also rebuilt on Linux and the result goes into the release notes. Releases up to v1.15.0 do not reproduce.

## 3. What the apps do

| App | Internet permission | Network |
|---|---|---|
| N Dashboard | none | None. Car data comes only from the head unit's own local socket. |
| My Apps | none (from 1.16.0) | None |
| Phone installer | yes | GitHub only (version check, its own update) |
| PC installers | — | GitHub releases; Google's official platform-tools when adb is missing |

No ads, analytics, accounts or remote servers.

N Dashboard (`com.veloster.dashboard`)

| Permission | Used for |
|---|---|
| `ACCESS_FINE_LOCATION` | Regional taxi fares, circuit lap timer, day/night |
| `SYSTEM_ALERT_WINDOW` | Floating window |
| `RECEIVE_BOOT_COMPLETED` | Restoring the floating window after boot, if switched on |
| `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE` | Settings backup, records, fonts |
| `REBOOT` | Restart after a font change |

My Apps (`com.veloster.carplayhub`)

| Permission | Used for |
|---|---|
| `INSTALL_PACKAGES` | [USB update](docs/USB_UPDATE.md): installs only the two apps, after you tap Install, when signature and hashes match |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | Bluetooth pairing |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE` | Wi-Fi in the Android utilities |
| `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE` | Shortcut button |
| `RECEIVE_BOOT_COMPLETED` | Restoring the shortcut after boot, if switched on |
| `WRITE_EXTERNAL_STORAGE` | USB update, diagnostic files |
| `REBOOT` | Restart |

Phone installer (`com.veloster.installer`): `INTERNET`, `REQUEST_INSTALL_PACKAGES` (its own update).

CI fails if these permissions change or network code enters the car apps ([`tests/test_security_policy.py`](tests/test_security_policy.py)).

**Signing**: the car apps carry the public AOSP platform test key, the only one the head unit accepts. Anyone can get that key, so a signature alone does not show a file is from this repository. Download from this repository's releases and check as above.

**Root**: root commands run through the factory `amossu` in two places: Settings → Fonts when you tap Apply, and Settings → Navigation when you confirm Install navigation patch or Restore factory. The navigation patch backs up the navigation's data and installs a patch made from the car's own factory navigation with `pm install -r` (`/system` is not changed). Restoring uses `pm uninstall`. The code that runs them is in one place (`FontManager.root`).

**Navigation patch signing**: the dashboard carries the public platform test key above. The factory navigation is signed with it, so the dashboard uses it to sign the patch it makes on the car. The key is public, not a secret.

## 4. Not covered
- The PC installers have no paid code signing, so Windows SmartScreen and macOS Gatekeeper warn.
- Compatibility beyond the target head unit (`jsn_kr`, API 17) and in-car behaviour: see [status](docs/STATUS.md).

## Reporting a vulnerability
Please use **Security → Report a vulnerability** instead of a public issue.
