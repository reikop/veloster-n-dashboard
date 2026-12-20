"""Assemble the same phone UI for the API 17 APK and the standalone preview."""
import json
import math
import re
from base64 import b64encode
from hashlib import sha256
from pathlib import Path

ASSETS = Path(__file__).resolve().parent / 'assets'
BEZELS = ('bf', 'a1', 'rs2', 'n2-blue', 'n2-red')
RESOURCES = {
    'BRAND': ('art/n-performance.png', '941344987f5853542831fb2129fad0c84d1208ea218f66cc703d8a8dc726bba3'),
    'CHAKRA': ('res/raw/chakra_petch_bold.ttf', '65fbf76d95651697275e19db4d717c0e95a789ddd3476478b05292104db278a0'),
    'WHEEL': ('assets/formula/wheel.jpg', '53ed152ab7e285a6c471b1b271b64ec3388d4ff517a4fc8b7865135ccd171eb7'),
    'VFD': ('assets/retro/teal.jpg', 'db48a0bf126b475e3790cda3ef3f07f3ae814ab007f2b08df85f8df45069b707'),
}


def home_assets():
    """Files served from the same origin by the in-car server."""
    names = ('n-web.webmanifest', 'apple-touch-icon.png', 'n-web-48.png', 'n-web-192.png', 'n-web-512.png')
    return {name: (ASSETS / name).read_bytes() for name in names}


def circuits(app):
    """Forward the dashboard's ODbL track geometry, in metres from the start."""
    raw = (app / 'shared/src/com/veloster/vehicle/CircuitData.java').read_bytes()
    if sha256(raw).hexdigest() != 'a5e575a370780638d9c49846a7df9d1a3437c1ebb6046b7eb53df20ae7b2e94c':
        raise ValueError('Check CircuitData format and attribution')
    # The head unit computes splits. Map markers must use those exact fractions.
    session = (app / 'shared/src/com/veloster/vehicle/CircuitSession.java').read_text()
    gates = {k: [int(a), int(b)] for k, a, b in
             re.findall(r'(KIC_PERMANENT|KIC|INJE|TAEBAEK|VIRTUAL)_GATES=\{(\d+),(\d+)\}', session)}
    if set(gates) != {'KIC', 'KIC_PERMANENT', 'INJE', 'TAEBAEK', 'VIRTUAL'} or not all(0 < a < b < 100000 for a, b in gates.values()):
        raise ValueError('Check circuit timing gates')
    source = (app / 'shared/src/com/veloster/vehicle/CornerPeaks.java').read_text()
    windows = {name: list(map(int, bounds.split(','))) for name, bounds in
               re.findall(r'if\("([a-z_]+)"\.equals\(id\)\)return new int\[\]\{([0-9,]+)\}', source)}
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
        # Match the unrounded path length used by TrackPath on the head unit.
        length = sum(math.hypot((x-b)*east,(y-a)*1.1054)
                     for (y,x),(a,b) in zip(points, points[1:]+points[:1]))
        bounds = windows[row[0]]
        if len(bounds)%2 or sorted(bounds)!=bounds or not 0 < bounds[0] < bounds[-1] < length:
            raise ValueError('Check corner windows for '+row[0])
        bends = [[round(m*100000/length) for m in bounds[i:i+2]] for i in range(0,len(bounds),2)]
        tracks.append(dict(bends=bends, id=row[0], name=row[1], meters=int(row[3]), xy=xy, estimate=row[5]=='est',
                           gates=gates.get(row[0].upper(), gates['VIRTUAL'])))
    if len(tracks) != 6:
        raise ValueError('Missing circuits')
    return json.dumps(tracks, ensure_ascii=False, separators=(',', ':'))


def hash_script(app):
    verifier = (app / 'third_party/receipt/receipt-hash.js').read_bytes()
    if sha256(verifier).hexdigest() != '2327a2ed4778171d9b07f22c30bb5798b79e55f773c003cb1869d0e8145de7cd':
        raise ValueError('Unexpected SHA-256 verifier')
    return verifier.decode()


def phone_only(code, installable):
    # Keep PWA-only changes out of the byte hashes requested by installed head units.
    code = re.sub(r'^[ ]*// VEHICLE_BEGIN\n(.*?)^[ ]*// VEHICLE_END\n',
                  '' if installable else (lambda match: match[1]), code, flags=re.M | re.S)
    return re.sub(r'^[ ]*// PWA_BEGIN\n(.*?)^[ ]*// PWA_END\n',
                  (lambda match: match[1]) if installable else '', code, flags=re.M | re.S)


def reader_scripts(app, installable=False):
    # Embed only the pinned verifier and metadata, never the pack itself.
    pack = json.loads((ASSETS.parent / 'ocr/pack.json').read_text())
    scripts = [hash_script(app)]
    for name in ('receipt-image', 'receipt-scanner', 'receipt-tools', 'receipt'):
        code = phone_only((ASSETS / (name+'.js')).read_text(), installable)
        scripts.append(code.replace('__RECEIPT_PACK__', json.dumps(pack)))
    if any('</script' in code.lower() for code in scripts):
        raise ValueError('Invalid inline script')
    return ''.join('<script>'+script+'</script>' for script in scripts)


def drives(app):
    """Read the same open polylines used by DriveRoad. Coordinates are offsets from A."""
    data = (app / 'shared/src/com/veloster/vehicle/DriveData.java').read_text()
    roads = []
    for row in re.findall(r'^        ("[^"]+"),$', data, re.M):
        name, area, a, b, road, length, lat, lon, points, splits, road_id = json.loads(row).split('|')
        offsets = [int(x) for x in points.split(',')]
        if len(offsets) < 4 or len(offsets) % 2 or offsets[:2] != [0, 0] or offsets[-2:] == [0, 0]:
            raise ValueError(name)
        gates = [int(i) for i in splits.split(',')]
        if not (2 <= len(gates) <= 4 and gates == sorted(set(gates)) and 0 < gates[0] and gates[-1] < len(offsets)//2-1):
            raise ValueError('Check sector boundaries for ' + name)
        roads.append(dict(id=road_id, name=name, area=area, start=a, end=b, road=road, metres=int(length),
                          lat=int(lat), lon=int(lon), gates=gates, offsets=offsets))
    if len(roads) != 6:
        raise ValueError('Check DriveData format')
    return json.dumps(roads, ensure_ascii=False, separators=(',', ':'))


def bundle(app, embed_art=True, installable=False):
    html = (ASSETS / 'index.html').read_text()
    html = html.replace('<!-- N_DRIVE_WORDMARK -->', (ASSETS / 'n-drive.svg').read_text())
    html = html.replace('/* LOCAL_TRANSPORT */', (ASSETS / 'transport.js').read_text())
    css = (ASSETS / 'phone.css').read_text()
    html = html.replace('<link rel="stylesheet" href="phone.css">', f'<style>{css}</style>')
    html = html.replace('<!-- RECEIPT_READER -->', reader_scripts(app, installable))
    for name in ('ignition', 'nav-quick', 'place-order', 'nearby', 'trip-receive', 'home-screen', 'approach', 'circuit', 'drive-rank', 'drives', 'ranking', 'instruments', 'expenses', 'ledger', 'preferences', 'record-csv', 'records'):
        script = phone_only((ASSETS / f'{name}.js').read_text(), installable)
        html = html.replace(f'<script src="{name}.js"></script>', f'<script>{script}</script>')
    html = html.replace('__TRACKS__', circuits(app)).replace('__DRIVES__', drives(app))
    rings = ''.join(f'<img id="rim-{name}" hidden alt="" src="data:image/webp;base64,__RIM{j}__">'
                    for j, name in enumerate(BEZELS))
    html = html.replace('<!-- RACER_BEZELS -->', rings)
    for key in RESOURCES:
        if html.count(f'__{key}__') != 1:
            raise ValueError('Check dashboard resource ' + key)
    if embed_art:
        for key, data in artwork(app).items():
            html = html.replace(f'__{key}__', data)
    license_text = (app / 'third_party/chakra-petch/OFL.txt').read_text()
    return html.replace('</head>', f'<!--\n{license_text}\n-->\n</head>')


def artwork(app):
    result = {f'RIM{j}': b64encode((ASSETS / 'bezels' / (name + '.webp')).read_bytes()).decode('ascii')
              for j, name in enumerate(BEZELS)}
    for key, (name, expected) in RESOURCES.items():
        data = (app / 'apps/dashboard' / name).read_bytes()
        if sha256(data).hexdigest() != expected:
            raise ValueError('Check dashboard resource ' + name)
        result[key] = b64encode(data).decode('ascii')
    return result


def vehicle_parts(app):
    # Identical public, session-free bytes on the phone and head unit.
    view = bundle(app, embed_art=False)
    # The vehicle view reuses the small icon for its tab and guide. Avoid
    # fetching both PNGs over Bluetooth each time a new window is created.
    art = artwork(app)
    art['CAR_ICON'] = b64encode((ASSETS / 'n-web-48.png').read_bytes()).decode('ascii')
    for name in ('n-web-48.png', 'n-web-192.png'):
        view = view.replace('./'+name, 'data:image/png;base64,__CAR_ICON__')
    return {'car-view.bin': view.encode(),
            'car-art.bin': json.dumps(art, separators=(',', ':')).encode()}


def part_info(parts):
    return {name: {'hash': sha256(data).hexdigest(), 'size': len(data)} for name, data in parts.items()}


def vehicle_assets(app):
    parts = vehicle_parts(app)
    page = (ASSETS / 'launch.html').read_text()
    # Same wordmark as the app, inline so the first Bluetooth load needs no image request.
    logo = (ASSETS / 'n-drive.svg').read_text().replace('class="ignitionTitle"', 'class="logo"', 1)
    if page.count('<!-- N_DRIVE_WORDMARK -->') != 1 or 'class="logo"' not in logo:
        raise ValueError('Check the launch wordmark')
    page = page.replace('<!-- N_DRIVE_WORDMARK -->', logo)
    loader = (ASSETS / 'launch.js').read_text().replace('__PARTS__', json.dumps(part_info(parts)))
    loader = loader.replace('/* LOCAL_TRANSPORT */', (ASSETS / 'transport.js').read_text())
    page = page.replace('/* LOADER */', hash_script(app) + '\n' + loader)
    link = (ASSETS / 'app-link.js').read_text()
    link = link.replace('/* LOCAL_TRANSPORT */', (ASSETS / 'transport.js').read_text())
    if '</script' in link.lower() or link.count('__PAN_SESSION__') != 1:
        raise ValueError('Invalid N Drive link template')
    return {'index.html': page.encode(), 'app-link.js': link.encode(),
            **{name+'.gz': compressed(data) for name, data in parts.items()}}


def compressed(data):
    import gzip
    from io import BytesIO
    output = BytesIO()
    with gzip.GzipFile(fileobj=output, mode='wb', compresslevel=6, mtime=0) as writer:
        writer.write(data)
    return output.getvalue()
