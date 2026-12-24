#!/usr/bin/env python3
"""Check car versions and the installer baseline. v1.20.10 refreshes the full install packages."""
import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
INSTALLER_VERSION = "1.20.5"
FULL_INSTALL_VERSION = "1.20.10"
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


def installer_version(version):
    return FULL_INSTALL_VERSION if tuple(map(int, version.split("."))) >= tuple(map(int, FULL_INSTALL_VERSION.split("."))) else INSTALLER_VERSION


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--tag")
    args = p.parse_args()
    found = versions(APP_SOURCES)
    names = set(found.values())
    bad = [f"{rel}: {v}" for rel, v in found.items() if v is None or not re.fullmatch(r"\d+\.\d+\.\d+", v)]
    if bad or len(names) != 1:
        sys.exit("versions differ or are not MAJOR.MINOR.PATCH:\n  " + "\n  ".join(f"{r}: {v}" for r, v in found.items()))
    version = names.pop()
    # Keep the published baseline until release preparation reaches the next complete install version.
    expected = installer_version(version)
    for path, value in versions(INSTALLERS).items():
        if value != expected:
            sys.exit(f"{path}: expected installer {expected} for car version {version}, got {value}")
    if args.tag is not None and args.tag != "v" + version:
        sys.exit(f"tag {args.tag} does not match the source version {version} (expected v{version})")
    print(version)


if __name__ == "__main__":
    main()
