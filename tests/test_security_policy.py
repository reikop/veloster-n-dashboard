"""The security claims in SECURITY.md, checked on every push: each app's Android permissions are exactly the listed
ones, the car apps carry no internet permission and no network, download or code-loading code, and root is used in one
place only. Changing any of this fails CI until SECURITY.md and this list are updated together, in public."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
P = "android.permission."

# Must match the permission tables in SECURITY.md / SECURITY_ko.md.
PERMISSIONS = {
    "apps/dashboard/AndroidManifest.xml": {
        "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "SYSTEM_ALERT_WINDOW", "RECEIVE_BOOT_COMPLETED",
        "ACCESS_FINE_LOCATION", "REBOOT"},
    "apps/hub/AndroidManifest.xml": {
        "ACCESS_WIFI_STATE", "CHANGE_WIFI_STATE", "ACCESS_NETWORK_STATE", "BLUETOOTH", "BLUETOOTH_ADMIN",
        "WRITE_EXTERNAL_STORAGE", "REBOOT", "RECEIVE_BOOT_COMPLETED", "SYSTEM_ALERT_WINDOW", "FOREGROUND_SERVICE",
        "INSTALL_PACKAGES"},
    "apps/neondrive/AndroidManifest.xml": {"ACCESS_FINE_LOCATION"},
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
# The only process the car apps start: the OEM setuid helper for 설정 → 글꼴, one place in the source.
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

    def test_car_apps_have_no_internet_permission(self):
        for manifest in PERMISSIONS:
            if manifest.startswith("apps/"):
                self.assertNotIn("INTERNET", declared(manifest), manifest)

    def test_car_apps_have_no_network_download_or_code_loading(self):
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

    def test_phone_installer_talks_only_to_github(self):
        src = (ROOT / "installer/android/src/com/veloster/installer/Flow.java").read_text("utf-8")
        hosts = set(re.findall(r'"https?://([^/"]+)', src))
        self.assertTrue(hosts)
        self.assertLessEqual(hosts, {"github.com", "api.github.com", "raw.githubusercontent.com"}, hosts)

    def test_security_docs_list_the_same_permissions(self):
        for doc in ("SECURITY.md", "SECURITY_ko.md"):
            text = (ROOT / doc).read_text("utf-8")
            for perms in PERMISSIONS.values():
                for perm in perms:
                    self.assertIn("`" + perm + "`", text, doc)


if __name__ == "__main__":
    unittest.main()
