#!/usr/bin/env python3
"""Build an unsigned API17 APK from public sources. Never connects to a vehicle."""
import argparse
import hashlib
import json
import os
import re
from pathlib import Path
import shutil
import subprocess
import sys
import zipfile

from release_notes import for_version

FIXED_ZIP_TIME = (1980, 1, 1, 0, 0, 0)

ROOT = Path(__file__).resolve().parents[1]


def executable(value):
    found = shutil.which(str(value))
    if not found:
        raise SystemExit("Executable not found: " + str(value))
    return Path(found).resolve()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("app", choices=("dashboard", "hub"))
    parser.add_argument("--android-jar", required=True, type=Path)
    parser.add_argument("--r8-jar", required=True, type=Path)
    parser.add_argument("--aapt2", required=True)
    parser.add_argument("--java", default="java")
    parser.add_argument("--out", type=Path)
    # dashboard: 설정 → 내비 → 내비 패치 signs the head unit's own patched navigation with the platform *test* key the
    # factory navigation carries (public AOSP key, as scripts/ci_tools.sh fetches it). Without it the build works and
    # the pane says this build cannot install the patch.
    parser.add_argument("--platform-key", type=Path, help="AOSP platform.pk8 (dashboard, optional)")
    parser.add_argument("--platform-cert", type=Path, help="AOSP platform.x509.pem (dashboard, optional)")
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
    # 내비 패치 (com.veloster.navipatch): dexlib2 deodexes and rewrites the head unit's own navigation on the car
    libs = [ROOT / "third_party/dexlib2" / n for n in ("dexlib2-2.5.2.jar", "guava-27.1-android.jar", "failureaccess-1.0.1.jar")] \
        if args.app == "dashboard" else []
    app = ROOT / "apps" / args.app
    shared = ROOT / "shared" / "src"
    sources = sorted((app / "src").rglob("*.java"))
    abi = out / "compile-only-abi"
    abi.mkdir()
    stub_root = ROOT / "compile-stubs/src"
    stubs = sorted(stub_root.rglob("*.java") if args.app == "dashboard" else
                   (stub_root / "com/hkmc/setup").glob("VideoSetup*.java"))
    if args.app == "hub":
        stubs += sorted((stub_root / "com/hkmc/media").glob("*.java"))
    run("compile-abi", [javac, "-encoding", "UTF-8", "-source", "7", "-target", "7",
                        "-classpath", sdk, "-d", abi, *stubs])
    classpath = os.pathsep.join([str(sdk), str(abi)] + [str(l) for l in libs])
    if args.app == "dashboard":
        sources += sorted(shared.rglob("*.java"))   # with UsbDebugControl: 설정 → 정보 → USB 디버깅
        # Neon Drive is a dashboard page (NeonDrivePage); apps/neondrive holds its sources only, no app of its own.
        sources += sorted((ROOT / "apps/neondrive/src").rglob("*.java"))
        sources += sorted((ROOT / "webapp/src").rglob("*.java"))
        sources += sorted((ROOT / "pan/src").glob("*.java"))
        # Use the exact same verifier, key and installer as the USB update in My Apps.
        sources += sorted((ROOT / "apps/hub/src/com/veloster/carplayhub/usb").glob("*.java"))
    else:
        sources.append(shared / "com/veloster/vehicle/UsbDebugControl.java")
        sources.append(shared / "com/veloster/vehicle/DayPhase.java")
        sources += [shared / "com/veloster/vehicle" / name for name in ("VehicleEq.java", "MicomTone.java", "EqCurve.java", "PlaybackSession.java")]
        sources += sorted((shared / "com/veloster/i18n").rglob("*.java"))
        sources += sorted((shared / "com/veloster/diagnostics").rglob("*.java"))
    tracked = list(sources) + stubs + libs + [app / 'AndroidManifest.xml', Path(__file__).resolve()]
    tracked += [ROOT / "scripts/navipatch-shrink.pro"] if libs else []
    # Carry the notices in the installed apps too, including on differential OTA updates.
    notices = ["LICENSE", "NOTICE.md"]
    if args.app == "dashboard":
        notices += ["third_party/de22ev-ves/LICENSE.txt", "third_party/dexlib2/LICENSE-smali.txt",
                    "third_party/chakra-petch/OFL.txt"]
    for name in notices:
        tracked.append(ROOT / name)
        native_assets["assets/licenses/" + name] = (ROOT / name).read_bytes()
    bridge_root = app / "navi-bridge"
    if args.app == "dashboard":
        tracked += sorted(bridge_root.rglob("*.java"))
        # A release without the API 17 HTTPS transport must fail at build time.
        for dest, name, digest in [
            ("lib/armeabi-v7a/libvnnet.so", "libvnnet.so", "996934ecb39c512c40356766ad62eda53921556fd68ca31b51a72dba80ade46a"),
            ("assets/updates/ca.pem", "ca.crt", "796f1389bfea13c0ed78f663b765baaff54a508e5483786bd6ece73c5e3e3cbe"),
            ("assets/updates/THIRD_PARTY_NOTICES.txt", "THIRD_PARTY_NOTICES.txt", "0062bd81b8b6f444ff2b00b2a46f1fae8ed11b0da080e691807001dfc2c77e58"),
        ]:
            path = ROOT / "third_party/vnnet" / name
            tracked.append(path)
            data = path.read_bytes()
            if hashlib.sha256(data).hexdigest() != digest:
                raise ValueError("Check OTA transport input " + name)
            native_assets[dest] = data
        # 앱 업데이트 shows the new version's notes from the verified APK before installing (ReleaseNotes).
        version = re.search(r'android:versionName="([^"]+)"', (app / "AndroidManifest.xml").read_text()).group(1)
        notes = for_version(version)
        if notes:
            tracked.append(notes[0])
            native_assets["assets/updates/notes.txt"] = notes[1]
        tracked += sorted((ROOT / "third_party/receipt").glob("*"))
        tracked += sorted((ROOT / "webapp/assets").glob("*"))
        tracked += [ROOT / "webapp/webapp.py", ROOT / "webapp/ocr/pack.json", app / "art/n-performance.png", ROOT / "third_party/chakra-petch/OFL.txt"]
    tracked += sorted((app / 'res').rglob('*')) if (app / 'res').is_dir() else []
    tracked += sorted((app / 'assets').rglob('*')) if (app / 'assets').is_dir() else []
    source_hashes = {str(path.relative_to(ROOT)): hashlib.sha256(path.read_bytes()).hexdigest()
                     for path in tracked if path.is_file()}
    run("javac", [javac, "-encoding", "UTF-8", "-source", "7", "-target", "7",
                  "-classpath", classpath, "-d", classes, *sources])
    # Only app classes enter D8; compile-only OEM declarations never enter the APK.
    lib_inputs = []
    if libs:
        # only what com.veloster.navipatch reaches (about 6k of guava's and dexlib2's 23k methods), as class files
        shrink = out / "navipatch-libs.jar"
        run("navipatch-shrink", [java, "-cp", r8, "com.android.tools.r8.R8", "--classfile", "--lib", sdk,
                                 "--output", shrink, "--pg-conf", ROOT / "scripts/navipatch-shrink.pro",
                                 *sorted((classes / "com/veloster/navipatch").glob("*.class")), *libs])
        kept = out / "navipatch-libs-only.jar"   # the app's own classes come from classes/, once
        with zipfile.ZipFile(shrink) as src, zipfile.ZipFile(kept, "w") as dst:
            for e in src.infolist():
                if e.filename.endswith(".class") and not e.filename.startswith("com/veloster/"):
                    dst.writestr(e, src.read(e))
        lib_inputs = [kept]
    run("d8", [java, "-cp", r8, "com.android.tools.r8.D8", "--min-api", "17",
               "--lib", sdk, "--classpath", abi, "--output", out, *sorted(classes.rglob("*.class")), *lib_inputs])
    if args.app == "dashboard":
        # VnOsdBridge: the dashboard's code that goes into the patched navigation (compiled against declarations of the
        # navigation's classes, which never enter any dex), shipped as an asset for NaviPatcher.
        bridge = out / "navi-bridge"
        for d in ("stubs", "classes", "dex"):
            (bridge / d).mkdir(parents=True)
        run("bridge-stubs", [javac, "-encoding", "UTF-8", "-source", "7", "-target", "7", "-classpath", sdk,
                             "-d", bridge / "stubs", *sorted((bridge_root / "stubs").rglob("*.java"))])
        run("bridge-javac", [javac, "-encoding", "UTF-8", "-source", "7", "-target", "7",
                             "-classpath", os.pathsep.join((str(sdk), str(bridge / "stubs"))), "-d", bridge / "classes",
                             *sorted((bridge_root / "src").rglob("*.java"))])
        run("bridge-d8", [java, "-cp", r8, "com.android.tools.r8.D8", "--min-api", "17", "--lib", sdk,
                          "--classpath", bridge / "stubs", "--output", bridge / "dex", *sorted((bridge / "classes").rglob("*.class"))])
        sys.path.insert(0, str(ROOT / "webapp"))
        from webapp import home_assets, vehicle_assets
        car_assets = {**home_assets(), **vehicle_assets(ROOT)}
        for name, data in car_assets.items():
            native_assets["assets/nweb/" + name] = data
        native_assets["assets/navipatch/bridge.dex"] = (bridge / "dex" / "classes.dex").read_bytes()
        if args.platform_key and args.platform_cert:
            native_assets["assets/navipatch/platform.pk8"] = args.platform_key.read_bytes()
            native_assets["assets/navipatch/platform.x509.pem"] = args.platform_cert.read_bytes()
    dex = out / "classes.dex"
    if dex.read_bytes()[:8] != b"dex\n035\0":
        raise SystemExit("Unexpected DEX version; API17 requires DEX035")
    if list(out.glob("classes[2-9]*.dex")):
        raise SystemExit("Multidex output is not supported by this build")
    resources = []
    if (app / "res").is_dir():
        # --no-crunch: PNGs go in as they are. aapt2's PNG re-encoding differs between its macOS and Linux builds (v1.16.0:
        # My Apps' icon made the Linux rebuild differ from the macOS release), so a re-encoded PNG is not reproducible.
        run("resources", [aapt2, "compile", "--no-crunch", "--dir", app / "res", "-o", out / "resources.zip"])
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
            archive.writestr(entry(name, zipfile.ZIP_STORED if name.endswith(".gz") else zipfile.ZIP_DEFLATED), data)
    if args.app == "dashboard":
        # Check the shipped APK itself so packaging omissions fail the build.
        with zipfile.ZipFile(target) as apk:
            classes_dex = apk.read("classes.dex")
            for component in ("WebSession", "AutoPan", "InternetRecovery", "PanPanel", "SetupGuide",
                              "Ota", "OtaScreen", "ReleaseFile", "ReleaseHttp", "OtaHop"):
                if ("Lcom/veloster/dashboard/" + component + ";").encode() not in classes_dex:
                    raise SystemExit("Missing dashboard component: " + component)
            for name in ("lib/armeabi-v7a/libvnnet.so", "assets/updates/ca.pem",
                         "assets/updates/THIRD_PARTY_NOTICES.txt", *(["assets/updates/notes.txt"] if notes else []),
                         *("assets/nweb/" + key for key in car_assets)):
                if apk.read(name) != native_assets[name]:
                    raise SystemExit("Missing or different dashboard asset: " + name)
    with zipfile.ZipFile(target) as apk:
        for name in notices:
            if apk.read("assets/licenses/" + name) != (ROOT / name).read_bytes():
                raise ValueError("Missing or different license " + name)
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
