"""Firmware identifiers are diagnostic information, never feature prerequisites."""
from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[1]
CAR_SOURCES = ("apps", "shared/src", "pan/src", "webapp/src")
FIRMWARE = re.compile(
    r"\b(?:Build\s*\.\s*(?:DISPLAY|FINGERPRINT|ID|TIME)|VERSION\s*\.\s*INCREMENTAL)\b"
    r"|\bro\.build\.(?:display\.id|fingerprint|id|version\.incremental)\b|eng\.vmadmin\."
)
DIAGNOSTICS = "apps/dashboard/src/com/veloster/navipatch/BluetoothDiag.java"


class FirmwarePolicyTest(unittest.TestCase):
    def test_car_features_do_not_depend_on_firmware_identity(self):
        violations = []
        for source in CAR_SOURCES:
            for path in sorted((ROOT / source).rglob("*.java")):
                relative = path.relative_to(ROOT).as_posix()
                code = path.read_text(encoding="utf-8")
                if relative == DIAGNOSTICS:
                    # The Bluetooth report prints the build in its header.
                    code = code.replace('.append(Build.DISPLAY)', '').replace(
                        '.append(Build.VERSION.INCREMENTAL)', '')
                for match in FIRMWARE.finditer(code):
                    line = code.count("\n", 0, match.start()) + 1
                    violations.append(f"{relative}:{line} {match.group()}")
        self.assertEqual(violations, [], "Check the required service, file or response instead.")
