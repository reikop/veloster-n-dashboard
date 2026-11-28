#!/usr/bin/env python3
"""Build an unsigned API17 APK from public sources. Never connects to a vehicle."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import zipfile

FIXED_ZIP_TIME = (1980, 1, 1, 0, 0, 0)

ROOT = Path(__file__).resolve().parents[1]


def executable(value):
    found = shutil.which(str(value))
    if not found:
        raise SystemExit("Executable not found: " + str(value))
    return Path(found).resolve()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("app", choices=("dashboard", "hub", "neondrive"))
    parser.add_argument("--android-jar", required=True, type=Path)
    parser.add_argument("--r8-jar", required=True, type=Path)
    parser.add_argument("--aapt2", required=True)
    parser.add_argument("--java", default="java")
    parser.add_argument("--out", type=Path)
    args = parser.parse_args()
    native_assets = {}

    subprocess.run([sys.executable, str(ROOT / "scripts/generate_translations.py"), "--check"], check=True)
    java = executable(args.java)
    javac = executable(java.with_name("javac.exe" if os.name == "nt" else "javac"))
    aapt2 = executable(args.aapt2)
    sdk, r8 = args.android_jar.resolve(), args.r8_jar.resolve()
    for path in (sdk, r8):
        if not path.is_file():
            raise SystemExit("Required external tool file not found: " + str(path))
    out = (args.out or ROOT / "build" / args.app).resolve()
    out.mkdir(parents=True, exist_ok=False)

    def run(label, command):
        result = subprocess.run([str(part) for part in command], capture_output=True)
        log = out / (label + ".log")
        log.write_bytes(result.stdout + result.stderr)
        if result.returncode:
            raise SystemExit(label + " failed; see " + str(log))

    classes = out / "classes"
    classes.mkdir()
    app = ROOT / "apps" / args.app
    shared = ROOT / "shared" / "src"
    sources = sorted((app / "src").rglob("*.java"))
    classpath = str(sdk)
    if args.app in ("dashboard", "neondrive"):
        abi = out / "compile-only-abi"
        abi.mkdir()
        stubs = sorted((ROOT / "compile-stubs" / "src").rglob("*.java"))
        run("compile-abi", [javac, "-encoding", "UTF-8", "-source", "7", "-target", "7",
                            "-classpath", sdk, "-d", abi, *stubs])
        classpath = os.pathsep.join((str(sdk), str(abi)))
        if args.app == "dashboard":
            sources += sorted(shared.rglob("*.java"))   # with UsbDebugControl: 설정 → 정보 → USB 디버깅
            # Neon Drive runs as a dashboard page too (NeonDrivePage); its standalone activity stays in its own app.
            sources += sorted(p for p in (ROOT / "apps/neondrive/src").rglob("*.java") if p.name != "NeonDriveActivity.java")
        else:
            # neondrive: passive hscand socket, compile-only OEM listener ABI (gear) and the shared
            # now-playing receiver (OEM media widget broadcasts) with its artwork decoder.
            sources += [shared / "com/veloster/vehicle" / (n + ".java") for n in ("MediaState", "MediaReceiver", "ArtworkLoader")]
    else:
        sources.append(shared / "com/veloster/vehicle/UsbDebugControl.java")
        sources += sorted((shared / "com/veloster/i18n").rglob("*.java"))
        sources += sorted((shared / "com/veloster/diagnostics").rglob("*.java"))
    tracked = list(sources) + [app / 'AndroidManifest.xml', Path(__file__).resolve()]
    tracked += sorted((app / 'res').rglob('*')) if (app / 'res').is_dir() else []
    tracked += sorted((app / 'assets').rglob('*')) if (app / 'assets').is_dir() else []
    source_hashes = {str(path.relative_to(ROOT)): hashlib.sha256(path.read_bytes()).hexdigest()
                     for path in tracked if path.is_file()}
    run("javac", [javac, "-encoding", "UTF-8", "-source", "7", "-target", "7",
                  "-classpath", classpath, "-d", classes, *sources])
    # Only app classes enter D8; compile-only OEM declarations never enter the APK.
    run("d8", [java, "-cp", r8, "com.android.tools.r8.D8", "--min-api", "17",
               "--lib", sdk, "--output", out, *sorted(classes.rglob("*.class"))])
    dex = out / "classes.dex"
    if dex.read_bytes()[:8] != b"dex\n035\0":
        raise SystemExit("Unexpected DEX version; API17 requires DEX035")
    if list(out.glob("classes[2-9]*.dex")):
        raise SystemExit("Multidex output is not supported by this build")
    resources = []
    if (app / "res").is_dir():
        run("resources", [aapt2, "compile", "--dir", app / "res", "-o", out / "resources.zip"])
        resources = ["--auto-add-overlay", "-R", out / "resources.zip"]
    if (app / "assets").is_dir():   # dashboard: the fonts offered in 설정 → 글꼴 (BundledFonts)
        resources += ["-A", app / "assets"]
    run("manifest", [aapt2, "link", "-I", sdk, "--manifest", app / "AndroidManifest.xml", *resources,
                     "--min-sdk-version", "17", "--target-sdk-version", "17", "-o", out / "base.apk"])
    target = out / (args.app + "-UNSIGNED.apk")
    # Reproducible output: every entry gets one fixed timestamp. aapt2 stamps entries in the local time zone and a
    # plain write() would stamp classes.dex with the build time, so the same sources gave different APK bytes on a
    # KST Mac and the UTC release runner (SECURITY.md).
    def entry(name, compress_type, external_attr=0o100644 << 16):
        info = zipfile.ZipInfo(name, date_time=FIXED_ZIP_TIME)
        info.compress_type, info.external_attr = compress_type, external_attr
        return info
    with zipfile.ZipFile(out / "base.apk") as source, zipfile.ZipFile(target, "w") as archive:
        for item in source.infolist():
            archive.writestr(entry(item.filename, item.compress_type, item.external_attr), source.read(item))
        archive.writestr(entry("classes.dex", zipfile.ZIP_DEFLATED), dex.read_bytes())
        for name,data in native_assets.items():
            archive.writestr(entry(name, zipfile.ZIP_DEFLATED), data)
    for name, digest in source_hashes.items():
        if hashlib.sha256((ROOT / name).read_bytes()).hexdigest() != digest:
            raise SystemExit('Source changed during build: ' + name)
    report = {'passed': True, 'app': args.app, 'min_api': 17, 'source_hashes': source_hashes,
              'unsigned_apk_sha256': hashlib.sha256(target.read_bytes()).hexdigest(),
              'dex_sha256': hashlib.sha256(dex.read_bytes()).hexdigest(),
              'native_assets': {name: hashlib.sha256(data).hexdigest() for name, data in native_assets.items()},
              'runtime_verified_by_this_build': False, 'vehicle_accessed': False}
    (out / 'build-manifest.json').write_text(json.dumps(report, indent=2) + '\n')
    print("Created unsigned APK: " + str(target))
    print("Not installable as-is. See docs/BUILD.md for API17 signing and vehicle compatibility limits.")


if __name__ == "__main__":
    main()
