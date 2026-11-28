# Security and verification

**English** | [한국어](SECURITY_ko.md)

No document can prove an app "safe". What this repository publishes instead is evidence anyone can check:

1. **Origin**: release files are built by GitHub Actions from the public sources, not uploaded by hand, and carry a signed attestation.
2. **Reproducibility**: anyone can rebuild the two car APKs and get **byte-identical files**, so they contain nothing but the public source.
3. **Behaviour**: every permission, network destination and use of root is listed below, and an automated test fails if the list changes.

## 1. Check where a release file came from

Release files (`vn-installer-*.zip`, `vn-installer-android.apk`, `vn-usb-update.zip`) and the car APKs inside them are built on GitHub's servers by [`release.yml`](.github/workflows/release.yml) when a tag is pushed. **From v1.16.0** each file carries a [GitHub artifact attestation](https://docs.github.com/actions/security-for-github-actions/using-artifact-attestations) (Sigstore-signed SLSA provenance) naming the commit and workflow that built it:

```sh
gh attestation verify vn-installer-windows.zip -R reikop/veloster-n-dashboard
```

`Verification succeeded` with this repository's commit and workflow means GitHub built that exact file from the public sources. It needs the [GitHub CLI](https://cli.github.com/). The same command works for `N-Dashboard-API17.apk` and `My-Apps-API17.apk` unpacked from an installer ZIP. For hashes only, use the release's `SHA256SUMS.txt`.

Releases up to v1.15.0 were built by the same workflow but have no attestation, and it cannot be added afterwards.

## 2. Rebuild and compare (car APKs)

The car APKs are built with pinned tools (every download SHA-256-checked, [`scripts/ci_tools.sh`](scripts/ci_tools.sh)) and signed with the **public** AOSP platform test key, so no secret is needed to produce the same bytes:

```sh
git clone https://github.com/reikop/veloster-n-dashboard && cd veloster-n-dashboard
git checkout v1.16.0                       # the release tag to check
python3 scripts/reproduce.py --aapt2 "$ANDROID_HOME/build-tools/34.0.0/aapt2" --release v1.16.0
```

Two `IDENTICAL` lines mean the APKs in the release installers are byte-for-byte what you just built. It needs JDK 17, Python 3, openssl and Android SDK build-tools 34.0.0. The result does not depend on time zone or build time (checked in KST and UTC).

- Every release, the workflow rebuilds once more **on another OS (Linux)**, compares, and writes the result into the release notes.
- Every push and PR, CI builds twice in different time zones and requires identical output.
- **Releases up to v1.15.0 do not reproduce**: they stamped the build time into the APK. Unpacked, their contents (code, resources, signature) match; the file hashes do not.
- The installer ZIPs and the phone installer are not reproducible (macOS code signing, the installer's own private key). Check them with the attestation in section 1.

## 3. What the apps do

### Network

| App | Internet permission | Network use |
|---|---|---|
| N Dashboard | **none** | None. Car data comes only from the head unit's own factory `hscand` local socket. |
| My Apps | **none** (from 1.16.0; earlier versions declared an unused one) | None. Its diagnostics only list the head unit's own interface addresses. |
| Phone installer | yes | `github.com` and `raw.githubusercontent.com` only: the version check and its own update APK. Android installs that update only if it carries the same signing key. |
| PC installers | — | GitHub releases: a new installer ZIP is checked against `SHA256SUMS.txt` before it opens. `dl.google.com`: Google's official platform-tools (and the Windows USB driver) over HTTPS when the computer has no adb; always the latest, so not hash-pinned. |

The car apps have no ads, analytics, accounts or remote servers. Records, settings and diagnostic logs stay on the head unit or a USB stick you insert. Installer diagnostic logs mask the device serial.

### Permissions

N Dashboard (`com.veloster.dashboard`)

| Permission | Used for |
|---|---|
| `ACCESS_FINE_LOCATION` | Regional taxi fares, circuit lap timer, day/night |
| `SYSTEM_ALERT_WINDOW` | Floating window over other apps |
| `RECEIVE_BOOT_COMPLETED` | Bringing the floating window back after boot, only when you switched it on |
| `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE` | Settings backup/restore, records, font staging |
| `REBOOT` | The restart you confirm after changing the font |

My Apps (`com.veloster.carplayhub`)

| Permission | Used for |
|---|---|
| `INSTALL_PACKAGES` | [USB update](docs/USB_UPDATE.md): installs only the dashboard and My Apps, only after you tap Install, only when the update-key signature and every APK's hash, signer, package and version match |
| `BLUETOOTH`, `BLUETOOTH_ADMIN` | Bluetooth pairing screen |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE` | Wi-Fi status in the Android utilities and an explicit trial that backs the settings up first |
| `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE` | The opt-in edge shortcut button |
| `RECEIVE_BOOT_COMPLETED` | Restoring that shortcut after boot, only when you switched it on |
| `WRITE_EXTERNAL_STORAGE` | USB update and diagnostic files |
| `REBOOT` | The restart confirmation screen |

Neon Drive standalone source (`com.veloster.neondrive`, not released; merged into the dashboard): `ACCESS_FINE_LOCATION` (day/night).

Phone installer (`com.veloster.installer`): `INTERNET` (network table above), `REQUEST_INSTALL_PACKAGES` (opening the system installer for its own update).

[`tests/test_security_policy.py`](tests/test_security_policy.py) runs on every push and fails CI unless:
- each app's permissions are exactly the ones above
- the car app sources contain no network client, download, WebView, dynamic code loading or native library loading
- the font changer is the only place that starts a process
- the phone installer talks only to GitHub

### Platform key and root

- **Signing**: both car apps carry the public AOSP platform test key, the only signature the head unit accepts. That grants system permissions such as `REBOOT` and `INSTALL_PACKAGES`. Because the key is public, **a signature alone does not show a file is from this repository.** Get the apps from this repository's releases and check them as in sections 1 and 2. The installers refuse any APK whose SHA-256 differs from `bundle.txt`.
- **Root**: only Settings → [Fonts](docs/FONTS.md) runs commands as root, through the factory `/system/bin/amossu` (setuid root), and only when you pick a font and tap Apply. Bundled fonts are SHA-256-checked before they are copied. No other code uses root.
- **Car data**: read-only, from receive paths the head unit already has. No ECU diagnostic requests, no vehicle settings changes.

## 4. Automated checks

- [CI](.github/workflows/ci.yml): all host tests, the security policy test, the reproducible-build check, the Windows installer test
- [CodeQL](.github/workflows/codeql.yml): GitHub's static security analysis (Java); results appear in the repository's Security tab
- Antivirus: when the repository has a `VT_API_KEY` secret, each release's files are submitted to [VirusTotal](https://www.virustotal.com/) and the report links are added to the release notes. Some engines flag platform-signed apps and PowerShell installers without cause; look at the detection names and how many engines agree.

## 5. Not covered

- **OS warnings**: Windows SmartScreen and macOS Gatekeeper may warn, because the PC installers are not signed with paid code-signing certificates (Apple notarization, Windows Authenticode). A warning does not mean a file was changed; check it as above.
- **Vehicle compatibility and behaviour**: outside this document. See [status](docs/STATUS.md) and [limitations](docs/LIMITATIONS.md). The target is `jsn_kr`, API 17.
- **Your own builds**: files you build from modified sources have other hashes, and none of this applies to them.

## Reporting a vulnerability

Please use **Security → Report a vulnerability** (private) instead of a public issue. If that option is missing, open an issue asking for contact, without reproduction details.
