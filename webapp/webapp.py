"""Assemble the same phone UI for the API 17 APK and the standalone preview."""
import json
import math
import re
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
             re.findall(r'(KIC|VIRTUAL)_GATES=\{(\d+),(\d+)\}', session)}
    if set(gates) != {'KIC', 'VIRTUAL'} or not all(0 < a < b < 100000 for a, b in gates.values()):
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
                           gates=gates['KIC' if row[0]=='kic' else 'VIRTUAL']))
    if len(tracks) != 6:
        raise ValueError('Missing circuits')
    return json.dumps(tracks, ensure_ascii=False, separators=(',', ':'))


def hash_script(app):
    verifier = (app / 'third_party/receipt/receipt-hash.js').read_bytes()
    if sha256(verifier).hexdigest() != '2327a2ed4778171d9b07f22c30bb5798b79e55f773c003cb1869d0e8145de7cd':
        raise ValueError('Unexpected SHA-256 verifier')
    return verifier.decode()


def reader_scripts(app):
    # Embed only the pinned verifier and metadata, never the optional pack.
    basic = receipt_worker(app)
    meta = {'size': len(basic), 'hash': sha256(basic).hexdigest()}
    pack = json.loads((ASSETS.parent / 'ocr/pack.json').read_text())
    scripts = [hash_script(app)]
    for name in ('receipt-image', 'receipt-scanner', 'receipt-tools', 'receipt'):
        code = (ASSETS / (name+'.js')).read_text()
        scripts.append(code.replace('__RECEIPT_PACK__', json.dumps(pack))
                       .replace('__RECEIPT_BASIC__', json.dumps(meta)))
    if any('</script' in code.lower() for code in scripts):
        raise ValueError('Invalid inline script')
    return ''.join('<script>'+script+'</script>' for script in scripts)


def bundle(app, embed_art=True):
    html = (ASSETS / 'index.html').read_text()
    html = html.replace('/* LOCAL_TRANSPORT */', (ASSETS / 'transport.js').read_text())
    css = (ASSETS / 'phone.css').read_text()
    html = html.replace('<link rel="stylesheet" href="phone.css">', f'<style>{css}</style>')
    html = html.replace('<!-- RECEIPT_READER -->', reader_scripts(app))
    for name in ('ignition', 'nav-quick', 'place-order', 'nearby', 'trip-receive', 'home-screen', 'approach', 'circuit', 'instruments', 'expenses', 'ledger', 'preferences', 'record-csv', 'records'):
        script = (ASSETS / f'{name}.js').read_text()
        html = html.replace(f'<script src="{name}.js"></script>', f'<script>{script}</script>')
    html = html.replace('__TRACKS__', circuits(app))
    for key in RESOURCES:
        if html.count(f'__{key}__') != 1:
            raise ValueError('Check dashboard resource ' + key)
    if embed_art:
        for key, data in artwork(app).items():
            html = html.replace(f'__{key}__', data)
    license_text = (app / 'third_party/chakra-petch/OFL.txt').read_text()
    return html.replace('</head>', f'<!--\n{license_text}\n-->\n</head>')


def artwork(app):
    result = {}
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
    loader = (ASSETS / 'launch.js').read_text().replace('__PARTS__', json.dumps(part_info(parts)))
    page = page.replace('/* LOADER */', hash_script(app) + '\n' + loader)
    link = (ASSETS / 'app-link.js').read_text()
    link = link.replace('/* LOCAL_TRANSPORT */', (ASSETS / 'transport.js').read_text())
    if '</script' in link.lower() or link.count('__PAN_SESSION__') != 1:
        raise ValueError('Invalid N Drive link template')
    return {'index.html': page.encode(), 'app-link.js': link.encode(),
            **{name+'.gz': compressed(data) for name, data in parts.items()}}


def receipt_worker(app):
    """Package an offline OCR worker without increasing the initial page size."""
    def checked(name, digest):
        data = (app / 'third_party/receipt' / name).read_bytes()
        if sha256(data).hexdigest() != digest:
            raise ValueError('Check receipt OCR dependency ' + name)
        return data

    checked('NOTICES.txt', 'd98fefb08b44ea156f0e7653929b51d71368bc747980682ef87887031e404fe9')
    loader = checked('tesseract-core-lstm.js', '48a3ee8e00924cb8c7f0cc0d099b1318fea120af56b3ee8fb3a70dd2311806c2')
    binary = checked('tesseract-core-lstm.wasm', '220e2e87551edccb85519796a170469f8ab2a8055216789e3b8b1ada18b7bc2b')
    korean = checked('kor.traineddata', '6b85e11d9bbf07863b97b3523b1b112844c43e713df8b66418a081fd1060b3b2')
    worker = (ASSETS / 'receipt-worker.js').read_text().encode('utf-8')
    return loader + b'\n' + worker.replace(b'__OCR_BINARY__', b64encode(binary)).replace(b'__OCR_KOREAN__', b64encode(korean))


def compressed_worker(app):
    return compressed(receipt_worker(app))


def compressed(data):
    import gzip
    from io import BytesIO
    output = BytesIO()
    with gzip.GzipFile(fileobj=output, mode='wb', compresslevel=6, mtime=0) as writer:
        writer.write(data)
    return output.getvalue()
