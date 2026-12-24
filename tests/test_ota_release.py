"""Check the update-only release against the same filenames the installed clients use."""
import io
from pathlib import Path
import unittest
from unittest.mock import patch
import zipfile

from scripts import reproduce

ROOT = Path(__file__).resolve().parents[1]


def archive(files):
    data = io.BytesIO()
    with zipfile.ZipFile(data, "w") as z:
        for name, value in files.items():
            z.writestr(name, value)
    return data.getvalue()


class OtaReleaseTest(unittest.TestCase):
    def read_release(self, files):
        with patch.object(reproduce, "fetch", side_effect=lambda url: files[url.rsplit("/", 1)[1]]):
            return reproduce.release_bundle("v1.20.6")

    def test_verify_ota_without_any_installer(self):
        apks = {"vn-update/" + app + ".apk": app.encode() for app, _ in reproduce.APPS}
        data = archive(apks)
        files = {"vn-usb-update.zip": data,
                 "SHA256SUMS.txt": (reproduce.sha256(data) + "  vn-usb-update.zip\n").encode()}
        self.assertEqual(self.read_release(files),
                         {name: reproduce.sha256(app.encode()) for app, name in reproduce.APPS})
        files["vn-usb-update.zip"] += b"changed"
        with self.assertRaisesRegex(SystemExit, "SHA256SUMS"):
            self.read_release(files)

    def test_missing_hub_stops_verification(self):
        data = archive({"vn-update/dashboard.apk": b"dashboard"})
        with self.assertRaisesRegex(SystemExit, "hub.apk"):
            self.read_release({"vn-usb-update.zip": data,
                               "SHA256SUMS.txt": (reproduce.sha256(data) + "  vn-usb-update.zip\n").encode()})

    def test_older_installer_only_release(self):
        payload = {name: app.encode() for app, name in reproduce.APPS}
        hashes = {name: reproduce.sha256(data) for name, data in payload.items()}
        payload["bundle.txt"] = "".join(f"{name}\tpkg\t1\t1.16.0\t{digest}\n" for name, digest in hashes.items())
        data = archive(payload)
        self.assertEqual(self.read_release({"vn-installer-linux.zip": data,
                                           "SHA256SUMS.txt": (reproduce.sha256(data) + "  vn-installer-linux.zip\n").encode()}),
                         hashes)

    def test_only_linux_runners_and_ota_assets(self):
        workflows = ROOT / ".github/workflows"
        for path in workflows.glob("*.yml"):
            for line in path.read_text().splitlines():
                if line.strip().startswith("runs-on:"):
                    self.assertEqual(line.strip(), "runs-on: ubuntu-latest", path)
        release = (workflows / "release.yml").read_text()
        build = (ROOT / "scripts/build_release.sh").read_text()
        for forbidden in ["INSTALLER_KEYSTORE", "build_usb_tool.sh", "package_installer.py", "installer/android/build.sh"]:
            self.assertNotIn(forbidden, release + build)
        self.assertIn('FILES=("$A/vn-usb-update.zip" "$A/vn-release-notes.bin" "$A/SHA256SUMS.txt")', release)
        self.assertIn("com.veloster.dashboard.BundleCheck", build)
        # Every installed phone installer updates from the latest release, so each release carries the APK.
        self.assertIn('gh release download "v$IV" -p vn-installer-android.apk -p SHA256SUMS.txt', release)
        self.assertIn('FILES+=("$P/vn-installer-android.apk")', release)
