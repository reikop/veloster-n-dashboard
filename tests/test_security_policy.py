"""The security claims in SECURITY.md, checked on every push: each app's Android permissions are exactly the listed
ones, local PAN sockets are isolated from native updates and privileged helpers are explicitly listed. Changing any of this fails CI until SECURITY.md and this list are updated together, in public."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
P = "android.permission."

# Must match the permission tables in SECURITY.md / SECURITY_ko.md.
PERMISSIONS = {
    "apps/dashboard/AndroidManifest.xml": {
        "INTERNET", "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "SYSTEM_ALERT_WINDOW", "RECEIVE_BOOT_COMPLETED",
        "RECORD_AUDIO", "CAMERA", "ACCESS_FINE_LOCATION", "REBOOT", "BLUETOOTH", "BLUETOOTH_ADMIN", "INSTALL_PACKAGES"},
    "apps/hub/AndroidManifest.xml": {
        "MODIFY_AUDIO_SETTINGS", "ACCESS_WIFI_STATE", "CHANGE_WIFI_STATE", "ACCESS_NETWORK_STATE", "BLUETOOTH", "BLUETOOTH_ADMIN",
        "WRITE_EXTERNAL_STORAGE", "REBOOT", "RECEIVE_BOOT_COMPLETED", "SYSTEM_ALERT_WINDOW", "FOREGROUND_SERVICE",
        "INSTALL_PACKAGES"},
    "installer/android/AndroidManifest.xml": {"INTERNET", "REQUEST_INSTALL_PACKAGES"},
}
CAR_SOURCES = ("apps", "shared")
# Network clients, downloads, dynamic code and native code. LocalSocket (the head unit's own hscand socket) and
# java.net.SocketTimeoutException (its read timeout) are not network access; NetworkInterface/InetAddress only list
# the head unit's own interface addresses for My Apps' diagnostics.
FORBIDDEN = re.compile(
    r"java\.net\.(URL|URLConnection|HttpURLConnection|Socket\b|ServerSocket|DatagramSocket|URI)|javax\.net|"
    r"org\.apache\.http|android\.net\.http|WebView|DownloadManager|DexClassLoader|PathClassLoader|"
    r"InMemoryDexClassLoader|System\.load(Library)?\(|Runtime\.getRuntime\(\)\.exec")
# The only process the car apps start: the OEM setuid helper, one place in the source (FontManager.root), for
# 설정 → 글꼴 and 설정 → 내비 → 내비 패치.
ROOT_USE = ("shared/src/com/veloster/vehicle/FontManager.java",)


def declared(manifest):
    text = (ROOT / manifest).read_text("utf-8")
    return {m[len(P):] if m.startswith(P) else m
            for m in re.findall(r'<uses-permission\s+android:name="([^"]+)"', text)}


def java_files(*dirs):
    for d in dirs:
        yield from sorted((ROOT / d).rglob("*.java"))


class SecurityPolicyTest(unittest.TestCase):
    def test_permissions_are_exactly_the_documented_ones(self):
        for manifest, expected in PERMISSIONS.items():
            with self.subTest(manifest=manifest):
                self.assertEqual(declared(manifest), expected)

    def test_every_app_manifest_is_listed(self):
        found = {str(p.relative_to(ROOT)) for d in ("apps", "installer") for p in (ROOT / d).rglob("AndroidManifest.xml")}
        self.assertEqual(found, set(PERMISSIONS))

    def test_only_dashboard_has_car_internet_permission(self):
        for manifest in PERMISSIONS:
            if manifest.startswith("apps/") and manifest != "apps/dashboard/AndroidManifest.xml":
                self.assertNotIn("INTERNET", declared(manifest), manifest)

    def test_network_code_stays_in_webapp(self):
        hits = []
        for path in java_files(*CAR_SOURCES):
            for n, line in enumerate(path.read_text("utf-8").splitlines(), 1):
                if FORBIDDEN.search(line):
                    hits.append("%s:%d: %s" % (path.relative_to(ROOT), n, line.strip()))
        self.assertEqual(hits, [])

    def test_processes_are_started_only_for_the_font_changer(self):
        users = sorted(str(p.relative_to(ROOT)) for p in java_files(*CAR_SOURCES)
                       if "ProcessBuilder" in p.read_text("utf-8"))
        self.assertEqual(tuple(users), ROOT_USE)
        self.assertIn('AMOSSU="/system/bin/amossu"', (ROOT / ROOT_USE[0]).read_text("utf-8"))

    def test_embedded_web_is_read_only_for_drive_modes(self):
        manifest = (ROOT / "apps/dashboard/AndroidManifest.xml").read_text()
        self.assertIn('name="com.veloster.dashboard.WebSession" android:exported="false"', manifest)
        for path in java_files("webapp/src", "apps/dashboard/src"):
            text = path.read_text("utf-8")
            # N CUSTOM: only the vehicle client sends, one validated item at a time.
            if path.name != "VehicleDataClient.java":
                self.assertNotIn("setIndividualDriveMode", text, path)
            if "webapp" in path.parts:
                self.assertNotRegex(text, r'new (?:Socket|URL)\(|URLConnection|WebView|DexClassLoader')
                if path.name != "Stream.java":
                    self.assertNotIn("new DatagramSocket(", text)
                self.assertNotIn("ProcessBuilder", text)
                self.assertNotIn("Runtime.getRuntime()", text)
        stream = (ROOT / "webapp/src/Stream.java").read_text()
        self.assertIn('new ServerSocket(port,MAX_PENDING,local)', stream)
        self.assertEqual(stream.count("new DatagramSocket("), 1)
        self.assertIn('new DatagramSocket(new InetSocketAddress(local,listener.getLocalPort()))', stream)
        self.assertIn('public boolean allow(InetAddress a){return !closed&&peer.equals(a);}', stream)
        rtc = stream[stream.index('private String rtcCall('):stream.index('private static byte[] gzip(')]
        self.assertNotRegex(rtc, r'"(?:backup|restore|custom|list|draft)')
        self.assertIn('value.matches("nset [0-8] [0-3] [01]")', rtc)
        client = (ROOT / "apps/dashboard/src/com/veloster/dashboard/VehicleDataClient.java").read_text()
        self.assertEqual(client.count("setIndividualDriveMode("), 1)
        self.assertIn("NCustom.refuse(item,choice,confirmed", client)

    def test_native_pan_and_update_boundary(self):
        manifest = (ROOT / "apps/dashboard/AndroidManifest.xml").read_text()
        for component in ("AutoPan", "PanPanel", "OtaScreen", "BtPatchScreen", "DiagScreen", "Wake"):
            self.assertIn('name="com.veloster.dashboard.' + component + '" android:exported="false"', manifest)
        native = list(java_files("pan/src"))
        self.assertEqual({p.name for p in native if "ProcessBuilder" in p.read_text()},
                         {"NetGuard.java", "ReleaseHttp.java"})
        self.assertEqual({p.name for p in native if "amossu" in p.read_text()}, {"NetGuard.java"})
        for p in native:
            src = p.read_text()
            self.assertNotRegex(src, r"Runtime.getRuntime|DexClassLoader|WebView|setIndividualDriveMode")
            self.assertNotIn('"http://', src)
            hosts = {"github.com", "release-assets.githubusercontent.com"}
            if p.name == "ReleaseHttp.java":
                hosts.add("reikop.io")
                # Ranking bodies and the token reach curl on stdin, never as process arguments.
                self.assertIn('command.add("--data-binary");command.add("@-")', src)
                self.assertIn('command.add("--header");command.add("@-")', src)
                self.assertNotRegex(src, r'command\.add\("X-N-Token|command\.add\(body\)')
                self.assertIn('WHERE="https://reikop.io/n-web/where.php"', src)
                self.assertIn('DIAG="https://reikop.io/n-web/diag.php"', src)
                self.assertEqual(src.count('command.add("--url");command.add(DIAG)'), 1)
                self.assertIn('scope.begin("reikop.io")', src)
                self.assertIn('command.add("--url");command.add(WHERE)', src)
                self.assertIn('LAPS="https://reikop.io/n-web/laps.php"', src)
                self.assertIn('command.add("--url");command.add(query==null?LAPS:LAPS+query)', src)
            self.assertLessEqual(set(re.findall(r'"https://([^/"]+)', src)), hosts)
            # Only the address notice, owner-requested report, opt-in beta index and rankings.
            for url in re.findall(r'"https://reikop\.io[^"]*"', src):
                self.assertIn(url, ('"https://reikop.io/n-web/where.php"', '"https://reikop.io/n-web/diag.php"', '"https://reikop.io/n-web/laps.php"', '"https://reikop.io/n-web/ota-beta.bin"'), p)
        for p in java_files("webapp/src"):
            self.assertNotRegex(p.read_text(), r"Ota[.]|OtaScreen|UsbInstaller|AutoPan[.](?:retry|refresh)")
        self.assertIn('getBondState()!=BluetoothDevice.BOND_BONDED', (ROOT / "pan/src/Wake.java").read_text())
        self.assertIn('need(powered(),"POWER")', (ROOT / "pan/src/Ota.java").read_text())

    def test_phone_installer_talks_only_to_github(self):
        src = (ROOT / "installer/android/src/com/veloster/installer/Flow.java").read_text("utf-8")
        hosts = set(re.findall(r'"https?://([^/"]+)', src))
        self.assertTrue(hosts)
        self.assertLessEqual(hosts, {"github.com", "api.github.com", "raw.githubusercontent.com"}, hosts)

    def test_rear_preview_is_local_and_optional(self):
        app = ROOT / "apps/dashboard"
        manifest = (app / "AndroidManifest.xml").read_text()
        self.assertIn('android:name="android.hardware.camera" android:required="false"', manifest)
        files = sorted((app / "src/com/veloster/dashboard").glob("RearPip*.java"))
        source = "\n".join(p.read_text() for p in files)
        self.assertIn("camera.setPreviewTexture(", source)
        self.assertNotRegex(source, r"onParkingStatus|PARK_BRAKE|VehicleInfoListener|VehicleInfoManager|"
                                    r"onGearStatus|onVehicleSpeedChanged|getVehicleSpeed|getGearStatus",
                            "Rear preview must work in motion without speed, gear or brake feedback")
        self.assertNotRegex(source, r"takePicture|[pP]reviewCallback|getBitmap|MediaRecorder|AudioRecord|"
                                    r"java\.(net|io)\.|android\.net\.|startService|sendBroadcast")

    def test_security_docs_list_the_same_permissions(self):
        for doc in ("SECURITY.md", "SECURITY_ko.md"):
            text = (ROOT / doc).read_text("utf-8")
            for perms in PERMISSIONS.values():
                for perm in perms:
                    self.assertIn("`" + perm + "`", text, doc)


if __name__ == "__main__":
    unittest.main()
