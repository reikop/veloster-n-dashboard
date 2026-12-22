#!/usr/bin/env python3
"""Rebuild the two car APKs from this checkout and compare them byte for byte with a published release.

The car APKs (N-Dashboard-API17.apk, My-Apps-API17.apk) are built from these sources with pinned tools
(scripts/ci_tools.sh checks every download's SHA-256) and V1-signed with the *public* AOSP platform test key, whose
RSA signature is deterministic. So anyone can make the identical files, and a matching SHA-256 shows the released APK
holds exactly this source code and nothing else. Background and limits: SECURITY.md.

usage:
  reproduce.py --aapt2 PATH [--release vX.Y.Z | --bundle bundle.txt] [--tools DIR] [--out DIR] [--java JAVA]

  --release vX.Y.Z  check the OTA archive against SHA256SUMS.txt and compare the two enclosed APKs.
                    For older releases without OTA, check the Linux installer and its bundle.txt instead.
  --bundle FILE     compare with a bundle.txt you already have (e.g. unpacked from any installer ZIP)
  neither           only build and print the hashes

  Check out the release's tag first (git checkout vX.Y.Z): other sources give other bytes.
  Exit status: 0 identical, 1 different or failed. Releases from v1.16.0 on are reproducible; v1.15.0 and earlier
  stamped build times into the APK and cannot be matched byte for byte.

Needs python3, JDK 17 (javac), openssl, curl and aapt2 from Android SDK build-tools 34.0.0. Never connects to a vehicle.
"""
import argparse
import hashlib
import io
import os
import subprocess
import sys
import tempfile
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
REPO = "reikop/veloster-n-dashboard"
APPS = (("dashboard", "N-Dashboard-API17.apk"), ("hub", "My-Apps-API17.apk"))


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def read_bundle(text):
    """bundle.txt (scripts/apk_info.py): file, package, versionCode, versionName, sha256 per line; # comments."""
    out = {}
    for line in text.splitlines():
        if line.strip() and not line.startswith("#"):
            fields = line.split("\t")
            out[fields[0]] = fields[4].strip().lower()
    return out


def fetch(url):
    with urllib.request.urlopen(url, timeout=120) as response:
        return response.read()


def release_bundle(tag):
    base = "https://github.com/%s/releases/download/%s/" % (REPO, tag)
    sums = fetch(base + "SHA256SUMS.txt").decode("utf-8")
    listed = {name.strip(): digest.lower() for digest, name in (l.split(None, 1) for l in sums.splitlines() if l.strip())}
    if "vn-usb-update.zip" in listed:
        archive = fetch(base + "vn-usb-update.zip")
        if listed["vn-usb-update.zip"] != sha256(archive):
            raise SystemExit("vn-usb-update.zip does not match the release's SHA256SUMS.txt")
        with zipfile.ZipFile(io.BytesIO(archive)) as z:
            hashes = {}
            for app, name in APPS:
                path = "vn-update/" + app + ".apk"
                if z.namelist().count(path) != 1:
                    raise SystemExit("Expected exactly one " + path)
                hashes[name] = sha256(z.read(path))
            return hashes
    archive = fetch(base + "vn-installer-linux.zip")
    if listed.get("vn-installer-linux.zip") != sha256(archive):
        raise SystemExit("vn-installer-linux.zip does not match the release's SHA256SUMS.txt")
    with zipfile.ZipFile(io.BytesIO(archive)) as z:
        bundle = read_bundle(z.read("bundle.txt").decode("utf-8"))
        for name in bundle:   # bundle.txt describes the APKs right beside it
            if sha256(z.read(name)) != bundle[name]:
                raise SystemExit("%s in the release ZIP does not match its bundle.txt" % name)
    return bundle


def build(args, out):
    tools = args.tools.resolve()
    subprocess.run(["bash", str(ROOT / "scripts/ci_tools.sh"), str(tools)], check=True, stdout=subprocess.DEVNULL)
    hashes = {}
    for app, name in APPS:
        subprocess.run([sys.executable, str(ROOT / "scripts/build.py"), app, "--android-jar", str(tools / "android.jar"),
                        "--r8-jar", str(tools / "r8.jar"), "--aapt2", str(args.aapt2), "--java", args.java,
                        "--out", str(out / ("build-" + app)),
                        # as scripts/build_release.sh: the dashboard carries the platform test key for 설정 → 내비 → 내비 패치
                        "--platform-key", str(tools / "platform.pk8"), "--platform-cert", str(tools / "platform.x509.pem")],
                       check=True, stdout=subprocess.DEVNULL)
        signed = out / name
        subprocess.run([sys.executable, str(ROOT / "scripts/sign_apk_v1_legacy.py"), "--key", str(tools / "platform.pk8"),
                        "--cert", str(tools / "platform.x509.pem"), str(out / ("build-" + app) / (app + "-UNSIGNED.apk")),
                        str(signed)], check=True, stdout=subprocess.DEVNULL)
        hashes[name] = sha256(signed.read_bytes())
    return hashes


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--aapt2", required=True, type=Path, help="aapt2 from Android SDK build-tools 34.0.0")
    p.add_argument("--java", default=os.path.join(os.environ["JAVA_HOME"], "bin", "java") if os.environ.get("JAVA_HOME") else "java")
    p.add_argument("--tools", type=Path, default=ROOT / "build/ci-tools", help="pinned build inputs (scripts/ci_tools.sh)")
    p.add_argument("--out", type=Path, help="keep the rebuilt APKs here (default: a temporary folder)")
    source = p.add_mutually_exclusive_group()
    source.add_argument("--release", metavar="vX.Y.Z")
    source.add_argument("--bundle", type=Path)
    a = p.parse_args()

    expected = release_bundle(a.release) if a.release else read_bundle(a.bundle.read_text("utf-8")) if a.bundle else None
    with tempfile.TemporaryDirectory(prefix="vn-reproduce-") as tmp:
        out = a.out.resolve() if a.out else Path(tmp)
        out.mkdir(parents=True, exist_ok=True)
        rebuilt = build(a, out)
    same = True
    for _, name in APPS:
        if expected is None:
            print("%s  %s" % (rebuilt[name], name))
            continue
        ok = expected.get(name) == rebuilt[name]
        same &= ok
        print("%s %s\n  rebuilt   %s\n  published %s" % ("IDENTICAL" if ok else "DIFFERENT", name, rebuilt[name], expected.get(name)))
    if expected is not None:
        print("All car APKs are byte-identical to the published ones." if same else "The rebuilt APKs differ.")
    return 0 if same else 1


if __name__ == "__main__":
    try:
        sys.exit(main())
    except (OSError, ValueError, KeyError, IndexError, zipfile.BadZipFile, subprocess.CalledProcessError) as error:
        print("FAIL: " + str(error), file=sys.stderr)
        sys.exit(1)
