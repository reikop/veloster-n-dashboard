#!/usr/bin/env python3
"""Prepare external NEMESIS recordings. Does not build an APK or contact a vehicle."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parents[1]


def blob_sha(data):
    return hashlib.sha1(b'blob ' + str(len(data)).encode() + b'\0' + data).hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out', type=Path, required=True)
    parser.add_argument('--ffmpeg', default='ffmpeg')
    args = parser.parse_args()
    ffmpeg = shutil.which(args.ffmpeg)
    if not ffmpeg:
        raise SystemExit('ffmpeg is required for filtered stereo-to-mono resampling')
    source = json.loads((ROOT / 'third_party/nemesis_audio/source.json').read_text())
    out = args.out.resolve()
    out.mkdir(parents=True, exist_ok=False)
    originals = out.parent / (out.name + '-originals')
    originals.mkdir(exist_ok=True)
    base = f"https://raw.githubusercontent.com/{source['repository']}/{source['commit']}/"

    def fetch(path, expected, dest):
        if dest.exists():
            data = dest.read_bytes()
        else:
            with urllib.request.urlopen(base + urllib.parse.quote(path, safe='/'), timeout=30) as response:
                data = response.read(4 * 1024 * 1024 + 1)
        if len(data) > 4 * 1024 * 1024 or blob_sha(data) != expected:
            raise ValueError('Pinned Git blob mismatch: ' + path)
        dest.write_bytes(data)
        return data

    properties = ['version=1', 'rate=11025']
    hashes = {}
    for item in source['files']:
        name = item['name']
        raw = originals / name
        data = fetch(item['path'], item['blob_sha1'], raw)
        if len(data) != item['size'] or len(data) % 4:
            raise ValueError('Invalid source PCM: ' + name)
        dest = out / name
        subprocess.run([ffmpeg, '-nostdin', '-v', 'error', '-f', 's16le', '-ar', '44100', '-ac', '2',
                        '-i', str(raw), '-ar', '11025', '-ac', '1', '-f', 's16le', str(dest)], check=True)
        digest = hashlib.sha256(dest.read_bytes()).hexdigest()
        hashes[name] = digest
        properties.append(name + '.sha256=' + digest)

    def layers(profile, mode, stem, rpms, bands=None):
        bands = bands or rpms
        values = []
        for rpm, band in zip(rpms, bands):
            name = f'{stem}{rpm}.pcm'
            if name not in hashes:
                raise ValueError('Missing source loop: ' + name)
            values.append(f'{name}:{rpm}:{band}')
        properties.append(f'{profile}.{mode}=' + ','.join(values))

    for mode in ('on', 'off'):
        layers('honda', mode, 'honda_', [680, 2300, 3200])
        layers('v8', mode, 'v8_', [2000, 2250, 2600, 2950, 3300, 3650, 4000, 4300])
    for profile, on, off, limit in [('gt', [1900, 4100, 7200], [880, 2100, 4800, 7200], 8100),
                                  ('bac', [3000, 6500], [3000, 6500], 8000),
                                  ('ferrari', [5300, 7700], [6900, 7900], 8800),
                                  ('procar', [3200, 8000], [3400, 8430], 8000)]:
        layers(profile, 'on', profile + '_on_', on)
        layers(profile, 'off', profile + '_off_', off, None if profile == 'gt' else on)
        layers(profile, 'limit', profile + '_lim_', [limit])
    fetch('LICENSE', source['license_blob_sha1'], out / 'LICENSE-AGPL-3.0.txt')
    (out / 'bank.properties').write_text('\n'.join(properties) + '\n')
    (out / 'SOURCE.json').write_text(json.dumps({'upstream': source, 'conversion': 'ffmpeg mono 11025 Hz signed PCM16 LE',
                                               'converted_sha256': hashes}, indent=2) + '\n')
    print(f'Prepared {len(hashes)} verified recordings in {out}')
    print('External AGPL-3.0 recording data; not bundled in the default MIT application APK.')


if __name__ == '__main__':
    main()
