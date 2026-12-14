"""Assemble the same phone UI for the API 17 APK and the standalone preview."""
import json
import math
from base64 import b64encode
from hashlib import sha256
from pathlib import Path

ASSETS = Path(__file__).resolve().parent / 'assets'
RESOURCES = {
    'BRAND': ('art/n-performance.png', '941344987f5853542831fb2129fad0c84d1208ea218f66cc703d8a8dc726bba3'),
    'CHAKRA': ('res/raw/chakra_petch_bold.ttf', '65fbf76d95651697275e19db4d717c0e95a789ddd3476478b05292104db278a0'),
    'WHEEL': ('assets/formula/wheel.jpg', '53ed152ab7e285a6c471b1b271b64ec3388d4ff517a4fc8b7865135ccd171eb7'),
    'VFD': ('assets/retro/teal.jpg', 'db48a0bf126b475e3790cda3ef3f07f3ae814ab007f2b08df85f8df45069b707'),
}


def circuits(app):
    """Forward the dashboard's ODbL track geometry, in metres from the start."""
    raw = (app / 'shared/src/com/veloster/vehicle/CircuitData.java').read_bytes()
    if sha256(raw).hexdigest() != 'a5e575a370780638d9c49846a7df9d1a3437c1ebb6046b7eb53df20ae7b2e94c':
        raise ValueError('Check CircuitData format and attribution')
    tracks = []
    for line in raw.decode().splitlines():
        if not line.strip().startswith('{"'):
            continue
        row = json.loads('[' + line.strip().rstrip(',')[1:-1] + ']')
        latlon = [0, 0]
        axis = delta = shift = 0
        points = []
        for ch in row[4]:
            code = ord(ch) - 63
            delta |= (code & 31) << shift
            shift += 5
            if code < 32:
                latlon[axis] += ~(delta >> 1) if delta & 1 else delta >> 1
                shift = delta = 0
                axis ^= 1
                if not axis:
                    points.append(tuple(latlon))
        lat, lon = points[0]
        east = 1.1132 * math.cos(math.radians(lat / 1e5))
        xy = [[round((x - lon) * east, 1), round((lat - y) * 1.1054, 1)] for y, x in points]
        tracks.append(dict(id=row[0], name=row[1], meters=int(row[3]), xy=xy, estimate=row[5]=='est'))
    if len(tracks) != 6:
        raise ValueError('Missing circuits')
    return json.dumps(tracks, ensure_ascii=False, separators=(',', ':'))


def bundle(app):
    html = (ASSETS / 'index.html').read_text()
    css = (ASSETS / 'phone.css').read_text()
    html = html.replace('<link rel="stylesheet" href="phone.css">', f'<style>{css}</style>')
    for name in ('circuit', 'instruments', 'expenses', 'ledger', 'preferences'):
        script = (ASSETS / f'{name}.js').read_text()
        html = html.replace(f'<script src="{name}.js"></script>', f'<script>{script}</script>')
    html = html.replace('__TRACKS__', circuits(app))
    for key, (name, expected) in RESOURCES.items():
        data = (app / 'apps/dashboard' / name).read_bytes()
        if sha256(data).hexdigest() != expected or html.count(f'__{key}__') != 1:
            raise ValueError('Check dashboard resource ' + name)
        html = html.replace(f'__{key}__', b64encode(data).decode('ascii'))
    license_text = (app / 'third_party/chakra-petch/OFL.txt').read_text()
    return html.replace('</head>', f'<!--\n{license_text}\n-->\n</head>')
