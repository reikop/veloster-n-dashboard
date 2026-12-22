#!/usr/bin/env python3
"""Check both vehicle app versions against the OTA tag. First-install packages stay at v1.20.5."""
import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
INSTALLER_VERSION = "1.20.5"
APP_SOURCES = {
    "apps/dashboard/AndroidManifest.xml": r'android:versionName="([^"]+)"',
    "apps/hub/AndroidManifest.xml": r'android:versionName="([^"]+)"',
}
INSTALLERS = {
    "installer/android/src/com/veloster/installer/Flow.java": r'static final String VERSION = "([^"]+)"',
    "installer/install.ps1": r"\$InstallerVersion = '([^']+)'",
    "installer/설치.command": r"^INSTALLER_VERSION='([^']+)'",
}


def versions(sources):
    found = {}
    for rel, pattern in sources.items():
        m = re.search(pattern, (ROOT / rel).read_text(encoding="utf-8-sig"), re.M)
        found[rel] = m.group(1) if m else None
    return found


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--tag")
    args = p.parse_args()
    # The shipped phone installer reads Flow.VERSION from main when checking for updates.
    for path, value in versions(INSTALLERS).items():
        if value != INSTALLER_VERSION:
            sys.exit(f"{path}: expected the last published installer {INSTALLER_VERSION}, got {value}")
    found = versions(APP_SOURCES)
    names = set(found.values())
    bad = [f"{rel}: {v}" for rel, v in found.items() if v is None or not re.fullmatch(r"\d+\.\d+\.\d+", v)]
    if bad or len(names) != 1:
        sys.exit("versions differ or are not MAJOR.MINOR.PATCH:\n  " + "\n  ".join(f"{r}: {v}" for r, v in found.items()))
    version = names.pop()
    if args.tag is not None and args.tag != "v" + version:
        sys.exit(f"tag {args.tag} does not match the source version {version} (expected v{version})")
    print(version)


if __name__ == "__main__":
    main()
