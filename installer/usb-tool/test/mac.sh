#!/usr/bin/env bash
# macOS end to end on a disk image (never a real disk): list, refuse FAT16, format FAT32, write a real release bundle,
# check, verify (fsck_msdos), eject.   usage: test/mac.sh TOOL vn-usb-update.zip
set -euo pipefail
TOOL="$1"; ZIP="$2"; T="$(mktemp -d)"
hdiutil create -size 100m -layout MBRSPUD -fs MS-DOS -volname VNTEST "$T/t.dmg" >/dev/null
D="$(hdiutil attach "$T/t.dmg" | awk 'NR==1{print $1}' | sed 's#/dev/##')"
cleanup() { hdiutil detach "/dev/$D" -force >/dev/null 2>&1 || true; rm -rf "$T"; }
trap cleanup EXIT
fail() { echo "FAIL: $*" >&2; exit 1; }
[ -z "$("$TOOL" list)" ] || fail "a disk image was listed without VN_USB_TOOL_ALLOW_IMAGE"
export VN_USB_TOOL_ALLOW_IMAGE="$D"
"$TOOL" list | grep -q "^$D	.*	FAT16	" || fail "list: $("$TOOL" list)"
if "$TOOL" write "$D" --zip "$ZIP"; then fail "wrote to FAT16"; fi
SIZE="$("$TOOL" list | awk -F'\t' -v d="$D" '$1==d{sub("size=","",$7); print $7}')"
if "$TOOL" format "$D"; then fail "formatted without --yes"; fi
if "$TOOL" format "$D" --yes; then fail "formatted without --size"; fi
if "$TOOL" format "$D" --yes --size 12345; then fail "formatted with a wrong size"; fi
"$TOOL" format "$D" --yes --size "$SIZE"
"$TOOL" list | grep -q "^$D	/Volumes/VNUPDATE	FAT32	" || fail "after format: $("$TOOL" list)"
"$TOOL" write "$D" --zip "$ZIP"
"$TOOL" check "$D"
[ -f /Volumes/VNUPDATE/vn-update/manifest.txt ] || fail "no manifest"
[ -z "$(find /Volumes/VNUPDATE -name '._*')" ] || fail "AppleDouble files left"
"$TOOL" list | grep -q "USB의 업데이트: ok" || fail "bundle not read back"
"$TOOL" eject "$D"
echo "PASS: macOS USB tool on a disk image"
