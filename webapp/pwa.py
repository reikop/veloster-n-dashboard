"""Build an installable N Drive for a dedicated HTTPS directory, without vehicle credentials."""
from hashlib import sha256
import json
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED

from webapp import ASSETS, bundle, home_assets, vehicle_parts, part_info

PUBLIC = ASSETS.parents[1]

def precision_assets():
    """Ship the Korean reader independently from the service worker's app cache."""
    folder = PUBLIC / 'build/receipt'
    pinned = json.loads((ASSETS.parent / 'ocr/pack.json').read_text())
    if not (folder/'pack.gz').is_file() or not (folder/'paddle-notices.txt').is_file():
        raise SystemExit('Prepare the Korean reader first: npm ci --prefix webapp/ocr --ignore-scripts && '
                         'python3 webapp/ocr/package_reader.py --download')
    data = (folder/'pack.gz').read_bytes()
    if len(data) != pinned['size'] or sha256(data).hexdigest() != pinned['hash']:
        raise ValueError('Unexpected Korean reader. Rebuild from the pinned inputs.')
    size = 4 * 1024 * 1024
    return {f'paddle-{i//size+1}.bin': data[i:i+size] for i in range(0, len(data), size)}


def build(output):
    root = output / 'n-web'
    root.mkdir(parents=True, exist_ok=True)
    files = home_assets()
    # Relative paths also support an installation below a project subdirectory.
    manifest = json.loads(files['n-web.webmanifest'])
    # An explicit manifest id would resolve against the host root. Use start_url as the id.
    del manifest['id']
    manifest['description'] = '차량용 실시간 게이지, 서킷 지도, 오프라인 차계부와 영수증 인식'
    for field in ('start_url', 'scope'):
        manifest[field] = './'
    for icon in manifest['icons']:
        icon['src'] = '.' + icon['src']
    files['n-web.webmanifest'] = json.dumps(manifest, ensure_ascii=False, indent=2).encode()
    parts = vehicle_parts(PUBLIC)
    files.update(parts)
    precision = precision_assets()
    files['receipt-notices.txt'] = (PUBLIC/'build/receipt/paddle-notices.txt').read_bytes()
    files.update(precision)
    page = bundle(PUBLIC, installable=True).replace('<html lang="ko">', '<html lang="ko" data-installable>')
    launch = (ASSETS / 'phone-launch.js').read_text().replace('__PARTS__', json.dumps(part_info(parts)))
    page = page.replace('<!-- LOCAL_TRIP -->', '<script>'+launch+'\n'+(ASSETS / 'trip.js').read_text()+'</script>')
    page = page.replace('<!-- PRIVATE_BACKUP -->', '<script>'+(ASSETS / 'backup.js').read_text()+'</script>')
    page = page.replace('<!-- STANDALONE -->', '<script>'+(ASSETS / 'standalone.js').read_text()+'</script>')
    page = page.replace('__PRECISION_FILES__', json.dumps(part_info(precision)))
    page = page.replace('__OFFLINE_MB__', f'{(sum(map(len, files.values()))+len(page.encode()))/1e6:.1f}')
    page = page.replace('</head>', '<style>'+(ASSETS / 'standalone.css').read_text()+'</style></head>', 1)
    policy = ("default-src 'none'; script-src 'unsafe-inline' 'wasm-unsafe-eval'; "
              "style-src 'unsafe-inline'; img-src 'self' data: blob:; font-src data:; "
              "worker-src 'self' blob:; manifest-src 'self'; connect-src 'self'; "
              "frame-src http://veloster.local:8787/app-link; base-uri 'none'; form-action 'none'")
    page = page.replace('<meta charset="utf-8">', '<meta charset="utf-8">\n'
                        '<meta name="referrer" content="no-referrer">\n'
                        f'<meta http-equiv="Content-Security-Policy" content="{policy}">')
    page = page.replace("const token='__PAN_SESSION__',fixed='__LOCAL_URL__'", "const fixed=''")
    page = page[:page.index('async function local(')] + page[page.index('let checking='):]
    page = page.replace("result=preview?'DEMO':await local('/destination',body);", "result=await CarLink.send(body);")
    page = page.replace("await local('/status')", "'OFFLINE'")
    page = page.replace("const reply=portable?await CarLink.request('navsearch',q,ctl.signal):await local('/navsearch',q,ctl);",
                        "const reply=await CarLink.request('navsearch',q,ctl.signal);")
    if any(token in page for token in ('__PAN_SESSION__', '__LOCAL_URL__', 'X-N-Code',
                                       'new WebSocket(', "local('/", 'preview=true')):
        raise ValueError('Unexpected vehicle transport or demo data in installable app')
    # A cached copy of sw.js on a CDN must not bootstrap a fresh page with stale hashes.
    cache_tag = sha256(page.encode()+(ASSETS / 'offline-worker.js').read_bytes()+
                       b''.join(files[name] for name in sorted(files))).hexdigest()[:16]
    # Let installed pages discover a fresh worker URL even when the CDN
    # continues to serve the previous script at its original versioned URL.
    manifest['n_drive_revision'] = cache_tag
    files['n-web.webmanifest'] = json.dumps(manifest, ensure_ascii=False, indent=2).encode()
    files['index.html'] = page.replace('__CACHE_TAG__', cache_tag).encode()
    hashes = {name: sha256(data).hexdigest() for name, data in sorted(files.items())}
    worker = (ASSETS / 'offline-worker.js').read_text().replace('__PRECACHE__', json.dumps(hashes))
    worker = worker.replace('__MODEL_HASH__', sha256(b''.join(precision.values())).hexdigest())
    files['sw.js'] = worker.replace('__VERSION__', sha256(worker.encode()).hexdigest()[:20]).encode()
    with ZipFile(output / 'vn-web-pwa.zip', 'w') as archive:
        for name, data in sorted(files.items()):
            (root / name).write_bytes(data)
            archive.writestr(ZipInfo(name), data, compress_type=ZIP_DEFLATED)


if __name__ == '__main__':
    import argparse
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out', type=Path, default=PUBLIC / 'build/webapp')
    build(parser.parse_args().out.resolve())
