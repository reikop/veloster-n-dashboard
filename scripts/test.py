#!/usr/bin/env python3
"""Run synthetic host tests without Android, private logs, network or ADB."""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", default="java")
    args = parser.parse_args()
    found = shutil.which(args.java)
    if not found:
        raise SystemExit("JDK 17 java is required")
    java = Path(found).resolve()
    javac = java.with_name("javac.exe" if os.name == "nt" else "javac")
    hub = ROOT / "apps/hub/src/com/veloster/carplayhub"
    sources = [ROOT / "shared/src/com/veloster/vehicle/Telemetry.java", ROOT / "shared/src/com/veloster/vehicle/Fmt.java",
               ROOT / "shared/src/com/veloster/i18n/UiText.java",
               ROOT / "apps/dashboard/src/com/veloster/dashboard/HscanFrameDecoder.java",
               ROOT / "apps/dashboard/src/com/veloster/dashboard/TyrePoll.java",
               ROOT / "apps/dashboard/src/com/veloster/dashboard/NaviOsdRequest.java", ROOT / "apps/dashboard/src/com/veloster/dashboard/OsdSlots.java",
               ROOT / "shared/src/com/veloster/vehicle/OsdSkin.java", ROOT / "shared/src/com/veloster/vehicle/NaviTurn.java",
               ROOT / "shared/src/com/veloster/vehicle/NaviLanes.java", ROOT / "shared/src/com/veloster/vehicle/NaviSafety.java",
               ROOT / "shared/src/com/veloster/vehicle/RoadAhead.java"]
    neon = ROOT / "apps/neondrive/src/com/veloster/neondrive"
    sources += [neon / (name + ".java") for name in ("DriveSignals", "DriveModel", "DriveFeed", "CarPaint", "Theme", "SolarClock", "PixelFont")]
    sources += [hub / (name + ".java") for name in ("RadioTrial", "BluetoothSession", "RebootRequest", "QuickEntryPolicy", "BrightnessProfiles")]
    tests = sorted((ROOT / "tests").glob("*Test.java"))
    sources += [ROOT / "shared/src/com/veloster/diagnostics/ErrorLog.java", ROOT / "shared/src/com/veloster/vehicle/DashboardPage.java", ROOT / "shared/src/com/veloster/vehicle/HeaderClock.java",
                ROOT / "shared/src/com/veloster/vehicle/TaxiMeter.java"]
    # Pure-Java parts ported from the i30 PD build (sung9155/i30-pd-dashboard, MIT) and their tests.
    sources += [ROOT / "shared/src/com/veloster/vehicle" / (name + ".java") for name in
                ("NaviTrip", "RacerGauges", "EcoReadings", "DashMotion", "DragTrace", "DragBoard", "DeckMotion", "PlaybackSession", "AmpSpectrum", "VehicleEq", "EqCurve", "AmpEq", "AmpQueue", "TapePalette", "GuideLayout", "MediaState", "FloatBounds", "OverviewLayout", "VehicleProfile", "ShiftGuide", "Theme", "Records", "SettingsBackup", "DriveStats", "GearRatios", "ShiftCoach", "RevMatch", "SpeedSource", "DayNight", "DayPhase", "Tiles", "TaxiTariff", "TaxiZones", "TaxiZoneData", "DriveModes", "SpeedChime")]
    # 설정 → 글꼴: the font reader and the system font change (FontManager runs it on the head unit).
    sources += [ROOT / "shared/src/com/veloster/vehicle" / (name + ".java") for name in ("FontFile", "SystemFonts", "BundledFonts", "RpmProjection", "EngineSynth", "EngineSamplePack", "ExhaustEngine", "LoopEngine", "SourceTone", "RevPreview", "SoundSettings", "SoundYield")]
    # Circuit screen: the circuits (OpenStreetMap, ODbL), lap detection and the lap clock (i30 PD build v1.17.7).
    sources += [ROOT / "shared/src/com/veloster/vehicle" / (name + ".java") for name in ("Circuits", "DriveRoad", "DriveBoard", "RankingRefresh", "DriveData", "CircuitData", "CircuitLap", "GpsFix", "CircuitSession", "CornerPeaks", "LapTimer", "TrackPath", "LapBoard", "LapLog", "CourseRecorder", "NmeaGps")]
    # 내 차 (3D car): the mesh reader and the lamp / steering state.
    sources += [ROOT / "apps/dashboard/src/com/veloster/car3d" / (name + ".java") for name in ("CarModel", "CarState", "CarScene", "PlateText", "CarCamera", "CarFrameGate")]
    # USB 업데이트: the signed bundle manifest and the APK checks My Apps runs before installing.
    sources += [ROOT / "apps/hub/src/com/veloster/carplayhub/usb/UsbBundle.java"]
    # 휴대폰 OTA: rebuilding the new APK from the installed one with only the changed ranges fetched.
    sources += [ROOT / "pan/src/ApkDelta.java", ROOT / "pan/src/ReleaseFile.java", ROOT / "apps/hub/src/com/veloster/carplayhub/usb/UsbUpdateKey.java"]
    sources += [ROOT / "pan/src" / (name + ".java") for name in ("ReleaseHttp","ReleaseNotes","InternetUsage","InstallOrder")]
    sources.append(ROOT / "pan/tests/OtaCheck.java")
    # 내비 패치: the patch maker and the V1 signer, with dexlib2 (third_party/dexlib2)
    sources += [ROOT / "apps/dashboard/src/com/veloster/navipatch" / (name + ".java") for name in ("NaviPatcher", "NaviMapPatch", "ApkV1Signer", "ManifestVersion", "BluetoothPatcher", "ArscBools", "QrCode", "DiagReport")]
    sources += [ROOT / "webapp/src/LocalQr.java"]   # DiagReportTest compares the two QR encoders
    sources += [ROOT / "apps/dashboard/src/com/veloster/dashboard/NaviRecord.java"]
    libs = os.pathsep.join(str(ROOT / "third_party/dexlib2" / n) for n in ("dexlib2-2.5.2.jar", "guava-27.1-android.jar", "failureaccess-1.0.1.jar"))
    sources += [ROOT / "apps/dashboard/src/com/veloster/dashboard/WebVault.java"]
    sources += [ROOT / "apps/dashboard/src/com/veloster/dashboard/RearPipPolicy.java"]
    sources += [ROOT / "apps/dashboard/navi-bridge/src/com/mnsoft/navi/VnMapPace.java", ROOT / "tests/map-pace/NaviConfig.java"]
    sources += tests
    with tempfile.TemporaryDirectory(prefix="vn-public-tests-") as temporary:
        subprocess.run([str(javac), "-encoding", "UTF-8", "-nowarn", "-cp", libs, "-d", temporary,
                        *map(str, sources)], check=True)
        subprocess.run([str(java), "-ea", "-cp", temporary, "com.veloster.dashboard.OtaCheck",
                        str(ROOT / "pan/tests/release-1.18.1-prefix.b64")], check=True)
        for test in tests:
            head = test.read_text(encoding="utf-8").lstrip()
            pkg = head.split(";", 1)[0].split()[1] + "." if head.startswith("package ") else ""
            cls = pkg + test.stem
            subprocess.run([str(java), "-ea", "-Dvn.root=" + str(ROOT), "-cp", temporary + os.pathsep + libs, cls], check=True)
    print("PASS: " + str(len(tests)) + " synthetic host test programs. Vehicle operation is outside this scope.")


if __name__ == "__main__":
    main()
