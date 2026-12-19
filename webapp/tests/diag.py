"""Loopback tests of the Bluetooth diagnostic page and store (webapp/search/diag.php). Requires PHP 8.1+ and Node."""
import base64
from http.client import HTTPConnection
import json
import os
from pathlib import Path
import re
import socket
import subprocess
from tempfile import TemporaryDirectory
import gzip
import time
import zlib

SITE = 'https://reikop.io'
SOURCE = Path(__file__).resolve().parents[1] / 'search/diag.php'


def deflate(text):
    c = zlib.compressobj(9, zlib.DEFLATED, -15)
    return base64.urlsafe_b64encode(c.compress(text.encode()) + c.flush()).decode().rstrip('=')


def run():
    with TemporaryDirectory() as folder:
        web, private = Path(folder) / 'www', Path(folder) / 'secret'
        web.mkdir()
        private.mkdir()
        (web / 'diag.php').write_text(SOURCE.read_text())
        with socket.socket() as sock:
            sock.bind(('127.0.0.1', 0))
            port = sock.getsockname()[1]
        php = subprocess.Popen([os.getenv('PHP', 'php'), '-S', '127.0.0.1:' + str(port), '-t', web],
                               env=dict(os.environ, NWEB_SEARCH_DIR=str(private)), stderr=subprocess.DEVNULL)

        def call(body, status, origin=SITE, method='POST', navi=None, media='text/plain'):
            c = HTTPConnection('127.0.0.1', port, timeout=5)
            headers = {'Content-Type': media}
            if origin:
                headers['Origin'] = origin
            if navi:
                headers['X-N-Diag'] = navi
            c.request(method, '/diag.php', body, headers)
            r = c.getresponse()
            payload = r.read()
            c.close()
            assert r.status == status, (r.status, status, payload[:200])
            assert 'no-store' in r.getheader('Cache-Control')
            return r, payload

        try:
            for _ in range(50):
                try:
                    socket.create_connection(('127.0.0.1', port), .1).close()
                    break
                except OSError:
                    time.sleep(.05)
            report = 'VNDIAG1 bluetooth\nid abcd2345\n=== adapter\nenabled=true\n' + '로그 줄\n' * 3000
            good = 'v1 abcd2345\n' + deflate(report)
            r, page = call(None, 200, None, 'GET')
            policy = r.getheader('Content-Security-Policy')
            nonce = re.search(r"script-src 'nonce-([A-Za-z0-9+/=]+)'", policy)[1]
            assert "connect-src 'self'" in policy and "default-src 'none'" in policy
            assert page.decode().count(f'nonce="{nonce}"') == 2
            for origin in [None, 'null', 'https://bad.example', SITE + '.example', 'http://reikop.io']:
                call(good, 403, origin)
            assert not (private / 'diag').exists()
            for body in ['', 'v1 abcd2345\n', 'v2 abcd2345\n' + deflate(report), 'v1 abcd234i\n' + deflate(report),
                         'v1 abcd2345\n' + deflate('hello'), 'v1 abcd2345\n' + 'A' * 20000, 'v1 abcd2345\n%%%%',
                         'v1 abcd2345\n' + deflate(report) + '\n']:
                call(body, 400)
            assert json.loads(call(good, 200)[1]) == {'ok': True, 'id': 'abcd2345'}
            stored = list((private / 'diag').iterdir())
            assert len(stored) == 1 and stored[0].name.endswith('-abcd2345.txt.gz')
            assert gzip.decompress(stored[0].read_bytes()).decode() == report
            assert stored[0].stat().st_mode & 0o077 == 0
            assert json.loads(call(good, 200)[1])['again'] is True
            # the navi itself: raw deflate, no Origin
            big = 'VNDIAG1 bluetooth\nid navupd23\n' + ''.join(f'line {i} {i * 7919 % 1000003}\n' for i in range(300000))
            c = zlib.compressobj(9, zlib.DEFLATED, -15)
            raw = c.compress(big.encode()) + c.flush()
            octet = 'application/octet-stream'
            call(raw, 403, SITE, navi='v1 navupd23', media=octet)
            call(raw, 400, None, navi='v1 naviup2i', media=octet)
            call(raw, 415, None, navi='v1 navupd23')
            call(b'x' * (2097152 + 1), 413, None, navi='v1 navupd23', media=octet)
            call(zlib.compress(big.encode()), 400, None, navi='v1 navupd23', media=octet)
            assert json.loads(call(raw, 200, None, navi='v1 navupd23', media=octet)[1]) == {'ok': True, 'id': 'navupd23'}
            got = [p for p in (private / 'diag').iterdir() if 'navupd23' in p.name]
            assert len(got) == 1 and gzip.decompress(got[0].read_bytes()).decode() == big
            counts = private / 'diag-counts.json'
            minute, _ = json.loads(counts.read_text())
            counts.write_text(json.dumps([minute, 20]))
            call('v1 zzzz2345\n' + deflate(report), 429)
            call(None, 405, SITE, 'PUT')
            # the page itself: pages kept in the browser, the whole posted once
            script = page.decode().split(f'<script nonce="{nonce}">', 1)[1].split('</script>', 1)[0]
            data = deflate(report)
            parts = [data[:len(data) // 2], data[len(data) // 2:]]
            sim = r'''
const store={},sess={},posted=[],shown={};
const el=id=>shown[id]||(shown[id]={id,hidden:true,textContent:'',append(){},onclick:null,className:''});
global.document={getElementById:el,createElement:()=>({})};
global.localStorage={getItem:k=>k in store?store[k]:null,setItem:(k,v)=>{store[k]=String(v)},removeItem:k=>{delete store[k]},
  key:i=>Object.keys(store)[i],get length(){return Object.keys(store).length}};
global.sessionStorage={getItem:k=>k in sess?sess[k]:null,setItem:(k,v)=>{sess[k]=String(v)}};
global.history={replaceState:()=>{location.hash=''}};
global.fetch=async(url,o)=>{posted.push(o.body);return{ok:true,json:async()=>({ok:true,id:'abcd2345'})}};
const run=hash=>{global.location={hash,pathname:'/n-web/diag.php'};new Function(SCRIPT)()};
run('#abcd2345.2.2.'+PARTS[1]);
if(posted.length||!/1 \/ 2/.test(el('state').textContent)||!/1번/.test(el('note').textContent))throw new Error('wait for page 1 '+el('state').textContent);
run('#abcd2345.1.2.'+PARTS[0]);
setTimeout(()=>{
  if(posted.length!==1||posted[0]!=='v1 abcd2345\n'+PARTS.join(''))throw new Error('post '+posted.length);
  if(el('id').textContent!=='abcd2345'||Object.keys(store).length)throw new Error('done');
  run('');if(!/찍어 주세요/.test(el('state').textContent))throw new Error('empty');
  console.log('page ok');
},50);
'''.replace('SCRIPT', json.dumps(script)).replace('PARTS', json.dumps(parts))
            out = subprocess.run(['node', '-e', sim], capture_output=True, text=True)
            assert out.returncode == 0 and 'page ok' in out.stdout, out.stderr
        finally:
            php.terminate()
            php.wait(5)
    print('PASS: diag.php page, origin, body, storage, budget and page assembly')


if __name__ == '__main__':
    run()
