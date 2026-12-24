#!/usr/bin/env python3
"""Require the complete requested release file set before writing its checksums. Does not publish anything."""
import argparse
import hashlib
from pathlib import Path

OTA = ("vn-usb-update.zip", "vn-release-notes.bin")
INSTALL = ("vn-installer-windows.zip", "vn-installer-mac.zip", "vn-installer-linux.zip",
           "vn-installer-android.apk", "vn-usb-tool-windows.zip", "vn-usb-tool-mac.zip",
           "vn-web-preview.html", "vn-receipt-ko.html")


def checksums(folder, full=False):
    folder = Path(folder)
    names = sorted(OTA + (INSTALL if full else ()))
    actual = {p.name for p in folder.iterdir()} - {"SHA256SUMS.txt"}
    if actual != set(names):
        raise ValueError(f"Release files differ: missing={sorted(set(names)-actual)}, unexpected={sorted(actual-set(names))}")
    for name in names:
        if not (folder/name).is_file() or (folder/name).stat().st_size == 0:
            raise ValueError("Empty or invalid release file: " + name)
    text = "".join(hashlib.sha256((folder/name).read_bytes()).hexdigest()+"  "+name+"\n" for name in names)
    (folder/"SHA256SUMS.txt").write_text(text, encoding="utf-8")


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--dir", type=Path, required=True)
    p.add_argument("--full-install", action="store_true")
    a = p.parse_args()
    checksums(a.dir, a.full_install)
