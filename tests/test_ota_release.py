"""Check the update-only release against the same filenames the installed clients use."""
import io
import hashlib
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

from scripts import reproduce
from scripts import release_assets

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

    def test_only_full_refresh_uses_mac_and_manual_runs_never_publish(self):
        workflows = ROOT / ".github/workflows"
        for path in workflows.glob("*.yml"):
            for line in path.read_text().splitlines():
                if line.strip().startswith("runs-on:"):
                    if path.name == "release.yml" and "macos-latest" in line:
                        self.assertIn("github.ref_name == 'v1.20.10' || inputs.full_install == true", line)
                        self.assertIn("|| 'ubuntu-latest'", line)
                    else:
                        self.assertEqual(line.strip(), "runs-on: ubuntu-latest", path)
        release = (workflows / "release.yml").read_text()
        build = (ROOT / "scripts/build_release.sh").read_text()
        self.assertIn('if: github.event_name == \'push\' && github.ref_type == \'tag\'', release)
        self.assertIn('test "$(python3 scripts/check_versions.py)" = 1.20.10', release)
        self.assertIn('python3 scripts/release_assets.py --dir build/release/assets', release)
        self.assertIn("com.veloster.dashboard.BundleCheck", build)

    def test_full_release_cannot_silently_publish_ota_only(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for name in release_assets.OTA:
                (root/name).write_bytes(name.encode())
            release_assets.checksums(root)
            self.assertEqual(len((root/'SHA256SUMS.txt').read_text().splitlines()), 2)
            with self.assertRaisesRegex(ValueError, 'missing='):
                release_assets.checksums(root, full=True)
            for name in release_assets.INSTALL:
                (root/name).write_bytes(name.encode())
            release_assets.checksums(root, full=True)
            listed = (root/'SHA256SUMS.txt').read_text().splitlines()
            self.assertEqual(len(listed), 10)
            for line in listed:
                digest, name = line.split('  ')
                self.assertEqual(digest, hashlib.sha256((root/name).read_bytes()).hexdigest())
            (root/release_assets.INSTALL[0]).write_bytes(b'')
            with self.assertRaisesRegex(ValueError, 'Empty'):
                release_assets.checksums(root, full=True)
            (root/'unexpected.txt').write_bytes(b'extra')
            with self.assertRaisesRegex(ValueError, 'unexpected='):
                release_assets.checksums(root, full=True)
