#!/usr/bin/env python3
"""The release notes the car shows on 앱 업데이트 (assets/updates/notes.txt): docs/releases/vX.Y.Z.md as plain text.
Kept: '## ' headings, **bold**, bullets (as •) and numbered lines. Dropped: the title, the 업데이트 방법 section,
links (their text stays), code marks and table rules (cells joined by ·).

    python3 scripts/release_notes.py docs/releases/v1.19.8.md                 # print the car text
    python3 scripts/release_notes.py --version 1.19.8 --key update.pem --out vn-release-notes.bin

The release asset vn-release-notes.bin lets 앱 업데이트 show the notes before the download (pan/src/ReleaseNotes.java):
"VNN1", the text length (u32 LE), the RSA SHA-256 signature with the USB/OTA update key over
"VNN1\n" + version + "\n" + text, then the UTF-8 text."""
import argparse
import struct
import subprocess
import re
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SKIP = {"업데이트 방법"}


def car_text(md):
    out, skip = [], False
    for line in md.replace("\r\n", "\n").split("\n"):
        if line.startswith("# "):
            continue
        if line.startswith("## "):
            skip = line[3:].strip() in SKIP
        if skip:
            continue
        line = re.sub(r"!?\[([^\]]*)\]\([^)]*\)", r"\1", line).replace("`", "")
        if line.startswith("|"):
            cells = [c.strip() for c in line.strip().strip("|").split("|")]
            if all(re.fullmatch(r":?-+:?", c) for c in cells):
                continue
            line = " · ".join(cells)
        m = re.match(r"^(\s*)[-*] (.*)$", line)
        if m:
            line = "  " * (len(m.group(1)) // 2) + "• " + m.group(2)
        out.append(line.rstrip())
    text = re.sub(r"\n{3,}", "\n\n", "\n".join(out)).strip()
    return text + "\n" if text else ""


def for_version(version, root=ROOT):
    """(source path, UTF-8 bytes) of the car text, or None without docs/releases/v<version>.md."""
    path = root / "docs/releases" / ("v" + version + ".md")
    if not path.is_file():
        return None
    return path, car_text(path.read_text(encoding="utf-8")).encode("utf-8")


def signed(version, text, key):
    """The notes asset for one release: text (UTF-8 bytes) signed with the update key (PEM path, RSA 2048)."""
    if not text or len(text) > 64 * 1024:
        raise SystemExit("release notes must be 1 byte to 64 KiB")
    with tempfile.TemporaryDirectory() as tmp:
        m = Path(tmp) / "m"
        m.write_bytes(b"VNN1\n" + version.encode("ascii") + b"\n" + text)
        signature = subprocess.run(["openssl", "dgst", "-sha256", "-sign", str(key), str(m)],
                                   check=True, capture_output=True).stdout
    if len(signature) != 256:
        raise SystemExit("the update key must be RSA 2048 (signature of %d bytes)" % len(signature))
    return b"VNN1" + struct.pack("<I", len(text)) + signature + text


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("markdown", nargs="?", type=Path)
    p.add_argument("--version")
    p.add_argument("--key", type=Path)
    p.add_argument("--out", type=Path)
    a = p.parse_args()
    if a.markdown:
        sys.stdout.write(car_text(a.markdown.read_text(encoding="utf-8")))
        return
    if not (a.version and a.key and a.out):
        p.error("give a markdown file, or --version, --key and --out")
    notes = for_version(a.version)
    if not notes:
        raise SystemExit("no docs/releases/v%s.md" % a.version)
    a.out.write_bytes(signed(a.version, notes[1], a.key))


if __name__ == "__main__":
    main()
