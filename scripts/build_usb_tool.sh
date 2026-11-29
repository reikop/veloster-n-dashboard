#!/usr/bin/env bash
# USB 도구 (installer/usb-tool, Go) release ZIPs:
#   vn-usb-tool-windows.zip  N계기판USB.exe (amd64, its own WebView2 window, icon and administrator manifest from
#                            installer/usb-tool/winres via go-winres)
#   vn-usb-tool-mac.zip      "N 계기판 USB.app" (universal arm64+amd64, its own WKWebView window through cgo, ad-hoc
#                            signed; macOS only: clang, lipo, codesign)
# The tool updates itself from these two files (selfupdate.Asset/Entry name them). Builds are -trimpath with an empty
# build id, and the ZIPs have fixed timestamps.
# env: VERSION (default: scripts/check_versions.py), OUT (default build/usb-tool), GO (default go)
# Never connects to a vehicle.
set -euo pipefail
REPO="$(cd "$(dirname "$0")/.." && pwd)"; cd "$REPO"
VERSION="${VERSION:-$(python3 scripts/check_versions.py)}"
OUT="${OUT:-$REPO/build/usb-tool}"; GO="${GO:-go}"
case "$OUT" in /*) ;; *) OUT="$REPO/$OUT" ;; esac   # the Go builds run inside installer/usb-tool: a relative OUT would land there
SRC="$REPO/installer/usb-tool"; W="$OUT/work"
rm -rf "$OUT"; mkdir -p "$W"
LD="-s -w -buildid= -X main.version=$VERSION"
build() { (cd "$SRC" && CGO_ENABLED="${CGO:-0}" GOOS="$1" GOARCH="$2" "$GO" build -trimpath -buildvcs=false -ldflags "$LD ${3:-}" -o "$4" .); }

# Windows resources (icon #1, manifest: administrator, per-monitor DPI) as a .syso next to the sources, for this build only
(cd "$SRC" && "$GO" run github.com/tc-hib/go-winres@v0.3.3 make --in winres/winres.json --out rsrc --arch amd64)
trap 'rm -f "$SRC"/rsrc_windows_*.syso' EXIT
build windows amd64 "-H windowsgui" "$W/N계기판USB.exe"
rm -f "$SRC"/rsrc_windows_*.syso
python3 - "$OUT/vn-usb-tool-windows.zip" "$W/N계기판USB.exe" "N계기판USB.exe" <<'PY'
import sys, zipfile
out, src, name = sys.argv[1:]
with zipfile.ZipFile(out, "w") as z:
    i = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0)); i.external_attr = 0o100755 << 16; i.compress_type = zipfile.ZIP_DEFLATED
    z.writestr(i, open(src, "rb").read())
PY

if [ "$(uname)" = Darwin ]; then
  export MACOSX_DEPLOYMENT_TARGET="${MACOSX_DEPLOYMENT_TARGET:-11.0}"   # the oldest macOS the Go toolchain in go.mod supports
  CGO=1 build darwin arm64 "" "$W/arm64"; CGO=1 build darwin amd64 "" "$W/amd64"
  APP="$W/N 계기판 USB.app"; mkdir -p "$APP/Contents/MacOS" "$APP/Contents/Resources"
  lipo -create -output "$APP/Contents/MacOS/vn-usb-tool" "$W/arm64" "$W/amd64"
  cp installer/icon/installer.icns "$APP/Contents/Resources/app.icns"
  # No version in Info.plist: a self-update swaps only the executable, and the bundle seal must still match.
  cat > "$APP/Contents/Info.plist" <<'PLIST'
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
<key>CFBundleExecutable</key><string>vn-usb-tool</string>
<key>CFBundleIdentifier</key><string>com.veloster.usbtool</string>
<key>CFBundleName</key><string>N 계기판 USB</string>
<key>CFBundleDisplayName</key><string>N 계기판 USB</string>
<key>CFBundleIconFile</key><string>app.icns</string>
<key>CFBundlePackageType</key><string>APPL</string>
<key>LSMinimumSystemVersion</key><string>11.0</string>
<key>NSHighResolutionCapable</key><true/>
<key>NSAppTransportSecurity</key><dict><key>NSAllowsLocalNetworking</key><true/></dict>
</dict></plist>
PLIST
  plutil -lint "$APP/Contents/Info.plist" >/dev/null
  xattr -cr "$APP" 2>/dev/null || true
  codesign --force --deep --sign - "$APP" 2>/dev/null
  codesign --verify --deep --strict "$APP"
  python3 - "$OUT/vn-usb-tool-mac.zip" "$APP" <<'PY'
import os, sys, unicodedata, zipfile
out, app = sys.argv[1:]
top = os.path.dirname(app)
with zipfile.ZipFile(out, "w") as z:
    for d, dirs, files in os.walk(app):
        dirs.sort()
        for f in sorted(files):
            p = os.path.join(d, f)
            name = unicodedata.normalize("NFC", os.path.relpath(p, top))   # the tool looks the executable up by its NFC name
            i = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0)); i.external_attr = (0o100000 | (os.stat(p).st_mode & 0o777)) << 16
            i.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(i, open(p, "rb").read())
PY
fi
rm -rf "$W"
(cd "$OUT" && for f in vn-usb-tool-*.zip; do shasum -a 256 "$f"; done)
