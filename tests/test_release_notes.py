import struct
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "scripts"))
from release_notes import car_text, for_version, signed  # noqa: E402


class ReleaseNotesTest(unittest.TestCase):
    def test_car_text(self):
        md = ("# N 계기판 v9.9.9\n\n고쳤습니다.\n\n## 업데이트 방법\n\n- [설치기](https://x/INSTALL.md)\n\n"
              "## 계기\n\n**변경**\n\n- `amossu` 확인\n  - 하위\n\n| 손실 | 지연 |\n|---|---:|\n| 3% | 0.03초 |\n"
              "\n\n\n[링크](https://x) 끝\n")
        self.assertEqual(car_text(md), "고쳤습니다.\n\n## 계기\n\n**변경**\n\n• amossu 확인\n  • 하위\n\n"
                                       "손실 · 지연\n3% · 0.03초\n\n링크 끝\n")

    def test_every_release_note_converts(self):
        for path in sorted((ROOT / "docs/releases").glob("v*.md")):
            text = car_text(path.read_text(encoding="utf-8"))
            self.assertTrue(text.strip(), path.name)
            self.assertLess(len(text.encode("utf-8")), 64 * 1024, path.name)
            self.assertNotIn("](", text, path.name)

    def test_signed_asset(self):
        with tempfile.TemporaryDirectory() as tmp:
            key, pub, msg, sig = (Path(tmp) / n for n in ("k.pem", "p.pem", "m", "s"))
            subprocess.run(["openssl", "genpkey", "-algorithm", "RSA", "-pkeyopt", "rsa_keygen_bits:2048", "-out", key],
                           check=True, capture_output=True)
            subprocess.run(["openssl", "pkey", "-in", key, "-pubout", "-out", pub], check=True)
            text = "## 계기\n".encode("utf-8")
            data = signed("1.2.3", text, key)
            self.assertEqual(data[:4], b"VNN1")
            self.assertEqual(struct.unpack("<I", data[4:8])[0], len(text))
            self.assertEqual(data[264:], text)
            msg.write_bytes(b"VNN1\n1.2.3\n" + text)
            sig.write_bytes(data[8:264])
            subprocess.run(["openssl", "dgst", "-sha256", "-verify", pub, "-signature", sig, msg], check=True, capture_output=True)

    def test_missing_version(self):
        self.assertIsNone(for_version("0.0.0"))


if __name__ == "__main__":
    unittest.main()
