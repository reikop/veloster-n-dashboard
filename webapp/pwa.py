"""Build an installable N Drive for a dedicated HTTPS directory, without vehicle credentials."""
from hashlib import sha256
import json
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED

from webapp import ASSETS, bundle, compressed_worker, home_assets, vehicle_parts, part_info

PUBLIC = ASSETS.parents[1]


def build(output):
    root = output / 'n-web'
    root.mkdir(parents=True, exist_ok=True)
    files = home_assets()
    # Relative paths also support an installation below a project subdirectory.
    manifest = json.loads(files['n-web.webmanifest'])
    # An explicit manifest id would resolve against the host root. Use start_url as the id.
    del manifest['id']
    manifest['description'] = '차량 자동 연결과 실시간 게이지, 서킷 지도, 오프라인 차계부와 영수증 인식'
    for field in ('start_url', 'scope'):
        manifest[field] = './'
    for icon in manifest['icons']:
        icon['src'] = '.' + icon['src']
    files['n-web.webmanifest'] = json.dumps(manifest, ensure_ascii=False, indent=2).encode()
    files['reader.bin'] = compressed_worker(PUBLIC)
    parts = vehicle_parts(PUBLIC)
    files.update(parts)
    files['receipt-notices.txt'] = (PUBLIC / 'third_party/receipt/NOTICES.txt').read_bytes()
    page = bundle(PUBLIC).replace('<html lang="ko">', '<html lang="ko" data-installable>')
    launch = (ASSETS / 'phone-launch.js').read_text().replace('__PARTS__', json.dumps(part_info(parts)))
    page = page.replace('<!-- LOCAL_TRIP -->', '<script>'+launch+'\n'+(ASSETS / 'trip.js').read_text()+'</script>')
    page = page.replace('<!-- PRIVATE_BACKUP -->', '<script>'+(ASSETS / 'backup.js').read_text()+'</script>')
    page = page.replace('<!-- STANDALONE -->', '<script>'+(ASSETS / 'standalone.js').read_text()+'</script>')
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
    if any(token in page for token in ('__PAN_SESSION__', '__LOCAL_URL__', 'X-N-Code',
                                       'new WebSocket(', "local('/", 'preview=true')):
        raise ValueError('Unexpected vehicle transport or demo data in installable app')
    # A cached copy of sw.js on a CDN must not bootstrap a fresh page with stale hashes.
    cache_tag = sha256(page.encode()+(ASSETS / 'offline-worker.js').read_bytes()+
                       b''.join(files[name] for name in sorted(files))).hexdigest()[:16]
    files['index.html'] = page.replace('__CACHE_TAG__', cache_tag).encode()
    hashes = {name: sha256(data).hexdigest() for name, data in sorted(files.items())}
    worker = (ASSETS / 'offline-worker.js').read_text().replace('__PRECACHE__', json.dumps(hashes))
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
