#!/usr/bin/env bash
# The whole release, the same in GitHub Actions (.github/workflows/release.yml) and on a Mac:
#   both API17 apps (scripts/build.py) signed with the AOSP platform test key, the phone installer app
#   (installer/android/build.sh, its own release key), and the installer assets (scripts/package_installer.py).
# Needs macOS (the mac installer .app: osacompile, codesign), JDK 17, python3, openssl and an Android SDK with
# build-tools;34.0.0 and platforms;android-34.
# env: ANDROID_HOME  KS (phone installer keystore, outside the repo)  KS_PASS or KS_PASS_FILE
#      TOOLS (default build/ci-tools: scripts/ci_tools.sh fills it)  OUT (default build/release)
#      UPDATE_KEY (USB/OTA key, required for version tags, optional for local preview builds)
# Never connects to a vehicle.
set -euo pipefail
REPO="$(cd "$(dirname "$0")/.." && pwd)"; cd "$REPO"
VERSION="$(python3 scripts/check_versions.py ${TAG:+--tag "$TAG"})"
if [ -n "${TAG:-}" ] && [ -z "${UPDATE_KEY:-}" ]; then
  echo "Tagged releases require UPDATE_KEY for the signed USB/OTA bundle" >&2
  exit 1
fi
TOOLS="${TOOLS:-$REPO/build/ci-tools}"; OUT="${OUT:-$REPO/build/release}"
SDK="${ANDROID_HOME:?set ANDROID_HOME}"; AAPT2="$SDK/build-tools/34.0.0/aapt2"
JAVA="${JAVA_HOME:+$JAVA_HOME/bin/}java"
bash scripts/ci_tools.sh "$TOOLS"
rm -rf "$OUT"; mkdir -p "$OUT/apks" "$OUT/assets"
for app in dashboard hub; do
  # the dashboard carries the platform test key for 설정 → 내비 → 내비 패치 (it signs the car's own patched navigation)
  python3 scripts/build.py "$app" --android-jar "$TOOLS/android.jar" --r8-jar "$TOOLS/r8.jar" --aapt2 "$AAPT2" --java "$JAVA" --out "$OUT/build-$app" \
    --platform-key "$TOOLS/platform.pk8" --platform-cert "$TOOLS/platform.x509.pem"
done
python3 scripts/sign_apk_v1_legacy.py --key "$TOOLS/platform.pk8" --cert "$TOOLS/platform.x509.pem" "$OUT/build-dashboard/dashboard-UNSIGNED.apk" "$OUT/apks/N-Dashboard-API17.apk"
python3 scripts/sign_apk_v1_legacy.py --key "$TOOLS/platform.pk8" --cert "$TOOLS/platform.x509.pem" "$OUT/build-hub/hub-UNSIGNED.apk" "$OUT/apks/My-Apps-API17.apk"
APKS="$OUT/apks" OUT="$OUT/vn-installer-android.apk" bash installer/android/build.sh
python3 scripts/package_installer.py --out "$OUT/assets" --apks "$OUT/apks" --android-apk "$OUT/vn-installer-android.apk"
python3 webapp/build.py --out "$OUT/assets"
# Keep the installable HTTPS app separate from the single-file preview.
python3 webapp/pwa.py --out "$OUT/pwa"
(cd "$OUT/assets" && shasum -a 256 vn-web-preview.html >> SHA256SUMS.txt)
# USB 업데이트 bundle, when the update key is given (UPDATE_KEY: its private half, PEM): listed in SHA256SUMS.txt too.
if [ -n "${UPDATE_KEY:-}" ]; then
  python3 scripts/usb_update.py --dashboard "$OUT/apks/N-Dashboard-API17.apk" --hub "$OUT/apks/My-Apps-API17.apk" \
    --key "$UPDATE_KEY" --cert "$TOOLS/platform.x509.pem" --out "$OUT/assets/vn-usb-update.zip"
  # 앱 업데이트 shows these before the download: docs/releases/v$VERSION.md, signed with the same key.
  NOTES=()
  if [ -f "docs/releases/v$VERSION.md" ]; then
    python3 scripts/release_notes.py --version "$VERSION" --key "$UPDATE_KEY" --out "$OUT/assets/vn-release-notes.bin"
    NOTES=("$OUT/assets/vn-release-notes.bin")
  fi
  mkdir -p "$OUT/check-ota"
  "${JAVA_HOME:+$JAVA_HOME/bin/}javac" -cp "$OUT/build-dashboard/classes" -d "$OUT/check-ota" pan/tests/BundleCheck.java
  "$JAVA" -cp "$OUT/build-dashboard/classes:$OUT/check-ota" com.veloster.dashboard.BundleCheck \
    "$OUT/assets/vn-usb-update.zip" "$VERSION" "$OUT/apks/N-Dashboard-API17.apk" "$OUT/apks/My-Apps-API17.apk" ${NOTES[@]+"${NOTES[@]}"}
  (cd "$OUT/assets" && shasum -a 256 vn-usb-update.zip ${NOTES[@]+vn-release-notes.bin} >> SHA256SUMS.txt)
fi
echo "release $VERSION:"; cat "$OUT/assets/SHA256SUMS.txt"
