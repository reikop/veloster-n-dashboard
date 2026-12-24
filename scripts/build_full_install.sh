#!/usr/bin/env bash
# The v1.20.10 complete installer refresh, using the same signed car APKs as the OTA.
# Run after build_release.sh on macOS, with KS/KS_PASS, Android SDK 34, JDK 17, Go and the prepared Korean reader.
# Creates local files only. Publishing is a separate workflow step restricted to version tag pushes.
set -euo pipefail
REPO="$(cd "$(dirname "$0")/.." && pwd)"; cd "$REPO"
VERSION="$(python3 scripts/check_versions.py)"
[ "$VERSION" = 1.20.10 ] || { echo "Complete installer refresh is reserved for v1.20.10" >&2; exit 1; }
[ "$(uname)" = Darwin ] || { echo "The macOS installer and universal USB app require macOS" >&2; exit 1; }
OUT="${OUT:-$REPO/build/release}"
case "$OUT" in /*) ;; *) OUT="$REPO/$OUT" ;; esac
test -s "$OUT/apks/N-Dashboard-API17.apk"
test -s "$OUT/apks/My-Apps-API17.apk"
test -s "$OUT/assets/vn-usb-update.zip"
test -s "$OUT/assets/vn-release-notes.bin"
APKS="$OUT/apks" OUT="$OUT/vn-installer-android.apk" bash installer/android/build.sh
python3 scripts/package_installer.py --out "$OUT/assets" --apks "$OUT/apks" --android-apk "$OUT/vn-installer-android.apk"
python3 webapp/build.py --out "$OUT/assets"
cp build/receipt/vn-receipt-ko.html "$OUT/assets/"
OUT="$OUT/usb-tool" bash scripts/build_usb_tool.sh
cp "$OUT/usb-tool/vn-usb-tool-windows.zip" "$OUT/usb-tool/vn-usb-tool-mac.zip" "$OUT/assets/"
python3 scripts/release_assets.py --dir "$OUT/assets" --full-install
