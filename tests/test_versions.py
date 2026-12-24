import subprocess
import re
import shutil
import sys
import tempfile
import unittest
from pathlib import Path
from scripts.check_versions import installer_version, APP_SOURCES, INSTALLERS

ROOT = Path(__file__).resolve().parents[1]
CHECK = ROOT / "scripts" / "check_versions.py"


class VersionTest(unittest.TestCase):
    def test_full_installer_refresh_boundary(self):
        self.assertEqual(installer_version("1.20.9"), "1.20.5")
        self.assertEqual(installer_version("1.20.10"), "1.20.10")
        self.assertEqual(installer_version("1.20.11"), "1.20.10")
        self.assertEqual(installer_version("1.21.0"), "1.20.10")

    def test_future_full_release_requires_matching_installer_versions(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for rel in ['scripts/check_versions.py', *APP_SOURCES, *INSTALLERS]:
                dest = root/rel
                dest.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(ROOT/rel, dest)
            for rel, pattern in APP_SOURCES.items():
                path = root/rel
                path.write_text(re.sub(pattern, lambda m: m[0].replace(m[1], '1.20.10'), path.read_text()))
            # Enforce the stale baseline explicitly, even after the refresh ships.
            for rel, pattern in INSTALLERS.items():
                path = root/rel
                path.write_text(re.sub(pattern, lambda m: m[0].replace(m[1], '1.20.5'), path.read_text(), flags=re.M))
            cmd = [sys.executable, str(root/'scripts/check_versions.py'), '--tag', 'v1.20.10']
            failed = subprocess.run(cmd, capture_output=True, text=True)
            self.assertNotEqual(failed.returncode, 0)
            self.assertIn('expected installer 1.20.10', failed.stderr)
            for rel, pattern in INSTALLERS.items():
                path = root/rel
                path.write_text(re.sub(pattern, lambda m: m[0].replace(m[1], '1.20.10'), path.read_text(), flags=re.M))
            passed = subprocess.run(cmd, capture_output=True, text=True)
            self.assertEqual(passed.returncode, 0, passed.stderr)
            self.assertEqual(passed.stdout.strip(), '1.20.10')

    def test_one_version_everywhere(self):
        r = subprocess.run([sys.executable, str(CHECK)], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stderr)
        self.assertRegex(r.stdout.strip(), r"^\d+\.\d+\.\d+$")

    def test_tag_must_match(self):
        v = subprocess.run([sys.executable, str(CHECK)], capture_output=True, text=True).stdout.strip()
        self.assertEqual(subprocess.run([sys.executable, str(CHECK), "--tag", "v" + v], capture_output=True).returncode, 0)
        self.assertNotEqual(subprocess.run([sys.executable, str(CHECK), "--tag", "v0.0.0"], capture_output=True).returncode, 0)


if __name__ == "__main__":
    unittest.main()
